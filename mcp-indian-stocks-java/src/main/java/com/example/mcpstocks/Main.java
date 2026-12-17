package com.example.mcpstocks;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.server.transport.HttpServletSseServerTransportProvider;
import io.modelcontextprotocol.server.transport.StdioServerTransportProvider;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import io.modelcontextprotocol.spec.McpSchema;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import io.modelcontextprotocol.spec.McpSchema.TextContent;

import java.io.FilterInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class Main {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .enable(SerializationFeature.INDENT_OUTPUT);

    private static final StockService SERVICE = new StockService();

    /**
     * Default transport is stdio (what MCP clients such as Claude, Codex and Copilot launch).
     * Pass {@code --http} (or set MCP_TRANSPORT=http) to serve HTTP+SSE instead.
     */
    public static void main(String[] args) throws Exception {
        boolean http = List.of(args).contains("--http")
                || "http".equalsIgnoreCase(System.getenv("MCP_TRANSPORT"));
        if (http) {
            runHttp();
        } else {
            runStdio();
        }
    }

    private static void runStdio() throws Exception {
        // stdout carries the protocol, so all logging must go to stderr.
        // Exit when the client closes stdin, so no orphaned process is left behind.
        System.setIn(new FilterInputStream(System.in) {
            @Override
            public int read(byte[] b, int off, int len) throws IOException {
                int n = super.read(b, off, len);
                if (n == -1) {
                    System.exit(0);
                }
                return n;
            }

            @Override
            public int read() throws IOException {
                int c = super.read();
                if (c == -1) {
                    System.exit(0);
                }
                return c;
            }
        });
        var transport = new StdioServerTransportProvider(new ObjectMapper());
        McpServer.sync(transport)
                .serverInfo("mcp-indian-stocks", "2.0.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .tools(getStockPriceTool(), searchStocksTool(), getMarketIndicesTool())
                .build();
        System.err.println("Indian Stock MCP Server (Java) running on stdio");
        // The SDK reads stdin on daemon threads; keep the JVM alive until stdin closes (see above).
        Thread.currentThread().join();
    }

    private static void runHttp() throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "3000"));

        // Legacy HTTP+SSE transport: GET /sse opens the stream, POST /mcp/message sends requests.
        var transport = HttpServletSseServerTransportProvider.builder()
                .objectMapper(new ObjectMapper())
                .messageEndpoint("/mcp/message")
                .sseEndpoint("/sse")
                .build();

        McpServer.sync(transport)
                .serverInfo("mcp-indian-stocks", "2.0.0")
                .capabilities(McpSchema.ServerCapabilities.builder().tools(true).build())
                .tools(getStockPriceTool(), searchStocksTool(), getMarketIndicesTool())
                .build();

        Tomcat tomcat = new Tomcat();
        tomcat.setBaseDir(Files.createTempDirectory("mcp-stocks-tomcat").toString());
        tomcat.setHostname("127.0.0.1");
        tomcat.getConnector().setPort(port);
        Context ctx = tomcat.addContext("", null);
        Tomcat.addServlet(ctx, "mcp", transport).setAsyncSupported(true);
        ctx.addServletMappingDecoded("/*", "mcp");
        tomcat.start();

        System.err.println("Indian Stock MCP Server (Java) listening on http://127.0.0.1:" + port + "/sse");
        tomcat.getServer().await();
    }

    // ---- Tool definitions -------------------------------------------------

    private static SyncToolSpecification getStockPriceTool() {
        String schema = """
                {
                  "type": "object",
                  "properties": {
                    "symbol": {
                      "type": "string",
                      "description": "Stock symbol or company name; small typos are tolerated (TCS.NS, INFY.NS, WIPRO.NS, RELIANCE.NS, HDFC.NS, LT.NS, MARUTI.NS, BAJAJFINSV.NS)"
                    }
                  },
                  "required": ["symbol"]
                }
                """;
        return tool("get_stock_price",
                "Get current stock price for an Indian stock (e.g., TCS.NS, INFY.NS, RELIANCE.NS). Tolerates typos and company names, e.g. \"relince\" resolves to RELIANCE.NS",
                schema,
                args -> SERVICE.getStockPrice(require(args, "symbol", "Symbol")));
    }

    private static SyncToolSpecification searchStocksTool() {
        String schema = """
                {
                  "type": "object",
                  "properties": {
                    "query": {
                      "type": "string",
                      "description": "Company name to search (e.g., 'Tata', 'Infosys', 'Reliance')"
                    }
                  },
                  "required": ["query"]
                }
                """;
        return tool("search_stocks",
                "Search for Indian stocks by name or symbol. Typo-tolerant (fuzzy), best matches first",
                schema,
                args -> SERVICE.searchStocks(require(args, "query", "Query")));
    }

    private static SyncToolSpecification getMarketIndicesTool() {
        String schema = """
                { "type": "object", "properties": {}, "required": [] }
                """;
        return tool("get_market_indices",
                "Get major Indian market indices (NIFTY50, SENSEX, NIFTY IT)",
                schema,
                args -> SERVICE.getMarketIndices());
    }

    // ---- Helpers ----------------------------------------------------------

    private static SyncToolSpecification tool(String name, String description, String schema,
                                              Function<Map<String, Object>, Object> handler) {
        return new SyncToolSpecification(
                new McpSchema.Tool(name, description, schema),
                (exchange, args) -> {
                    try {
                        Object result = handler.apply(args == null ? Map.of() : args);
                        return new CallToolResult(
                                List.of(new TextContent(MAPPER.writeValueAsString(result))), false);
                    } catch (Exception e) {
                        return new CallToolResult(
                                List.of(new TextContent("Error: " + e.getMessage())), true);
                    }
                });
    }

    private static String require(Map<String, Object> args, String key, String label) {
        Object v = args.get(key);
        if (v == null || v.toString().isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return v.toString();
    }
}
