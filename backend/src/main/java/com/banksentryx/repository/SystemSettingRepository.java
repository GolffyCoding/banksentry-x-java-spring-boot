package com.banksentryx.repository;

import com.banksentryx.domain.SystemSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SystemSettingRepository extends JpaRepository<SystemSetting, Long> {
    List<SystemSetting> findByTenantIdOrTenantIdIsNull(Long tenantId);
    List<SystemSetting> findByTenantIdAndCategory(Long tenantId, String category);
    Optional<SystemSetting> findByTenantIdAndCategoryAndKey(Long tenantId, String category, String key);
}
