package com.tradewise.portfolioservice;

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
class PortfolioApiTest {

    private final String OWNER = "owner-" + java.util.UUID.randomUUID() + "@example.com";
    private final String OTHER = "other-" + java.util.UUID.randomUUID() + "@example.com";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String createPortfolio(String user, String name) throws Exception {
        String json = mvc.perform(post("/api/portfolios").header("X-User-Email", user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"description\":\"  \"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("id").asText();
    }

    private String addAsset(String user, String portfolioId) throws Exception {
        String json = mvc.perform(post("/api/portfolios/" + portfolioId + "/assets").header("X-User-Email", user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"symbol\":\" ibm \",\"quantity\":10,\"purchasePrice\":150.5,"
                                + "\"purchaseDate\":\"2024-03-01T10:00:00\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.symbol").value("IBM"))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(json).get("id").asText();
    }

    @Test
    void fullPortfolioLifecycle() throws Exception {
        String id = createPortfolio(OWNER, "Growth");
        String assetId = addAsset(OWNER, id);

        mvc.perform(get("/api/portfolios/" + id).header("X-User-Email", OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Growth"));

        mvc.perform(put("/api/portfolios/" + id).header("X-User-Email", OWNER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Growth 2\",\"description\":\"Tech\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Growth 2"))
                .andExpect(jsonPath("$.description").value("Tech"));

        mvc.perform(get("/api/portfolios/assets").header("X-User-Email", OWNER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mvc.perform(delete("/api/portfolios/" + id + "/assets/" + assetId).header("X-User-Email", OWNER))
                .andExpect(status().isNoContent());

        addAsset(OWNER, id);
        mvc.perform(delete("/api/portfolios/" + id).header("X-User-Email", OWNER))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/portfolios/" + id).header("X-User-Email", OWNER))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/portfolios/assets").header("X-User-Email", OWNER))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void otherUsersCannotReadOrModifyAPortfolio() throws Exception {
        String id = createPortfolio(OWNER, "Private");
        String assetId = addAsset(OWNER, id);

        mvc.perform(get("/api/portfolios/" + id + "/assets").header("X-User-Email", OTHER))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/portfolios/" + id + "/assets/" + assetId).header("X-User-Email", OTHER))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/portfolios/" + id).header("X-User-Email", OTHER))
                .andExpect(status().isForbidden());

        // An asset cannot be deleted through a different portfolio of the attacker.
        String othersPortfolio = createPortfolio(OTHER, "Mine");
        mvc.perform(delete("/api/portfolios/" + othersPortfolio + "/assets/" + assetId).header("X-User-Email", OTHER))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidRequestsReturn4xx() throws Exception {
        mvc.perform(get("/api/portfolios")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/portfolios/not-a-uuid").header("X-User-Email", OWNER))
                .andExpect(status().isBadRequest());

        String id = createPortfolio(OWNER, "Validation");
        mvc.perform(post("/api/portfolios/" + id + "/assets").header("X-User-Email", OWNER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"symbol\":\"IBM;DROP\",\"quantity\":-1,\"purchasePrice\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists())
                .andExpect(jsonPath("$.fieldErrors.symbol").exists());
    }
}
