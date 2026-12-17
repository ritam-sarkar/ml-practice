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

    public Map<String, Object> getStockPrice(String input) {
        Stock s = STOCKS.get(input.trim());
        boolean fuzzy = false;
        if (s == null) {
            List<Match> ranked = rank(input);
            if (ranked.isEmpty()) {
                throw new IllegalArgumentException("Stock \"" + input + "\" not found. Supported symbols: "
                        + String.join(", ", STOCKS.keySet()));
            }
            // Accept the best match only if it clearly beats the runner-up.
            if (ranked.size() > 1 && ranked.get(0).score() - ranked.get(1).score() < 0.1) {
                throw new IllegalArgumentException("\"" + input + "\" is ambiguous. Did you mean: "
                        + ranked.stream().limit(3).map(r -> r.stock().symbol()).toList() + "?");
            }
            s = ranked.get(0).stock();
            fuzzy = true;
        }
        Map<String, Object> m = new LinkedHashMap<>();
        if (fuzzy) {
            m.put("matchedFrom", input);
        }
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

    /** Typo-tolerant search by company name or symbol, best matches first (max 10). */
    public List<Stock> searchStocks(String query) {
        return rank(query).stream().limit(10).map(Match::stock).toList();
    }

    // ---- Fuzzy matching ---------------------------------------------------

    private record Match(Stock stock, double score) {}

    /** Stocks matching the query, exactly, by substring, or within a small edit distance; best first. */
    private static List<Match> rank(String query) {
        String q = normalize(query);
        if (q.isEmpty()) {
            return List.of();
        }
        List<Match> out = new ArrayList<>();
        for (Stock s : STOCKS.values()) {
            double score = score(q, s);
            if (score > 0) {
                out.add(new Match(s, score));
            }
        }
        out.sort((a, b) -> Double.compare(b.score(), a.score()));
        return out;
    }

    private static double score(String q, Stock s) {
        String base = normalize(s.symbol());
        String name = normalize(s.name());
        if (q.equals(base) || q.equals(name)) {
            return 2.0;
        }
        List<String> candidates = new ArrayList<>();
        candidates.add(base);
        candidates.add(name);
        for (String token : name.split(" ")) {
            if (token.length() >= 2) {
                candidates.add(token);
            }
        }
        double best = 0;
        int allowed = q.length() <= 2 ? 0 : q.length() <= 5 ? 1 : q.length() <= 8 ? 2 : 3;
        for (String c : candidates) {
            if (c.contains(q)) {
                best = Math.max(best, 1.0);
                continue;
            }
            int d = editDistance(q, c);
            if (d <= allowed) {
                best = Math.max(best, 1.0 - (double) d / Math.max(q.length(), c.length()));
            }
        }
        return best;
    }

    /** Lower-case, drop the ".NS" suffix and punctuation, collapse spaces. */
    private static String normalize(String s) {
        String t = s.toLowerCase(Locale.ROOT).trim();
        if (t.endsWith(".ns") || t.endsWith(".bo")) {
            t = t.substring(0, t.length() - 3);
        }
        return t.replaceAll("[^a-z0-9 ]", "").replaceAll("\\s+", " ").trim();
    }

    /** Optimal string alignment distance: insert, delete, substitute or swap adjacent letters. */
    private static int editDistance(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) d[i][0] = i;
        for (int j = 0; j <= b.length(); j++) d[0][j] = j;
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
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
