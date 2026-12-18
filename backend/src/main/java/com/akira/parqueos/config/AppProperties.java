package com.akira.parqueos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Bootstrap bootstrap, String frontendUrl, String mailFrom) {

    public record Jwt(String secret, int accessTokenMinutes, int refreshTokenDays) {
    }

    public record Bootstrap(String adminUsername, String adminEmail, String adminPassword) {
    }
}
