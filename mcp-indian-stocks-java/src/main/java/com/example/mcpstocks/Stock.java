package com.example.mcpstocks;

/** A stock snapshot. */
public record Stock(
        String symbol,
        String name,
        double price,
        double change,
        double changePercent,
        String exchange,
        double high,
        double low,
        long volume) {
}
