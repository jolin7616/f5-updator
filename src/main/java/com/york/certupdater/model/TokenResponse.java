package com.york.certupdater.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * F5 Auth Token 回應
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class TokenResponse {

    private TokenDetail token;

    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class TokenDetail {
        private String token;
        @JsonProperty("startTime")
        private String startTime;
        @JsonProperty("expirationTime")
        private String expirationTime;
    }

    public String getTokenValue() {
        return token != null ? token.getToken() : null;
    }
}
