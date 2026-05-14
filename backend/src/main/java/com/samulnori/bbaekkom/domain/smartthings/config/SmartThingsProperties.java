package com.samulnori.bbaekkom.domain.smartthings.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "smartthings")
public class SmartThingsProperties {

    private String apiBaseUrl = "https://api.smartthings.com";
    private String authBaseUrl = "https://api.smartthings.com/oauth/authorize";
    private String tokenUrl = "https://api.smartthings.com/oauth/token";
    private String clientId;
    private String clientSecret;
    private String redirectUri;
    private String tokenSecret;
    private int connectTimeoutMs = 3000;
    private int responseTimeoutMs = 10000;
}
