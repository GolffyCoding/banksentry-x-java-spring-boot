package com.banksentryx.service;

import com.banksentryx.config.AppProperties;
import com.banksentryx.domain.SystemSetting;
import com.banksentryx.dto.Dtos;
import com.banksentryx.engine.AuditLogger;
import com.banksentryx.repository.SystemSettingRepository;
import com.banksentryx.security.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class SystemSettingService {

    private final SystemSettingRepository repo;
    private final AuditLogger audit;
    private final AppProperties props;

    public SystemSettingService(SystemSettingRepository repo, AuditLogger audit, AppProperties props) {
        this.repo = repo;
        this.audit = audit;
        this.props = props;
    }

    public List<Dtos.SettingDto> list(String category) {
        Long tid = TenantContext.requireTenantId();
        List<SystemSetting> all = category == null || category.isBlank()
                ? repo.findByTenantIdOrTenantIdIsNull(tid)
                : repo.findByTenantIdAndCategory(tid, category);
        return all.stream().map(this::toDto).toList();
    }

    @Transactional
    public Dtos.SettingDto upsert(Dtos.SettingRequest req) {
        Long tid = TenantContext.requireTenantId();
        SystemSetting s = repo.findByTenantIdAndCategoryAndKey(tid, req.category(), req.key())
                .orElseGet(() -> {
                    SystemSetting ns = new SystemSetting();
                    ns.setTenantId(tid);
                    ns.setCategory(req.category());
                    ns.setKey(req.key());
                    return ns;
                });
        s.setValue(req.value());
        s = repo.save(s);
        audit.log(TenantContext.actorName(), "SETTING_UPSERT", "system_setting",
                String.valueOf(s.getId()), Map.of("category", s.getCategory(), "key", s.getKey()));
        return toDto(s);
    }

    @Transactional
    public List<Dtos.SettingDto> bulkUpsert(Dtos.SettingsUpdateRequest req) {
        return req.settings().stream().map(this::upsert).toList();
    }

    /** Read runtime settings — used by engines to honour admin-tunable thresholds. */
    public Map<String, String> runtimeSettings(Long tenantId) {
        Map<String, String> out = new HashMap<>();
        // Defaults
        out.put("detection.highRiskThreshold", "70");
        out.put("detection.criticalRiskThreshold", "85");
        out.put("detection.autoCreateIncidentThreshold", "60");
        out.put("response.autoExecuteL2", "true");
        out.put("response.autoExecuteL3", "true");
        out.put("response.l4RequiresApproval", "true");
        out.put("response.killSwitch", String.valueOf(props.isKillSwitch()));
        out.put("simulator.defaultSeverity", "MEDIUM");
        // Overrides from DB
        for (SystemSetting s : repo.findByTenantIdOrTenantIdIsNull(tenantId)) {
            out.put(s.getCategory() + "." + s.getKey(), s.getValue());
        }
        return out;
    }

    public boolean killSwitch() {
        return Boolean.TRUE.equals(props.isKillSwitch());
    }

    public Optional<String> get(Long tenantId, String category, String key) {
        return repo.findByTenantIdAndCategoryAndKey(tenantId, category, key).map(SystemSetting::getValue);
    }

    public Dtos.SettingDto toDto(SystemSetting s) {
        return new Dtos.SettingDto(s.getId(), s.getCategory(), s.getKey(), s.getValue(), s.getUpdatedAt());
    }
}
