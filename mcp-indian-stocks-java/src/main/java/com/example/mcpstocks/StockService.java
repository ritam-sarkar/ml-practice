package com.example.mcpstocks;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Live Indian stock data from Yahoo Finance's public (unofficial, key-less) endpoints.
 * Any NSE/BSE equity can be looked up by symbol or company name; typos are tolerated.
 */
public class StockService {

    private static final String BASE = "https://query1.finance.yahoo.com";
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Created on first use, so a networking problem fails one call instead of the whole server. */
    private static final class Http {
        static final HttpClient CLIENT = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** A resolved Indian equity listing. */
    private record Listing(String symbol, String name, String exchange) {}

    // ---- Tools ------------------------------------------------------------

    /** Live quote for a symbol or company name, e.g. "TCS", "itc", "relince", "Tata Consultancy". */
    public Map<String, Object> getStockPrice(String input) {
        String q = input.trim();

        // 1. Direct symbol hit (TCS -> TCS.NS, INFY.NS, ITC.BO).
        for (String sym : directSymbols(q)) {
            Map<String, Object> quote = fetchQuote(sym);
            if (quote != null) {
                return quote;
            }
        }

        // 2. Search by name and tolerate typos.
        List<Listing> ranked = fuzzySearch(q);
        if (ranked.isEmpty()) {
            throw new IllegalArgumentException("No Indian (NSE/BSE) stock found for \"" + input
                    + "\". Try the company name or the NSE symbol, e.g. TCS, INFY, ITC.");
        }
        Listing best = ranked.get(0);
        Map<String, Object> quote = fetchQuote(best.symbol());
        if (quote == null) {
            throw new IllegalStateException("Found " + best.symbol() + " but Yahoo Finance returned no quote for it");
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("matchedFrom", input);
        out.putAll(quote);
        if (ranked.size() > 1) {
            out.put("alternatives", ranked.stream().skip(1).limit(3)
                    .map(l -> l.symbol() + " (" + l.name() + ")").toList());
        }
        return out;
    }

    /** Typo-tolerant search by company name or symbol, best matches first (max 10). */
    public List<Map<String, Object>> searchStocks(String query) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Listing l : fuzzySearch(query.trim())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("symbol", l.symbol());
            m.put("name", l.name());
            m.put("exchange", l.exchange());
            out.add(m);
            if (out.size() == 10) {
                break;
            }
        }
        return out;
    }

    public List<Map<String, Object>> getMarketIndices() {
        String[][] indices = {{"NIFTY50", "^NSEI"}, {"SENSEX", "^BSESN"}, {"NIFTY_IT", "^CNXIT"}};
        List<Map<String, Object>> out = new ArrayList<>();
        for (String[] idx : indices) {
            Map<String, Object> q = fetchQuote(idx[1]);
            if (q == null) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("symbol", idx[0]);
            m.put("name", q.get("name"));
            m.put("value", q.get("price"));
            m.put("change", q.get("change"));
            m.put("changePercent", q.get("changePercent"));
            m.put("timestamp", q.get("timestamp"));
            out.add(m);
        }
        if (out.isEmpty()) {
            throw new IllegalStateException("Could not fetch market indices from Yahoo Finance");
        }
        return out;
    }

    // ---- Yahoo Finance calls ----------------------------------------------

    /** Symbols to try directly: the input as given, or with .NS then .BO appended. */
    private static List<String> directSymbols(String q) {
        String s = q.trim().toUpperCase(Locale.ROOT).replace(' ', '-');
        if (!s.matches("[A-Z0-9&_-]{1,20}(\\.(NS|BO))?")) {
            return List.of();
        }
        return s.contains(".") ? List.of(s) : List.of(s + ".NS", s + ".BO");
    }

    /** Quote from the chart endpoint, or null when the symbol does not exist. */
    private static Map<String, Object> fetchQuote(String symbol) {
        JsonNode root = get(BASE + "/v8/finance/chart/" + enc(symbol) + "?range=5d&interval=1d", true);
        if (root == null) {
            return null;
        }
        JsonNode result = root.path("chart").path("result");
        if (!result.isArray() || result.isEmpty()) {
            return null;
        }
        JsonNode r = result.get(0);
        JsonNode meta = r.path("meta");
        if (!meta.hasNonNull("regularMarketPrice")) {
            return null;
        }
        double price = meta.get("regularMarketPrice").asDouble();

        // Previous close = the close before the latest daily bar.
        List<Double> closes = new ArrayList<>();
        for (JsonNode c : r.path("indicators").path("quote").path(0).path("close")) {
            if (!c.isNull()) {
                closes.add(c.asDouble());
            }
        }
        double prev = closes.size() >= 2 ? closes.get(closes.size() - 2)
                : meta.path("chartPreviousClose").asDouble(price);
        double change = round(price - prev);
        double changePct = prev == 0 ? 0 : round((price - prev) / prev * 100);

        String name = meta.hasNonNull("longName") ? meta.get("longName").asText()
                : meta.path("shortName").asText(symbol);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("symbol", meta.path("symbol").asText(symbol));
        m.put("name", name);
        m.put("price", price);
        m.put("change", change);
        m.put("changePercent", changePct);
        m.put("high", meta.path("regularMarketDayHigh").asDouble(price));
        m.put("low", meta.path("regularMarketDayLow").asDouble(price));
        m.put("volume", meta.path("regularMarketVolume").asLong(0));
        m.put("exchange", meta.path("fullExchangeName").asText(meta.path("exchangeName").asText("")));
        m.put("currency", meta.path("currency").asText("INR"));
        m.put("timestamp", Instant.ofEpochSecond(meta.path("regularMarketTime").asLong(Instant.now().getEpochSecond())).toString());
        m.put("source", "Yahoo Finance (may be delayed)");
        return m;
    }

