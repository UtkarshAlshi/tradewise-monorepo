package com.tradewise.notificationservice.service;

import com.tradewise.notificationservice.dto.strategy.StrategyDefinition;
import com.tradewise.notificationservice.repository.NotificationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"notification.monitor.bar-seconds=1", "notification.monitor.cooldown=PT0S"})
@AutoConfigureMockMvc
class MonitorFlowTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private MonitorService monitorService;

    @Autowired
    private NotificationRepository notificationRepository;

    @MockitoBean
    private StrategyClient strategyClient;

    @Test
    void monitorFiresOnceWhenRuleBecomesTrue() throws Exception {
        String user = "trader-" + UUID.randomUUID() + "@example.com";
        UUID strategyId = UUID.randomUUID();
        StrategyDefinition def = RuleEvaluatorTest.strategy("BUY",
                RuleEvaluatorTest.condition("PRICE", Map.of(), "GREATER_THAN", "VALUE", "100", Map.of()));
        def.setId(strategyId);
        def.setName("Breakout");
        def.setUserEmail(user);
        when(strategyClient.fetch(eq(strategyId), eq(user))).thenReturn(def);

        mvc.perform(post("/api/notifications/monitors").header("X-User-Email", user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"strategyId\":\"" + strategyId + "\",\"symbol\":\"tst\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.symbol").value("TST"))
                .andExpect(jsonPath("$.active").value(true));

        mvc.perform(post("/api/notifications/monitors").header("X-User-Email", user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"strategyId\":\"" + strategyId + "\",\"symbol\":\"TST\"}"))
                .andExpect(status().isConflict());

        monitorService.onPrice("TST", new BigDecimal("90"));   // baseline: condition false
        monitorService.onPrice("TST", new BigDecimal("95"));   // still false
        monitorService.onPrice("TST", new BigDecimal("105"));  // false -> true: fires
        monitorService.onPrice("TST", new BigDecimal("110"));  // stays true: no new alert

        mvc.perform(get("/api/notifications").header("X-User-Email", user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].signal").value("BUY"))
                .andExpect(jsonPath("$[0].symbol").value("TST"))
                .andExpect(jsonPath("$[0].read").value(false));

        mvc.perform(get("/api/notifications/summary").header("X-User-Email", user))
                .andExpect(jsonPath("$.unreadNotifications").value(1))
                .andExpect(jsonPath("$.activeMonitors").value(1));

        mvc.perform(post("/api/notifications/read-all").header("X-User-Email", user))
                .andExpect(jsonPath("$.updated").value(1));

        // Another user can neither see nor change it.
        mvc.perform(get("/api/notifications").header("X-User-Email", "someone@else.com"))
                .andExpect(jsonPath("$.length()").value(0));
        Long id = notificationRepository.findAll().stream()
                .filter(n -> n.getUserEmail().equals(user)).findFirst().orElseThrow().getId();
        mvc.perform(delete("/api/notifications/" + id).header("X-User-Email", "someone@else.com"))
                .andExpect(status().isNotFound());

        assertThat(notificationRepository.countByUserEmailAndReadFalse(user)).isZero();
    }

    @Test
    void websocketHandshakeRequiresAuthenticatedUser() throws Exception {
        mvc.perform(get("/ws/info")).andExpect(status().isUnauthorized());
        mvc.perform(get("/ws/info").header("X-User-Email", "a@b.com")).andExpect(status().isOk());
    }
}
