package com.freetravel.common.error;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AgentTaskErrorsTest {

    @Test
    void codeOfUsesNumericString() {
        assertThat(AgentTaskErrors.codeOf(ErrorCode.AGENT_FAILED)).isEqualTo("50010");
        assertThat(AgentTaskErrors.codeOf(ErrorCode.RATE_LIMITED)).isEqualTo("42900");
    }

    @Test
    void messageForGroundingFailure() {
        String msg = AgentTaskErrors.messageFor(new IllegalStateException("no grounded poiId for PAR"));
        assertThat(msg).contains("法国/瑞士");
    }

    @Test
    void resolveCodeFromBusinessException() {
        BusinessException ex = new BusinessException(ErrorCode.RATE_LIMITED, "Token 预算已用尽");
        assertThat(AgentTaskErrors.resolveCode(ex)).isEqualTo(ErrorCode.RATE_LIMITED);
        assertThat(AgentTaskErrors.messageFor(ex)).isEqualTo("Token 预算已用尽");
    }
}
