package com.york.certupdater.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * F5 憑證資訊
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class CertInfo {

    private String name;
    private String fullPath;
    private String subject;
    private String issuer;

    @JsonProperty("expirationDate")
    private Long expirationDate; // Unix timestamp

    @JsonProperty("expirationString")
    private String expirationString;

    /**
     * 回傳到期日的可讀字串
     */
    public String getExpirationDateFormatted() {
        if (expirationDate == null) return "未知";
        LocalDateTime dt = LocalDateTime.ofInstant(
                Instant.ofEpochSecond(expirationDate), ZoneId.systemDefault());
        return dt.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    /**
     * 計算距離到期還有幾天
     */
    public long getDaysUntilExpiry() {
        if (expirationDate == null) return -1;
        long nowSeconds = Instant.now().getEpochSecond();
        return (expirationDate - nowSeconds) / 86400;
    }

    /**
     * 憑證清單包裝
     */
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CertList {
        private List<CertInfo> items;
    }
}
