package com.tradewise.marketdataservice.service;

import com.tradewise.marketdataservice.dto.BarDTO;
import com.tradewise.marketdataservice.dto.alphavantage.AlphaVantageDailyQuote;
import com.tradewise.marketdataservice.dto.alphavantage.AlphaVantageDailyResponse;
import com.tradewise.marketdataservice.dto.alphavantage.AlphaVantageResponse;
import com.tradewise.marketdataservice.exception.MarketDataException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
public class MarketDataService {

    private static final Logger logger = LoggerFactory.getLogger(MarketDataService.class);
    private static final Pattern SYMBOL_PATTERN = Pattern.compile("^[A-Z0-9.:_\\-]{1,20}$");
    private static final ZoneId MARKET_ZONE = ZoneId.of("America/New_York");
    public static final int MAX_BATCH_SYMBOLS = 25;

    private record CachedQuote(BigDecimal price, Instant fetchedAt) {}

    private record CachedSeries(List<BarDTO> bars, Instant fetchedAt) {}

    private final RestTemplate restTemplate;
    private final LivePriceStore livePriceStore;
    private final Clock clock;
    private final Map<String, CachedQuote> quoteCache = new ConcurrentHashMap<>();
    private final Map<String, CachedSeries> seriesCache = new ConcurrentHashMap<>();

    @Value("${tradewise.app.alphavantage.baseurl}")
    private String baseUrl;

    @Value("${tradewise.app.alphavantage.apikey}")
    private String apiKey;

    @Value("${tradewise.app.cache.quote-ttl:PT15M}")
    private Duration quoteTtl = Duration.ofMinutes(15);

    @Value("${tradewise.app.cache.history-ttl:PT6H}")
    private Duration historyTtl = Duration.ofHours(6);

    @Value("${tradewise.app.cache.live-price-max-age:PT10M}")
    private Duration livePriceMaxAge = Duration.ofMinutes(10);

    @Autowired
    public MarketDataService(RestTemplate restTemplate, LivePriceStore livePriceStore) {
        this(restTemplate, livePriceStore, Clock.systemUTC());
    }

    MarketDataService(RestTemplate restTemplate, LivePriceStore livePriceStore, Clock clock) {
        this.restTemplate = restTemplate;
        this.livePriceStore = livePriceStore;
        this.clock = clock;
    }

    public static String normalizeSymbol(String symbol) {
        if (symbol == null) {
            throw new IllegalArgumentException("symbol is required");
        }
        String normalized = symbol.trim().toUpperCase(Locale.ROOT);
        if (!SYMBOL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Invalid symbol: " + symbol);
        }
        return normalized;
    }

    /**
     * Latest known price: live stream first, then a cached AlphaVantage quote, then a fresh quote.
     */
    public Optional<BigDecimal> getLatestPrice(String symbol) {
        String normalizedSymbol = normalizeSymbol(symbol);

        Optional<BigDecimal> live = livePriceStore.get(normalizedSymbol, livePriceMaxAge);
        if (live.isPresent()) {
            return live;
        }

        CachedQuote cached = quoteCache.get(normalizedSymbol);
        if (cached != null && isFresh(cached.fetchedAt(), quoteTtl)) {
            return Optional.of(cached.price());
        }

        Optional<BigDecimal> fetched = fetchQuote(normalizedSymbol);
        if (fetched.isPresent()) {
            quoteCache.put(normalizedSymbol, new CachedQuote(fetched.get(), clock.instant()));
            return fetched;
        }

        // Provider unavailable / rate limited: a stale price is better than none.
        return cached == null ? Optional.empty() : Optional.of(cached.price());
    }

    /**
     * Batch lookup of at most {@value #MAX_BATCH_SYMBOLS} distinct symbols; callers with more must split
     * the request. Symbols without a known price are omitted from the result.
     */
    public Map<String, BigDecimal> getLatestPrices(Collection<String> symbols) {
        List<String> distinct = symbols.stream()
                .filter(s -> s != null && !s.isBlank())
                .map(MarketDataService::normalizeSymbol)
                .distinct()
                .toList();
        if (distinct.size() > MAX_BATCH_SYMBOLS) {
            // Truncating would silently value the dropped symbols at cost in callers' reports.
            throw new MarketDataException(HttpStatus.BAD_REQUEST,
                    "At most " + MAX_BATCH_SYMBOLS + " symbols per request, got " + distinct.size());
        }
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        distinct.forEach(symbol -> getLatestPrice(symbol).ifPresent(price -> result.put(symbol, price)));
        return result;
    }

    public List<BarDTO> getHistoricalData(String symbol, LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("startDate and endDate are required");
        }
        if (startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("startDate cannot be after endDate");
        }

        String normalizedSymbol = normalizeSymbol(symbol);
        List<BarDTO> allBars = getDailySeries(normalizedSymbol);

