# mcp-indian-stocks

A Java (Maven) [MCP](https://modelcontextprotocol.io) server for Indian stock data. It speaks **stdio** by default, so any MCP client (Claude, Codex, GitHub Copilot, ...) can launch it. An optional HTTP+SSE mode is available for debugging.

> Data is hardcoded (see `StockService.java`), not live. It is a demo/starter server.

## Tools

| Tool | Input | Description |
|---|---|---|
| `get_stock_price` | `symbol` (e.g. `INFY.NS`) | Price, change, high, low, volume for one stock |
| `search_stocks` | `query` | Search by company name or symbol (max 10 results) |
| `get_market_indices` | none | NIFTY 50, BSE SENSEX, NIFTY IT |

Supported symbols: `TCS.NS`, `INFY.NS`, `WIPRO.NS`, `RELIANCE.NS`, `HDFC.NS`, `LT.NS`, `MARUTI.NS`, `BAJAJFINSV.NS`.

Lookups are **typo-tolerant**. `get_stock_price` and `search_stocks` accept company names, lower case, a missing `.NS`, and small misspellings (`relince`, `infosis`, `Maruthi Suzuki`). When a fuzzy match is used, the result includes `matchedFrom` with your original input. If the input is ambiguous, the tool returns a "did you mean" error instead of guessing.

## 1. Get the code and build it

Requires **Java 21+** and **Maven 3.9+**.

```bash
git clone <this-repo-url>
cd mcp-indian-stocks/mcp-indian-stocks-java
mvn package
```

This creates `mcp-indian-stocks-java/target/mcp-indian-stocks.jar`, a self-contained jar. Note its **absolute path**, because most clients need it:

| OS | Example |
|---|---|
| Windows | `C:\Users\you\mcp-indian-stocks\mcp-indian-stocks-java\target\mcp-indian-stocks.jar` |
| macOS / Linux | `/home/you/mcp-indian-stocks/mcp-indian-stocks-java/target/mcp-indian-stocks.jar` |

Quick check that the jar starts (it waits for MCP messages on stdin; press `Ctrl+C` to quit):

```bash
java -jar mcp-indian-stocks-java/target/mcp-indian-stocks.jar
```

It prints `Indian Stock MCP Server (Java) running on stdio` to stderr. stdout is reserved for the MCP protocol.

## 2. Register it in your MCP client (stdio)

In every example below, replace `/ABS/PATH/TO/mcp-indian-stocks.jar` with your absolute jar path. On Windows in JSON, escape backslashes (`C:\\Users\\you\\...`) or use forward slashes.

The server entry is always: **command** `java`, **args** `-jar <jar path>`.

### Claude Code

Command line:

```bash
claude mcp add indian-stocks -- java -jar /ABS/PATH/TO/mcp-indian-stocks.jar
```

Or open this repo in Claude Code. The committed [`.mcp.json`](.mcp.json) already registers the server using the relative jar path, so just build first and approve the server when prompted. Check with `/mcp`.

### Claude Desktop

Edit `claude_desktop_config.json` (Settings, then Developer, then Edit Config), then restart the app:

```json
{
  "mcpServers": {
    "indian-stocks": {
      "command": "java",
      "args": ["-jar", "/ABS/PATH/TO/mcp-indian-stocks.jar"]
    }
  }
}
```

### OpenAI Codex (CLI / IDE)

Command line:

```bash
codex mcp add indian-stocks -- java -jar /ABS/PATH/TO/mcp-indian-stocks.jar
```

Or add to `~/.codex/config.toml` (on Windows, `%USERPROFILE%\.codex\config.toml`):

```toml
[mcp_servers.indian-stocks]
command = "java"
args = ["-jar", "/ABS/PATH/TO/mcp-indian-stocks.jar"]
```

### GitHub Copilot in VS Code

Create `.vscode/mcp.json` in your workspace (or run **MCP: Add Server** from the Command Palette and choose a command/stdio server):

```json
{
  "servers": {
    "indian-stocks": {
      "type": "stdio",
      "command": "java",
      "args": ["-jar", "/ABS/PATH/TO/mcp-indian-stocks.jar"]
    }
  }
}
```

Then open Copilot Chat in **Agent** mode and enable the server's tools.

### GitHub Copilot CLI

Add to `~/.copilot/mcp-config.json` (or use `/mcp add` inside the CLI):

```json
{
  "mcpServers": {
    "indian-stocks": {
      "type": "local",
      "command": "java",
      "args": ["-jar", "/ABS/PATH/TO/mcp-indian-stocks.jar"],
      "tools": ["*"]
    }
  }
}
```

### Any other MCP client

Register a **stdio** server with command `java` and arguments `-jar /ABS/PATH/TO/mcp-indian-stocks.jar`. No environment variables are needed.

Client config formats change over time. If one of the snippets above stops working, check your client's MCP documentation. The command and args stay the same.

## 3. Try it

Ask your assistant, for example:

- "What is the price of INFY.NS?"
- "Search for Tata stocks."
- "Show me the NIFTY 50 and SENSEX values."

To test the server by itself with the MCP Inspector, see [readme_test_mcp.md](readme_test_mcp.md).

## Optional: HTTP+SSE mode

For debugging with tools that need a URL, run:

```bash
java -jar mcp-indian-stocks-java/target/mcp-indian-stocks.jar --http
```

(or set `MCP_TRANSPORT=http`). It listens on `http://127.0.0.1:3000/sse` (override with the `PORT` env var) and messages are POSTed to `/mcp/message`. This uses the older, deprecated MCP SSE transport. Clients that connect by URL would register `{ "type": "sse", "url": "http://127.0.0.1:3000/sse" }`.

## Troubleshooting

| Symptom | Fix |
|---|---|
| Client says the server failed to start | Check `java -version` is 21+ and the jar path is absolute and correct. Rebuild with `mvn package`. |
| `java` is not found by the client | Use the full path to `java` (for example `C:\Program Files\Java\jdk-21\bin\java.exe`) as the command. |
| Tools not listed | Restart the client after editing its config. |
| `Stock "..." not found` | The input is too far from any supported stock. Use one of the supported symbols listed above. |

## Source layout

- `mcp-indian-stocks-java/src/main/java/com/example/mcpstocks/Main.java`: transport selection (stdio or HTTP+SSE), tool definitions and handlers
- `.../StockService.java`: stock and index data
- `.../Stock.java`: stock record
