package com.banksentryx.repository;

import com.banksentryx.domain.Connector;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ConnectorRepository extends JpaRepository<Connector, Long> {
    List<Connector> findByTenantId(Long tenantId);
    List<Connector> findByTenantIdAndType(Long tenantId, String type);
}