    /** Indian equities matching a text query, in Yahoo's relevance order (NSE preferred over BSE). */
    private static List<Listing> searchListings(String text) {
        JsonNode root = get(BASE + "/v1/finance/search?quotesCount=10&newsCount=0&listsCount=0&q=" + enc(text), false);
        List<Listing> nse = new ArrayList<>();
        List<Listing> bse = new ArrayList<>();
        if (root != null) {
            for (JsonNode q : root.path("quotes")) {
                String sym = q.path("symbol").asText("");
                if (!"EQUITY".equals(q.path("quoteType").asText())) {
                    continue;
                }
                String name = q.hasNonNull("longname") ? q.get("longname").asText() : q.path("shortname").asText(sym);
                if (sym.endsWith(".NS")) {
                    nse.add(new Listing(sym, name, "NSE"));
                } else if (sym.endsWith(".BO")) {
                    bse.add(new Listing(sym, name, "BSE"));
                }
            }
        }
        // Keep a BSE listing only if the company has no NSE listing.
        Set<String> nseBases = new LinkedHashSet<>();
        nse.forEach(l -> nseBases.add(base(l.symbol())));
        List<Listing> out = new ArrayList<>(nse);
        for (Listing l : bse) {
            if (!nseBases.contains(base(l.symbol()))) {
                out.add(l);
            }
        }
        return out;
    }

    /** GET and parse JSON. Returns null on 404 (and on other errors when lenient). */
    private static JsonNode get(String url, boolean lenient) {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")
                .header("Accept", "application/json")
                .GET().build();
        try {
            HttpResponse<String> resp = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = resp.statusCode();
            if (status == 404 || (lenient && status == 400)) {
                return null;
            }
            if (status == 429) {
                throw new IllegalStateException("Yahoo Finance rate limit reached; try again in a minute");
            }
            if (status != 200) {
                throw new IllegalStateException("Yahoo Finance returned HTTP " + status);
            }
            return JSON.readTree(resp.body());
        } catch (IOException | LinkageError | java.io.UncheckedIOException e) {
            throw new IllegalStateException("Could not reach Yahoo Finance: " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while contacting Yahoo Finance");
        }
    }

    // ---- Fuzzy resolution -------------------------------------------------

    /**
     * Resolves free text to Indian listings, tolerating typos. Yahoo's search is not typo-tolerant,
     * so on no hits we retry with shorter prefixes and single-letter deletions, then rank every
     * candidate by edit distance to the original text.
     */
    private static List<Listing> fuzzySearch(String text) {
        String q = normalize(text);
        if (q.isEmpty()) {
            return List.of();
        }
        List<Listing> found = List.of();
        for (String variant : searchVariants(text.trim(), q)) {
            found = searchListings(variant);
            if (!found.isEmpty()) {
                break;
            }
        }
        List<Scored> scored = new ArrayList<>();
        for (Listing l : found) {
            double s = score(q, l);
            if (s > 0) {
                scored.add(new Scored(l, s));
            }
        }
        scored.sort((a, b) -> Double.compare(b.score(), a.score())); // stable: keeps Yahoo order on ties
        return scored.stream().map(Scored::listing).toList();
    }

    private record Scored(Listing listing, double score) {}

    private static List<String> searchVariants(String raw, String q) {
        Set<String> v = new LinkedHashSet<>();
        v.add(raw);
        if (q.contains(" ")) {
            v.add(q.substring(0, q.indexOf(' ')));
        }
        for (int len = q.length() - 1; len >= 3; len--) {
            v.add(q.substring(0, len));
        }
        if (q.length() <= 12) {
            for (int i = 0; i < q.length(); i++) {
                v.add(q.substring(0, i) + q.substring(i + 1));
            }
        }
        v.remove("");
        return new ArrayList<>(v);
    }

    private static double score(String q, Listing l) {
        String base = normalize(base(l.symbol()));
        String name = normalize(l.name());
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
        int allowed = q.length() <= 2 ? 0 : q.length() <= 5 ? 1 : q.length() <= 8 ? 2 : 3;
        double best = 0;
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

    private static String base(String symbol) {
        int dot = symbol.lastIndexOf('.');
        return dot > 0 ? symbol.substring(0, dot) : symbol;
    }

    /** Lower-case, drop the ".NS"/".BO" suffix and punctuation, collapse spaces. */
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

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
