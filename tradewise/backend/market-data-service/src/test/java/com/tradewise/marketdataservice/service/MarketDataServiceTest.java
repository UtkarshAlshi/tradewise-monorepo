package com.tradewise.marketdataservice.service;

import com.tradewise.marketdataservice.dto.BarDTO;
import com.tradewise.marketdataservice.exception.MarketDataException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

class MarketDataServiceTest {

    private static final String DAILY = """
            {"Time Series (Daily)": {
              "2024-01-04": {"1. open":"10","2. high":"11","3. low":"9","4. close":"10.5","5. volume":"100"},
              "2024-01-02": {"1. open":"9","2. high":"10","3. low":"8","4. close":"9.5","5. volume":"100"},
              "2024-01-03": {"1. open":"9.5","2. high":"10.5","3. low":"9","4. close":"10","5. volume":"100"}
            }}
            """;
    private static final String PREMIUM = "{\"Information\":\"Thank you for using Alpha Vantage! outputsize=full is a premium feature\"}";

    private RestTemplate restTemplate;
    private MockRestServiceServer server;
    private LivePriceStore liveStore;
    private MarketDataService service;

    @BeforeEach
    void setUp() {
        restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();
        liveStore = new LivePriceStore();
        service = new MarketDataService(restTemplate, liveStore);
        ReflectionTestUtils.setField(service, "baseUrl", "http://av.test/query");
        ReflectionTestUtils.setField(service, "apiKey", "k");
    }

    @Test
    void fallsBackToCompactWhenFullHistoryIsPremium_andCachesTheSeries() {
        server.expect(requestTo(startsWith("http://av.test/query"))).andExpect(queryParam("outputsize", "full"))
                .andRespond(withSuccess(PREMIUM, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("http://av.test/query"))).andExpect(queryParam("outputsize", "compact"))
                .andRespond(withSuccess(DAILY, MediaType.APPLICATION_JSON));

        List<BarDTO> bars = service.getHistoricalData("ibm", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 3));
        assertThat(bars).extracting(b -> b.getEndTime().toLocalDate().toString())
                .containsExactly("2024-01-02", "2024-01-03");

        // Second call in another range is served from cache: no further HTTP requests expected.
        assertThat(service.getHistoricalData("IBM", LocalDate.of(2024, 1, 4), LocalDate.of(2024, 1, 4))).hasSize(1);
        server.verify();
    }

    @Test
    void outOfRangeRequestExplainsAvailableRange() {
        server.expect(ExpectedCount.once(), requestTo(startsWith("http://av.test/query")))
                .andRespond(withSuccess(DAILY, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.getHistoricalData("IBM", LocalDate.of(2020, 1, 1), LocalDate.of(2020, 2, 1)))
                .isInstanceOf(MarketDataException.class)
                .hasMessageContaining("Available range: 2024-01-02 to 2024-01-04")
                .extracting(e -> ((MarketDataException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void providerRefusalIsReportedAsServiceUnavailable() {
        server.expect(ExpectedCount.twice(), requestTo(startsWith("http://av.test/query")))
                .andRespond(withSuccess(PREMIUM, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.getHistoricalData("AAPL", LocalDate.of(2024, 1, 1), LocalDate.of(2024, 2, 1)))
                .isInstanceOf(MarketDataException.class)
                .hasMessageContaining("premium")
                .extracting(e -> ((MarketDataException) e).getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void livePricesTakePriorityAndQuotesAreCached() {
        liveStore.update("AAPL", new BigDecimal("190.12"));
        assertThat(service.getLatestPrice("aapl")).contains(new BigDecimal("190.12"));

        server.expect(ExpectedCount.once(), requestTo(startsWith("http://av.test/query")))
                .andExpect(queryParam("function", "GLOBAL_QUOTE"))
                .andRespond(withSuccess("{\"Global Quote\":{\"01. symbol\":\"IBM\",\"05. price\":\"171.50\"}}",
                        MediaType.APPLICATION_JSON));

        assertThat(service.getLatestPrice("IBM")).contains(new BigDecimal("171.50"));
        assertThat(service.getLatestPrice("IBM")).contains(new BigDecimal("171.50")); // cached
        server.verify();

        assertThat(liveStore.get("AAPL", Duration.ZERO.minusSeconds(1))).isEmpty();
    }

    @Test
    void rejectsSuspiciousSymbols() {
        assertThatThrownBy(() -> service.getLatestPrice("IBM&apikey=steal"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getHistoricalData("IBM", LocalDate.of(2024, 2, 1), LocalDate.of(2024, 1, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsOversizedBatchesInsteadOfDroppingSymbols() {
        List<String> symbols = java.util.stream.IntStream.range(0, 26).mapToObj(i -> "S" + i).toList();
        assertThatThrownBy(() -> service.getLatestPrices(symbols))
                .isInstanceOf(MarketDataException.class)
                .hasMessageContaining("At most 25")
                .extracting(e -> ((MarketDataException) e).getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
