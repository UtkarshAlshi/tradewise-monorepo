package com.tradewise.backtestingservice.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.tradewise.backtestingservice.dto.BacktestRequest;
import com.tradewise.backtestingservice.dto.response.BacktestReportResponse;
import com.tradewise.backtestingservice.exception.BacktestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BacktestingServiceTest {

    private static final UUID STRATEGY_ID = UUID.randomUUID();
    private static final String STRATEGY = """
            {"id":"%s","name":"Dip buyer","userEmail":"me@example.com","rules":[
              {"id":1,"action":"BUY","conditions":[{"indicatorA":"PRICE","indicatorAParams":{},
                "operator":"LESS_THAN","indicatorBType":"VALUE","indicatorBValue":"11","indicatorBParams":{}}]},
              {"id":2,"action":"SELL","conditions":[{"indicatorA":"PRICE","indicatorAParams":{},
                "operator":"GREATER_THAN","indicatorBType":"VALUE","indicatorBValue":"14","indicatorBParams":{}}]}
            ]}""".formatted(STRATEGY_ID);
    private static final String BARS = """
            [{"endTime":"2024-01-02T16:00:00-05:00","open":10,"high":10,"low":10,"close":10,"volume":1},
             {"endTime":"2024-01-03T16:00:00-05:00","open":15,"high":15,"low":15,"close":15,"volume":1}]""";

    private MockRestServiceServer server;
    private BacktestingService service;

    @BeforeEach
    void setUp() {
        RestTemplate restTemplate = new RestTemplate();
        server = MockRestServiceServer.bindTo(restTemplate).build();
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        service = new BacktestingService(restTemplate, mapper, "http://strategy", "http://market");
    }

    private BacktestRequest request() {
        BacktestRequest request = new BacktestRequest();
        request.setStrategyId(STRATEGY_ID);
        request.setSymbol(" ibm ");
        request.setStartDate(LocalDate.of(2024, 1, 1));
        request.setEndDate(LocalDate.of(2024, 1, 31));
        request.setInitialCash(new BigDecimal("1000"));
        return request;
    }

    @Test
    void runsEndToEndAgainstDownstreamServices() {
        server.expect(requestTo("http://strategy/api/strategies/" + STRATEGY_ID + "/internal"))
                .andExpect(header("X-User-Email", "me@example.com"))
                .andRespond(withSuccess(STRATEGY, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith("http://market/api/market-data/history/internal?symbol=IBM")))
                .andRespond(withSuccess(BARS, MediaType.APPLICATION_JSON));

        BacktestReportResponse report = service.runBacktest(request(), "me@example.com");

        assertThat(report.getSymbol()).isEqualTo("IBM");
        assertThat(report.getTotalTrades()).isEqualTo(1);
        assertThat(report.getFinalEquity()).isEqualByComparingTo("1500");
        server.verify();
    }

    @Test
    void propagatesDownstreamStatusAndMessage() {
        server.expect(requestTo(startsWith("http://strategy/")))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"status\":404,\"message\":\"Strategy not found\"}"));

        assertThatThrownBy(() -> service.runBacktest(request(), "me@example.com"))
                .isInstanceOf(BacktestException.class)
                .hasMessage("Strategy not found")
                .extracting(e -> ((BacktestException) e).getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void refusesSomeoneElsesStrategy() {
        server.expect(requestTo(startsWith("http://strategy/")))
                .andRespond(withSuccess(STRATEGY, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> service.runBacktest(request(), "intruder@example.com"))
                .isInstanceOf(BacktestException.class)
                .extracting(e -> ((BacktestException) e).getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
    }
}
