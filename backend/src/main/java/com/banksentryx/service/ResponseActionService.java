package com.banksentryx.service;

import com.banksentryx.domain.Incident;
import com.banksentryx.domain.ResponseAction;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.IncidentRepository;
import com.banksentryx.repository.ResponseActionRepository;
import com.banksentryx.security.TenantContext;
import com.banksentryx.util.JsonUtil;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class ResponseActionService {

    private final ResponseActionRepository repo;
    private final IncidentRepository incidents;
    private final AuditLogger audit;

    public ResponseActionService(ResponseActionRepository repo, IncidentRepository incidents, AuditLogger audit) {
        this.repo = repo;
        this.incidents = incidents;
        this.audit = audit;
    }

    public Dtos.PageResponse<Dtos.ActionDto> list(int page, int size) {
        Long tid = TenantContext.requireTenantId();
        PageRequest pr = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<ResponseAction> p = repo.findByTenantIdOrderByCreatedAtDesc(tid, pr);
        List<Dtos.ActionDto> items = p.getContent().stream().map(this::toDto).toList();
        return new Dtos.PageResponse<>(items, new Dtos.PageMeta(p.getTotalElements(), page, size, p.getTotalPages()));
    }

    public List<Dtos.ActionDto> listByIncident(Long incidentId) {
        verifyIncidentOwned(incidentId);
        return repo.findByIncidentIdOrderByCreatedAtDesc(incidentId).stream().map(this::toDto).toList();
    }

    public Dtos.ActionDto get(Long id) {
        return toDto(findOwned(id));
    }

    /** Manual action request by an analyst. Goes through the policy/authorization check. */
    @Transactional
    public Dtos.ActionDto request(Dtos.ActionRequest req) {
        Long tid = TenantContext.requireTenantId();
        if (req.incidentId() != null) verifyIncidentOwned(req.incidentId());
        boolean requiresApproval = "L4".equals(req.level());
        ResponseAction a = ResponseAction.builder()
                .tenantId(tid)
                .incidentId(req.incidentId())
                .actionType(req.actionType())
                .level(req.level())
                .targetResource(req.targetResource())
                .reasonCodesJson(JsonUtil.toJson(req.reasonCodes() == null ? List.of() : req.reasonCodes()))
                .riskLevel(req.riskLevel() == null ? req.level() : req.riskLevel())
                .approvalState(requiresApproval ? "PENDING" : "AUTO")
                .executionState(Boolean.TRUE.equals(req.dryRun()) ? "SKIPPED" : (requiresApproval ? "REQUESTED" : "EXECUTED"))
                .requestedBy(TenantContext.actorName())
                .policyVersion(1)
                .idempotencyKey("act_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .build();
        if (!Boolean.TRUE.equals(req.dryRun()) && !requiresApproval) {
            a.setExecutedAt(Instant.now());
            a.setVerifiedAt(Instant.now());
        }
        a = repo.save(a);
        audit.log(TenantContext.actorName(), "ACTION_REQUEST", "response_action", String.valueOf(a.getId()),
                Map.of("actionType", a.getActionType(), "level", a.getLevel(), "dryRun", Boolean.TRUE.equals(req.dryRun())));
        return toDto(a);
    }

    /** Approve or reject a pending (L4) action. */
    @Transactional
    public Dtos.ActionDto approve(Long id, Dtos.ApprovalRequest req) {
        ResponseAction a = findOwned(id);
        if (!"PENDING".equals(a.getApprovalState())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "การกระทำนี้ไม่ได้อยู่ในสถานะ PENDING");
        }
        if (Boolean.TRUE.equals(req.approved())) {
            a.setApprovalState("APPROVED");
            a.setExecutionState("EXECUTED");
            a.setExecutedAt(Instant.now());
            a.setVerifiedAt(Instant.now());
        } else {
            a.setApprovalState("REJECTED");
            a.setExecutionState("SKIPPED");
        }
        a = repo.save(a);
        audit.log(TenantContext.actorName(), "ACTION_APPROVE", "response_action", String.valueOf(a.getId()),
                Map.of("approved", req.approved(), "reason", req.reason()));
        return toDto(a);
    }

    @Transactional
    public Dtos.ActionDto verify(Long id) {
        ResponseAction a = findOwned(id);
        a.setVerifiedAt(Instant.now());
        a = repo.save(a);
        audit.log(TenantContext.actorName(), "ACTION_VERIFY", "response_action", String.valueOf(a.getId()), Map.of());
        return toDto(a);
    }

    @Transactional
    public Dtos.ActionDto rollback(Long id) {
        ResponseAction a = findOwned(id);
        if (!"EXECUTED".equals(a.getExecutionState())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "สามารถ rollback ได้เฉพาะ action ที่ EXECUTED เท่านั้น");
        }
        a.setExecutionState("ROLLED_BACK");
        a.setRollbackReference("rb_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        a = repo.save(a);
        audit.log(TenantContext.actorName(), "ACTION_ROLLBACK", "response_action", String.valueOf(a.getId()),
                Map.of("rollbackRef", a.getRollbackReference()));
        return toDto(a);
    }

    public long countAll(Long tid) { return repo.countByTenantId(tid); }
    public long countByState(Long tid, String state) { return repo.countByTenantIdAndExecutionState(tid, state); }
    public long countPendingApproval(Long tid) { return repo.countByTenantIdAndApprovalState(tid, "PENDING"); }
    public long countByApprovalState(Long tid, String state) { return repo.countByTenantIdAndApprovalState(tid, state); }

    /** Internal: create an autonomous action from the response engine. */
    @Transactional
    public ResponseAction createInternal(Long tenantId, Long incidentId, String actionType, String level,
                                         String targetResource, List<String> reasonCodes, String requestedBy,
                                         Integer policyVersion, String riskLevel) {
        boolean requiresApproval = "L4".equals(level);
        ResponseAction a = ResponseAction.builder()
                .tenantId(tenantId)
                .incidentId(incidentId)
                .actionType(actionType)
                .level(level)
                .targetResource(targetResource)
                .reasonCodesJson(JsonUtil.toJson(reasonCodes == null ? List.of() : reasonCodes))
                .riskLevel(riskLevel)
                .approvalState(requiresApproval ? "PENDING" : "AUTO")
                .executionState(requiresApproval ? "REQUESTED" : "EXECUTED")
                .requestedBy(requestedBy)
                .policyVersion(policyVersion)
                .idempotencyKey("act_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .build();
        if (!requiresApproval) {
            a.setExecutedAt(Instant.now());
            a.setVerifiedAt(Instant.now());
        }
        a = repo.save(a);
        audit.log(tenantId, requestedBy, "ACTION_AUTONOMOUS", "response_action", String.valueOf(a.getId()),
                Map.of("actionType", actionType, "level", level, "incidentId", incidentId));
        return a;
    }

    private void verifyIncidentOwned(Long incidentId) {
        if (incidentId == null) return;
        Incident inc = incidents.findById(incidentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ incident"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(inc.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
    }

    private ResponseAction findOwned(Long id) {
        ResponseAction a = repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "ไม่พบ action"));
        Long tid = TenantContext.requireTenantId();
        if (!TenantContext.require().isSuperAdmin() && !tid.equals(a.getTenantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "ไม่ได้รับอนุญาต");
        }
        return a;
    }

    @SuppressWarnings("unchecked")
    public Dtos.ActionDto toDto(ResponseAction a) {
        List<String> reasons = a.getReasonCodesJson() == null ? List.of() :
                JsonUtil.fromJson(a.getReasonCodesJson(), List.class);
        if (reasons == null) reasons = List.of();
        return new Dtos.ActionDto(a.getId(), a.getIncidentId(), a.getActionType(), a.getLevel(),
                a.getTargetResource(), reasons, a.getRiskLevel(), a.getApprovalState(), a.getExecutionState(),
                a.getRequestedBy(), a.getPolicyVersion(), a.getIdempotencyKey(), a.getRollbackReference(),
                a.getCreatedAt(), a.getExecutedAt(), a.getVerifiedAt());
    }
}
