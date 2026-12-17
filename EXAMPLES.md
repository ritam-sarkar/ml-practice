# Usage Examples

Once the server is registered in your MCP client (see [README.md](README.md)), try these prompts. The server has three tools and its data is hardcoded, so prices are sample values.

## get_stock_price

> What's the current price of INFY.NS?

The assistant calls `get_stock_price` with `symbol = "INFY.NS"` and returns price, change, high, low, volume and exchange.

## search_stocks

> Find Tata stocks.

The assistant calls `search_stocks` with `query = "tata"` and gets matching symbols. It can then call `get_stock_price` for any of them.

## get_market_indices

> Show me the NIFTY 50 and SENSEX values.

The assistant calls `get_market_indices` (no input) and returns NIFTY50, SENSEX and NIFTY IT.

## Combined

> Compare TCS.NS, INFY.NS and WIPRO.NS and tell me which fell the most today.

The assistant calls `get_stock_price` three times and compares `changePercent`.

## Tips

- Use the full symbol with `.NS` in upper case (`TCS.NS`, not `tcs`).
- Supported symbols: `TCS.NS`, `INFY.NS`, `WIPRO.NS`, `RELIANCE.NS`, `HDFC.NS`, `LT.NS`, `MARUTI.NS`, `BAJAJFINSV.NS`.
- The server returns data only. It gives no news, fundamentals or investment advice.
