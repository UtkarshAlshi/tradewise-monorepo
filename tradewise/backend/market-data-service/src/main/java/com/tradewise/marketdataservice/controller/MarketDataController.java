package com.tradewise.marketdataservice.controller;

import com.tradewise.marketdataservice.dto.BarDTO;
import com.tradewise.marketdataservice.exception.MarketDataException;
import com.tradewise.marketdataservice.service.MarketDataService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/market-data")
public class MarketDataController {

    private final MarketDataService marketDataService;

    public MarketDataController(MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    /** Batch latest prices, e.g. /api/market-data/prices?symbols=IBM,AAPL */
    @GetMapping("/prices")
    public ResponseEntity<Map<String, BigDecimal>> getPrices(@RequestParam String symbols) {
        return ResponseEntity.ok(marketDataService.getLatestPrices(split(symbols)));
    }

    @GetMapping("/prices/internal")
    public ResponseEntity<Map<String, BigDecimal>> getPricesInternal(@RequestParam String symbols) {
        return ResponseEntity.ok(marketDataService.getLatestPrices(split(symbols)));
    }

    /** Daily bars for charting. */
    @GetMapping("/history")
    public ResponseEntity<List<BarDTO>> getHistory(
            @RequestParam String symbol,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(marketDataService.getHistoricalData(symbol, startDate, endDate));
    }

    @GetMapping("/history/internal")
    public ResponseEntity<List<BarDTO>> getHistoricalDataInternal(
            @RequestParam String symbol,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ResponseEntity.ok(marketDataService.getHistoricalData(symbol, startDate, endDate));
    }

    @GetMapping("/{symbol}")
    public ResponseEntity<String> getMarketData(@PathVariable String symbol) {
        return ResponseEntity.ok(latestPriceOrThrow(symbol));
    }

    @GetMapping("/{symbol}/internal")
    public ResponseEntity<String> getMarketDataInternal(@PathVariable String symbol) {
        return ResponseEntity.ok(latestPriceOrThrow(symbol));
    }

    private String latestPriceOrThrow(String symbol) {
        return marketDataService.getLatestPrice(symbol)
                .map(BigDecimal::toPlainString)
                .orElseThrow(() -> new MarketDataException(HttpStatus.NOT_FOUND, "No price available for " + symbol));
    }

    private static List<String> split(String symbols) {
        return Arrays.stream(symbols.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
