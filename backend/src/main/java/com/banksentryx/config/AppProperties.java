package com.banksentryx.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Getter
@Setter
@Configuration
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private Jwt jwt = new Jwt();
    private String defaultTenant = "tenant_demo";
    private Cors cors = new Cors();
    private EventSimulator eventSimulator = new EventSimulator();
    private boolean killSwitch = false;

    @Getter @Setter
    public static class Jwt {
        private String secret = "change-this-jwt-secret-in-production-please-use-a-long-random-string";
        private long expirationMs = 86400000L;
        private String issuer = "banksentryx";
    }

    @Getter @Setter
    public static class Cors {
        private String allowedOrigins = "http://localhost:3000";
    }

    @Getter @Setter
    public static class EventSimulator {
        private boolean enabled = true;
        private long intervalMs = 8000L;
    }
}
