package com.banksentryx.config;

import com.banksentryx.repository.TenantRepository;
import com.banksentryx.service.TransactionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Order(2)
public class DemoTransactionSeeder implements CommandLineRunner {

    private final TenantRepository tenants;
    private final TransactionService transactions;

    public DemoTransactionSeeder(TenantRepository tenants, TransactionService transactions) {
        this.tenants = tenants;
        this.transactions = transactions;
    }

    @Override
    public void run(String... args) {
        tenants.findAll().forEach(tenant -> {
            int created = transactions.seedDemoTransactions(tenant.getId());
            if (created > 0) log.info("DemoTransactionSeeder: สร้างธุรกรรมตัวอย่าง {} รายการ tenant={}", created, tenant.getCode());
        });
    }
}
