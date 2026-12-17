package com.example.mcpstocks;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Static (mock) Indian stock data. Replace with a live data source for real quotes. */
public class StockService {

    private static final Map<String, Stock> STOCKS = new LinkedHashMap<>();

    static {
        add(new Stock("TCS.NS", "Tata Consultancy Services", 2572.50, -66.25, -2.51, "NSE", 2630, 2570, 2_500_000));
        add(new Stock("INFY.NS", "Infosys", 1850.75, -45.25, -2.39, "NSE", 1920, 1848, 1_800_000));
        add(new Stock("WIPRO.NS", "Wipro", 575.40, -15.60, -2.64, "NSE", 595, 573, 3_200_000));
        add(new Stock("RELIANCE.NS", "Reliance Industries", 1275.80, 25.80, 2.07, "NSE", 1290, 1255, 2_100_000));
        add(new Stock("HDFC.NS", "HDFC Bank", 1650.50, -32.50, -1.93, "NSE", 1690, 1648, 2_800_000));
        add(new Stock("LT.NS", "Larsen & Toubro", 3250.75, 55.25, 1.73, "NSE", 3280, 3200, 950_000));
        add(new Stock("MARUTI.NS", "Maruti Suzuki", 8420.50, -180.50, -2.10, "NSE", 8650, 8400, 320_000));
        add(new Stock("BAJAJFINSV.NS", "Bajaj Finserv", 1950.25, -48.75, -2.44, "NSE", 2010, 1945, 650_000));
    }

    private static void add(Stock s) {
        STOCKS.put(s.symbol(), s);
    }

    public Map<String, Object> getStockPrice(String symbol) {
        Stock s = STOCKS.get(symbol);
        if (s == null) {
            throw new IllegalArgumentException("Stock symbol " + symbol + " not found");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("symbol", s.symbol());
        m.put("name", s.name());
        m.put("price", s.price());
        m.put("change", s.change());
        m.put("changePercent", s.changePercent());
        m.put("high", s.high());
        m.put("low", s.low());
        m.put("volume", s.volume());
        m.put("exchange", s.exchange());
        m.put("timestamp", Instant.now().toString());
        m.put("source", "Indian Stock Database");
        return m;
    }

    public List<Stock> searchStocks(String query) {
        String q = query.toLowerCase(Locale.ROOT);
        return STOCKS.values().stream()
                .filter(s -> s.name().toLowerCase(Locale.ROOT).contains(q)
                        || s.symbol().toLowerCase(Locale.ROOT).contains(q))
                .limit(10)
                .toList();
    }

    public List<Map<String, Object>> getMarketIndices() {
        String now = Instant.now().toString();
        List<Map<String, Object>> out = new ArrayList<>();
        out.add(index("NIFTY50", "NIFTY 50", 23150.50, 125.30, 0.54, now));
        out.add(index("SENSEX", "BSE SENSEX", 76450.20, 320.10, 0.42, now));
        out.add(index("NIFTY_IT", "NIFTY IT", 32850.75, -250.25, -0.75, now));
        return out;
    }

    private static Map<String, Object> index(String symbol, String name, double value,
                                             double change, double changePercent, String ts) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("symbol", symbol);
        m.put("name", name);
        m.put("value", value);
        m.put("change", change);
        m.put("changePercent", changePercent);
        m.put("timestamp", ts);
        return m;
    }
}
