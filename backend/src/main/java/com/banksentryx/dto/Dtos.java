package com.banksentryx.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Consolidated DTOs used across controllers (Java 21 records). */
public final class Dtos {

    private Dtos() {}

    // ---------- Auth ----------
    public record LoginRequest(String username, String password) {}
    public record AuthResponse(String token, String tokenType, long expiresIn, UserView user) {}
    public record UserView(Long id, String username, String displayName, String role,
                           Long tenantId, String tenantCode, String tenantName, String email) {}
    public record ProfileUpdateRequest(String displayName, String email) {}
    public record ChangePasswordRequest(String currentPassword, String newPassword) {}

    // ---------- Common ----------
    public record ApiError(String error, String message, String correlationId, Instant timestamp) {}
    public record PageMeta(long total, int page, int size, int totalPages) {}
    public record PageResponse<T>(List<T> items, PageMeta meta) {}
    public record ToggleRequest(boolean enabled) {}
    public record BulkIds(List<Long> ids) {}

    // ---------- Tenant ----------
    public record TenantView(Long id, String code, String name, String description, Boolean active, Instant createdAt) {}
    public record TenantRequest(String code, String name, String description, Boolean active) {}

    // ---------- User ----------
    public record UserDto(Long id, Long tenantId, String username, String email, String displayName,
                          String role, Boolean active, Instant createdAt) {}
    public record UserRequest(String username, String password, String email, String displayName,
                              String role, Boolean active) {}

    // ---------- Connector ----------
    public record ConnectorDto(Long id, String name, String type, String status,
                               Map<String, Object> config, Instant createdAt, Instant updatedAt,
                               String lastTestStatus, String lastTestMessage, Instant lastTestAt,
                               Integer lastTestLatencyMs, Integer lastRecordsReceived) {}
    public record ConnectorRequest(String name, String type, String status, Map<String, Object> config) {}
    public record ConnectorTestStep(String name, String status, String detail, long durationMs) {}
    public record ConnectorTestResult(Long connectorId, String connectorName, String status, String mode,
                                      Instant checkedAt, long latencyMs, int recordsReceived, int eventsCreated,
                                      String message, List<ConnectorTestStep> steps,
                                      List<TransactionDto> transactions) {}

    // ---------- Transactions ----------
    public record TransactionDto(Long id, String transactionId, String sourceSystem, Long connectorId,
                                 BigDecimal amount, String currency, String status, String channel,
                                 String fromAccount, String toAccount, String customerName, String merchant,
                                 BigDecimal riskScore, String riskLevel, BigDecimal riskConfidence,
                                 List<String> riskEvidence, Instant eventTime, Boolean processed) {}
    public record TransactionSimulationRequest(Integer count, String scenario, Long connectorId, Instant eventTime) {}

    // ---------- Detection Rule ----------
    public record RuleDto(Long id, String name, String description, String eventType,
                          List<Condition> conditions, String severity, Boolean enabled,
                          Integer priority, Integer version, Instant createdAt, Instant updatedAt) {}
    public record RuleRequest(String name, String description, String eventType,
                              List<Condition> conditions, String severity, Boolean enabled, Integer priority) {}
    public record Condition(String field, String operator, String value) {}

    // ---------- Response Policy ----------
    public record PolicyDto(Long id, String name, String description, String level,
                            String actionType, List<Condition> conditions,
                            Boolean autoExecute, Boolean requiresApproval, Boolean enabled,
                            Instant createdAt, Instant updatedAt) {}
    public record PolicyRequest(String name, String description, String level, String actionType,
                                List<Condition> conditions, Boolean autoExecute,
                                Boolean requiresApproval, Boolean enabled) {}

    // ---------- Security Event ----------
    public record EventDto(Long id, String eventId, String eventType, String sourceSystem,
                           Long connectorId, Instant eventTime, Instant ingestionTime,
                           List<Map<String, Object>> entities, Map<String, Object> attributes,
                           BigDecimal riskScore, String riskLevel, BigDecimal riskConfidence,
                           List<String> riskEvidence, Boolean processed,
                           String traceId, String schemaVersion, Instant createdAt) {}
    public record EventIngestRequest(String eventType, String sourceSystem, Long connectorId,
                                     Instant eventTime, List<Map<String, Object>> entities,
                                     Map<String, Object> attributes, String traceId,
                                     String idempotencyKey) {}

    // ---------- Incident ----------
    public record IncidentDto(Long id, String title, String severity, String status,
                              BigDecimal riskScore, BigDecimal confidence,
                              List<Map<String, Object>> affectedEntities, String summary,
                              Instant createdAt, Instant updatedAt, Instant closedAt, String verdict) {}
    public record IncidentUpdateRequest(String status, String severity, String summary, String verdict) {}
    public record IncidentTimelineEvent(Long id, String eventId, String eventType, String sourceSystem,
                                        Instant eventTime, Instant ingestionTime, Instant processedAt,
                                        String riskLevel, BigDecimal riskScore, BigDecimal confidence,
                                        List<String> evidence, List<Map<String, Object>> entities,
                                        String traceId) {}