        List<BarDTO> filteredBars = allBars.stream()
                .filter(bar -> {
                    LocalDate day = bar.getEndTime().toLocalDate();
                    return !day.isBefore(startDate) && !day.isAfter(endDate);
                })
                .toList();

        if (filteredBars.isEmpty()) {
            LocalDate first = allBars.get(0).getEndTime().toLocalDate();
            LocalDate last = allBars.get(allBars.size() - 1).getEndTime().toLocalDate();
            throw new MarketDataException(HttpStatus.NOT_FOUND, String.format(
                    "No %s data between %s and %s. Available range: %s to %s.",
                    normalizedSymbol, startDate, endDate, first, last));
        }

        logger.info("Returning {} bars for {} ({} to {})", filteredBars.size(), normalizedSymbol, startDate, endDate);
        return filteredBars;
    }

    private List<BarDTO> getDailySeries(String symbol) {
        CachedSeries cached = seriesCache.get(symbol);
        if (cached != null && isFresh(cached.fetchedAt(), historyTtl)) {
            return cached.bars();
        }

        try {
            List<BarDTO> bars = fetchDailySeries(symbol);
            seriesCache.put(symbol, new CachedSeries(bars, clock.instant()));
            return bars;
        } catch (MarketDataException ex) {
            if (cached != null) {
                logger.warn("Serving stale history for {}: {}", symbol, ex.getMessage());
                return cached.bars();
            }
            throw ex;
        }
    }

    private List<BarDTO> fetchDailySeries(String symbol) {
        // "full" (20+ years) is a premium feature for most keys; fall back to "compact" (last 100 trading days).
        AlphaVantageDailyResponse response = callDaily(symbol, "full");
        if (!hasSeries(response)) {
            logger.info("Full history unavailable for {} ({}). Retrying with compact output.", symbol,
                    response == null ? "empty response" : response.providerMessage());
            response = callDaily(symbol, "compact");
        }

        if (!hasSeries(response)) {
            String providerMessage = response == null ? null : response.providerMessage();
            if (providerMessage != null) {
                throw new MarketDataException(HttpStatus.SERVICE_UNAVAILABLE,
                        "Market data provider refused the request for " + symbol + ": " + providerMessage);
            }
            throw new MarketDataException(HttpStatus.NOT_FOUND, "No historical data found for " + symbol);
        }

        return response.getTimeSeries().entrySet().stream()
                .map(entry -> toBar(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparing(BarDTO::getEndTime))
                .toList();
    }

    private AlphaVantageDailyResponse callDaily(String symbol, String outputSize) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl)
                .queryParam("function", "TIME_SERIES_DAILY")
                .queryParam("symbol", symbol)
                .queryParam("outputsize", outputSize)
                .queryParam("apikey", apiKey)
                .toUriString();
        try {
            return restTemplate.getForObject(url, AlphaVantageDailyResponse.class);
        } catch (Exception e) {
            logger.error("Error calling AlphaVantage for {}: {}", symbol, e.getMessage());
            throw new MarketDataException(HttpStatus.BAD_GATEWAY,
                    "Could not reach the market data provider for " + symbol);
        }
    }

    private Optional<BigDecimal> fetchQuote(String symbol) {
        String url = UriComponentsBuilder.fromHttpUrl(baseUrl)
                .queryParam("function", "GLOBAL_QUOTE")
                .queryParam("symbol", symbol)
                .queryParam("apikey", apiKey)
                .toUriString();
        try {
            AlphaVantageResponse response = restTemplate.getForObject(url, AlphaVantageResponse.class);
            if (response == null || response.getGlobalQuote() == null || response.getGlobalQuote().getPrice() == null) {
                logger.warn("No latest price for {}: {}", symbol,
                        response == null ? "empty response" : response.providerMessage());
                return Optional.empty();
            }
            return Optional.of(response.getGlobalQuote().getPrice());
        } catch (Exception e) {
            logger.error("Error fetching latest price for {}: {}", symbol, e.getMessage());
            return Optional.empty();
        }
    }

    private static boolean hasSeries(AlphaVantageDailyResponse response) {
        return response != null && response.getTimeSeries() != null && !response.getTimeSeries().isEmpty();
    }

    private static BarDTO toBar(String day, AlphaVantageDailyQuote quote) {
        LocalDate date = LocalDate.parse(day);
        return new BarDTO(
                ZonedDateTime.of(date.atTime(16, 0), MARKET_ZONE),
                parseDecimal(quote.getOpen()),
                parseDecimal(quote.getHigh()),
                parseDecimal(quote.getLow()),
                parseDecimal(quote.getClose()),
                parseDecimal(quote.getVolume())
        );
    }

    private boolean isFresh(Instant fetchedAt, Duration ttl) {
        return fetchedAt.plus(ttl).isAfter(clock.instant());
    }

    private static BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(value.trim());
    }
}
