package com.banksentryx.service;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

class SecurityLabDetectionServiceTest {
    private final SecurityLabDetectionService detector = new SecurityLabDetectionService();

    static Stream<String> labScenarios() {
        return Stream.of("CREDENTIAL_STUFFING", "API_ENUMERATION", "SQLI_PROBE", "PATH_TRAVERSAL",
                "SSRF_PROBE", "PROMPT_INJECTION", "TOOL_ABUSE", "TOKEN_REPLAY", "RATE_ABUSE",
                "CLOUD_PRIVILEGE_ESCALATION", "DATA_EXFILTRATION", "BLOCKCHAIN_REORG", "HONEYPOT_CREDENTIAL");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.MethodSource("labScenarios")
    void syntheticScenarioIsDetectedAndContainedByLabRules(String scenario) {
        SecurityLabDetectionService.Evaluation evaluation = detector.evaluate(scenario);
        assertTrue(evaluation.detected(), scenario);
        assertTrue(evaluation.contained(), scenario);
        assertFalse(evaluation.evidence().isEmpty(), scenario);
    }

    @Test
    void newIncidentsDefaultToUnreviewedVerdict() {
        assertEquals("UNREVIEWED", com.banksentryx.domain.Incident.builder().title("synthetic").build().getVerdict());
    }

    @Test
    void honeypotShowsDecoySuccessAndRecordsCanaryDetectionEvidence() {
        List<String> evidence = detector.evaluate("HONEYPOT_CREDENTIAL").evidence();
        assertTrue(evidence.stream().anyMatch(item -> item.contains("สำเร็จจำลอง")));
        assertTrue(evidence.stream().anyMatch(item -> item.contains("canary credential")));
        assertTrue(evidence.stream().anyMatch(item -> item.contains("กัก session")));
    }

    @Test
    void unknownScenariosCannotFallThroughToContainment() {
        assertThrows(IllegalArgumentException.class, () -> detector.evaluate("UNLISTED_SCENARIO"));
    }
}