    // ---------- Evidence ----------
    public record EvidenceDto(Long id, Long incidentId, String type, Map<String, Object> content,
                              String source, Instant collectedAt, String hash) {}
    public record EvidenceRequest(String type, Map<String, Object> content, String source) {}

    // ---------- Response Action ----------
    public record ActionDto(Long id, Long incidentId, String actionType, String level,
                            String targetResource, List<String> reasonCodes, String riskLevel,
                            String approvalState, String executionState, String requestedBy,
                            Integer policyVersion, String idempotencyKey, String rollbackReference,
                            Instant createdAt, Instant executedAt, Instant verifiedAt) {}
    public record ActionRequest(Long incidentId, String actionType, String level,
                                String targetResource, List<String> reasonCodes, String riskLevel,
                                Boolean dryRun) {}
    public record ApprovalRequest(Boolean approved, String reason) {}

    // ---------- Audit ----------
    public record AuditDto(Long id, Long tenantId, String actor, String action,
                           String resourceType, String resourceId, Map<String, Object> details,
                           Instant timestamp, String hash, String prevHash) {}

    // ---------- AI Agent ----------
    public record AgentDto(Long id, String name, String role, String purpose,
                           List<String> toolAllowlist, Integer tokenBudget, Integer timeoutSec,
                           Integer maxSteps, String modelVersion, String promptVersion,
                           Boolean enabled, Instant createdAt, Instant updatedAt) {}
    public record AgentRequest(String name, String role, String purpose, List<String> toolAllowlist,
                               Integer tokenBudget, Integer timeoutSec, Integer maxSteps,
                               String modelVersion, String promptVersion, Boolean enabled) {}

    // ---------- Threat Intel ----------
    public record ThreatIntelDto(Long id, String indicatorType, String indicatorValue,
                                 String reputation, String source, BigDecimal confidence,
                                 Instant firstSeen, Instant lastSeen, Instant expiresAt, String license) {}
    public record ThreatIntelRequest(String indicatorType, String indicatorValue, String reputation,
                                     String source, BigDecimal confidence, Instant expiresAt, String license) {}

    // ---------- AI Investigation ----------
    public record AISessionDto(Long id, Long incidentId, Long agentId, String status,
                               List<Map<String, Object>> messages, Integer tokenUsed,
                               Instant createdAt, Instant updatedAt) {}
    public record AIAskRequest(Long incidentId, Long agentId, String question) {}
    public record AIAskResponse(Long sessionId, String answer, Integer tokenUsed, List<String> toolsUsed) {}

    // ---------- System Setting ----------
    public record SettingDto(Long id, String category, String key, String value, Instant updatedAt) {}
    public record SettingRequest(String category, String key, String value) {}
    public record SettingsUpdateRequest(List<SettingRequest> settings) {}

    // ---------- Dashboard / Analytics ----------
    public record DashboardSummary(long totalEvents, long totalIncidents, long activeIncidents,
                                   long criticalIncidents, long totalActions, long pendingActions,
                                   long failedActions, BigDecimal avgRiskScore,
                                   List<RecentIncident> recentIncidents,
                                   Map<String, Long> eventsByLevel,
                                   Map<String, Long> incidentsBySeverity,
                                   Map<String, Long> actionsByState,
                                   Boolean killSwitch) {}
    public record RecentIncident(Long id, String title, String severity, String status,
                                 BigDecimal riskScore, Instant createdAt) {}
    public record AnalyticsResult(Map<String, Object> metrics, List<Map<String, Object>> series) {}
    public record SecurityOverview(long activeIncidents, long criticalThreats, long highThreats,
                                   long highRiskTransactions, long attackChains, long blockchainRisk,
                                   long apiThreats, long aiAgentThreats, long autonomousActions,
                                   long activePolicies, long approvalActions, long rejectedActions,
                                   long rollbackActions, long executionFailures, long honeypotRuns24h,
                                   long pendingEvents, long reviewedIncidents7d, long falsePositiveIncidents7d,
                                   List<MetricPoint> falsePositiveTrend,
                                   double detectionLatencyRecentP95Ms, long detectionLatencyRecentSampleCount,
                                   double detectionLatencyP95Ms, long detectionLatencySampleCount,
                                   double detectionLatency24hP95Ms, long detectionLatency24hSampleCount,
                                   double apiLatencyP50Ms, double apiLatencyP95Ms, double apiRequestsPerSecond,
                                   long apiSampleCount, long apiErrorCount, double observedApiAvailabilityPercent,
                                   long targetDetectionLatencyP95Ms, long targetApiLatencyP95Ms,
                                   String measurementWindow) {}
    public record MetricPoint(String date, long value) {}
    public record SecurityLabScenario(String code, String name, String category, String technique,
                                      String severity, String description) {}
    public record SecurityLabRunDto(Long id, String scenarioCode, String attackFamily, String severity,
                                    String attackerView, String defenseOutcome, BigDecimal confidence,
                                    List<String> evidence, Instant runAt) {}
    public record SecurityLabRunRequest(String scenarioCode) {}
    public record HealthStatus(String status, String version, String tenant, Boolean simulatorEnabled,
                               Boolean killSwitch, Instant timestamp) {}
}
