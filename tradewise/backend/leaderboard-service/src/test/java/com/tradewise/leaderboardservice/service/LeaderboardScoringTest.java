package com.tradewise.leaderboardservice.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LeaderboardScoringTest {

    @Test
    void masksEmails() {
        assertThat(LeaderboardService.maskEmail("utkarsh@gmail.com")).isEqualTo("ut***@gmail.com");
        assertThat(LeaderboardService.maskEmail("ab@x.io")).isEqualTo("a***@x.io");
        assertThat(LeaderboardService.maskEmail(null)).isEqualTo("anonymous");
    }
}
