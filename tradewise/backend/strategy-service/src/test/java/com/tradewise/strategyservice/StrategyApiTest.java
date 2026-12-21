package com.tradewise.strategyservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class StrategyApiTest {

    private static final String OWNER = "quant@example.com";

    private static final String RSI_STRATEGY = """
            {"name":"RSI mean reversion","description":"",
             "rules":[
               {"action":"buy","conditions":[{"indicatorA":"rsi","indicatorAParams":{"period":" 14 "},
                 "operator":"crosses_above","indicatorBType":"VALUE","indicatorBValue":"30"}]},
               {"action":"SELL","conditions":[{"indicatorA":"PRICE","indicatorAParams":{"period":"99"},
                 "operator":"CROSSES_BELOW","indicatorBType":"INDICATOR","indicatorBValue":"sma",
                 "indicatorBParams":{"period":"20"}}]}
             ]}
            """;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createReadListAndDelete() throws Exception {
        String json = mvc.perform(post("/api/strategies").header("X-User-Email", OWNER)
                        .contentType(MediaType.APPLICATION_JSON).content(RSI_STRATEGY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.buyRules").value(1))
                .andExpect(jsonPath("$.sellRules").value(1))
                .andExpect(jsonPath("$.totalConditions").value(2))
                .andReturn().getResponse().getContentAsString();
        String id = objectMapper.readTree(json).get("id").asText();

        mvc.perform(get("/api/strategies/" + id).header("X-User-Email", OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rules.length()").value(2))
                // values are normalised on the way in
                .andExpect(jsonPath("$.rules[?(@.action=='BUY')].conditions[0].indicatorAParams.period").value("14"))
                .andExpect(jsonPath("$.rules[?(@.action=='SELL')].conditions[0].indicatorAParams.period").doesNotExist());

        mvc.perform(get("/api/strategies").header("X-User-Email", OWNER))
                .andExpect(jsonPath("$[0].name").value("RSI mean reversion"));

        mvc.perform(get("/api/strategies/" + id).header("X-User-Email", "intruder@example.com"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/strategies/" + id).header("X-User-Email", "intruder@example.com"))
                .andExpect(status().isForbidden());

        mvc.perform(delete("/api/strategies/" + id).header("X-User-Email", OWNER))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/strategies/" + id + "/internal").header("X-User-Email", OWNER))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidDefinitionsWith400() throws Exception {
        String noBuyRule = """
                {"name":"Only sells","rules":[{"action":"SELL","conditions":[{"indicatorA":"PRICE",
                 "operator":"GREATER_THAN","indicatorBType":"VALUE","indicatorBValue":"10"}]}]}
                """;
        mvc.perform(post("/api/strategies").header("X-User-Email", OWNER)
                        .contentType(MediaType.APPLICATION_JSON).content(noBuyRule))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A strategy needs at least one BUY rule"));

        String badIndicator = """
                {"name":"Bad","rules":[{"action":"BUY","conditions":[{"indicatorA":"MACD",
                 "operator":"GREATER_THAN","indicatorBType":"VALUE","indicatorBValue":"10"}]}]}
                """;
        mvc.perform(post("/api/strategies").header("X-User-Email", OWNER)
                        .contentType(MediaType.APPLICATION_JSON).content(badIndicator))
                .andExpect(status().isBadRequest());

        String missingPeriod = """
                {"name":"No period","rules":[{"action":"BUY","conditions":[{"indicatorA":"SMA",
                 "operator":"GREATER_THAN","indicatorBType":"VALUE","indicatorBValue":"10"}]}]}
                """;
        mvc.perform(post("/api/strategies").header("X-User-Email", OWNER)
                        .contentType(MediaType.APPLICATION_JSON).content(missingPeriod))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("indicatorAParams.period is required for indicator SMA"));
    }
}
