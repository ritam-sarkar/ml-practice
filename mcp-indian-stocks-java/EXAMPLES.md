# Usage Examples

Once the server is registered in your MCP client (see [README.md](README.md)), try these prompts. The server has three tools and fetches live NSE/BSE data from Yahoo Finance.

## get_stock_price

> What is the current price of ITC?

The assistant calls `get_stock_price` with `symbol = "ITC"` and returns price, change, high, low, volume and exchange.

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

- Any NSE/BSE stock works: use a symbol (`ITC`, `TCS`, `INFY.NS`) or a company name. Small typos are tolerated.
- The server returns data only. It gives no news, fundamentals or investment advice.
