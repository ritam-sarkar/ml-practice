# Testing the mcp-indian-stocks MCP server

This project has no automated tests. Test it by running the server and calling its tools through the **MCP Inspector**.

## Prerequisites

- Java 21+ and Maven
- Node.js (for `npx`)

## 1. Build the server

```powershell
cd mcp-indian-stocks-java
mvn package
```

This creates `mcp-indian-stocks-java\target\mcp-indian-stocks.jar`. Skip this step if the jar already exists and you have not changed the code.

## Fastest way: stdio through the Inspector

The Inspector can launch the server itself over stdio, which is how Claude, Codex and Copilot run it. From the project root:

```powershell
npx @modelcontextprotocol/inspector java -jar mcp-indian-stocks-java\target\mcp-indian-stocks.jar
```

Open the URL it prints, click **Connect**, then use the **Tools** tab (step 5 below). The rest of this guide covers the HTTP+SSE mode.

## 2. Start the server in HTTP+SSE mode (Terminal 1)

From the project root:

```powershell
java -jar mcp-indian-stocks-java\target\mcp-indian-stocks.jar --http
```

Expected last line:

```
Indian Stock MCP Server (Java) listening on http://127.0.0.1:3000/sse
```

Use another port with `$env:PORT=3001` before the command. Keep this terminal open.

> **Do not open `http://127.0.0.1:3000/sse` in a browser to test.** It is an event stream, not a web page. You will only see:
> ```
> event: endpoint
> data: /mcp/message?sessionId=...
> ```
> That output means the server is up. It is not a failure.

## 3. Start the MCP Inspector (Terminal 2)

```powershell
npx @modelcontextprotocol/inspector
```

Answer `y` to the install prompt. It prints a URL that includes an auth token:

```
http://127.0.0.1:6274?MCP_INSPECTOR_API_TOKEN=<token>
```

Open that full URL in your browser. Run this command **only once**. A second run fails with `MCP Inspector PORT IS IN USE at http://127.0.0.1:6274`. That error means the Inspector is already running, so use the existing one.

## 4. Add the server in the Inspector

The home page lists three sample servers (`filesystem`, `everything`, `example`). Ignore them.

![Inspector home page](screenshots/01-inspector-home.png)

1. Click **Add Servers**.
2. Fill in the form:
   - **Name:** `indian-stocks`
   - **Transport:** SSE (Server Sent Events). Do **not** choose Streamable HTTP.
   - **URL:** `http://127.0.0.1:3000/sse`
3. Save, then switch the `indian-stocks` toggle **on**.

The card should show **Connected**, and the Protocol log on the right should show `INITIALIZE` and `TOOLS/LIST` with **OK**.

![indian-stocks connected](screenshots/02-connected.png)

## 5. Call the tools

1. Collapse the **Servers** panel (the arrows icon next to **Add Servers**), or click the `indian-stocks` card, to reveal the tabs.
2. Open the **Tools** tab and click **List Tools**. You should see three tools.
3. Pick a tool, fill in its inputs, and click **Run Tool**.

### Test cases

| Tool | Input | Expected result |
|---|---|---|
| `get_stock_price` | `symbol` = `TCS` | Live TCS.NS quote |
| `get_stock_price` | `symbol` = `ITC` | Live ITC.NS quote (ITC Limited) |
| `get_stock_price` | `symbol` = `INFY.NS` | Live Infosys quote |
| `get_stock_price` | `symbol` = `relince` | Typo tolerated: RELIANCE.NS, with `matchedFrom: "relince"` |
| `get_stock_price` | `symbol` = `infosis` | INFY.NS |
| `get_stock_price` | `symbol` = `Tata Consultancy` | TCS.NS |
| `get_stock_price` | `symbol` = `zzzzqq` | Error: `No Indian (NSE/BSE) stock found for "zzzzqq"` |
| `get_stock_price` | `symbol` blank | Error: `Symbol is required` |
| `search_stocks` | `query` = `hdfc` | HDFC Bank, HDFC Life, HDFC AMC, ... (NSE listings) |
| `search_stocks` | `query` = `relince` | Reliance Industries and related listings |
| `get_market_indices` | none | NIFTY50, SENSEX, NIFTY_IT with live values |

Values change with the market. Check that the numbers are plausible, for example by comparing with a finance site.

Example response shape for `get_stock_price` with `ITC`:

```json
{
  "symbol": "ITC.NS",
  "name": "ITC Limited",
  "price": 304.4,
  "change": 5.7,
  "changePercent": 1.91,
  "high": 304.4,
  "low": 292.2,
  "volume": 22285696,
  "exchange": "NSE",
  "currency": "INR",
  "timestamp": "2026-12-17T10:09:34Z",
  "source": "Yahoo Finance (may be delayed)"
}
```

  "source": "Yahoo Finance (may be delayed)"
}
```

Any NSE/BSE stock works. Data is live from Yahoo Finance, so prices change and the machine needs internet access.

## Troubleshooting

| Symptom | Cause and fix |
|---|---|
| Browser at `:3000/sse` shows only `event: endpoint` | Normal. Use the Inspector at `:6274` instead. |
| `MCP Inspector PORT IS IN USE` | The Inspector is already running. Use the existing one and do not start another. |
| `Request timed out after 1m00s (tools/call)` | The SSE stream dropped while idle and the session went stale. Turn the server toggle off and on, then run the tool right away. |
| Stuck on **Connecting** (`everything-server-default`) | That is a sample server. Turn its toggle off. |
| Cannot connect | Check Terminal 1 is still running and the URL is exactly `http://127.0.0.1:3000/sse`. |
| Claude Code cannot connect | `.mcp.json` uses stdio and a relative jar path. Run `mvn package` first and start Claude Code from the repo root. |

## Optional: test without the Inspector

**stdio:** pipe JSON-RPC lines into the jar. Replies appear on stdout, and the process exits when input ends.

```bash
printf '%s\n' '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2024-11-05","capabilities":{},"clientInfo":{"name":"t","version":"1"}}}' '{"jsonrpc":"2.0","method":"notifications/initialized"}' '{"jsonrpc":"2.0","id":2,"method":"tools/call","params":{"name":"get_stock_price","arguments":{"symbol":"INFY.NS"}}}' | java -jar mcp-indian-stocks-java/target/mcp-indian-stocks.jar
```

**HTTP+SSE:** call the server directly with `curl`. The SSE stream gives you a session id, and responses come back on that stream:

```powershell
# Terminal A: open the stream and note the sessionId
curl.exe -N http://127.0.0.1:3000/sse

# Terminal B: replace <id> with the sessionId from Terminal A
curl.exe -H "Content-Type: application/json" -d '{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\",\"capabilities\":{},\"clientInfo\":{\"name\":\"t\",\"version\":\"1\"}}}' "http://127.0.0.1:3000/mcp/message?sessionId=<id>"
curl.exe -H "Content-Type: application/json" -d '{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}' "http://127.0.0.1:3000/mcp/message?sessionId=<id>"
curl.exe -H "Content-Type: application/json" -d '{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"get_stock_price\",\"arguments\":{\"symbol\":\"INFY.NS\"}}}' "http://127.0.0.1:3000/mcp/message?sessionId=<id>"
```

The `tools/call` response appears in Terminal A.
