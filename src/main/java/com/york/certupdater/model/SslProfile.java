package com.york.certupdater.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

import java.util.List;

/**
 * F5 Client SSL Profile 資訊
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class SslProfile {

    private String name;
    private String fullPath;
    private String cert;
    private String key;
    private String chain;

    /**
     * SSL Profile 清單包裝
     */
    @Data
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class SslProfileList {
        private List<SslProfile> items;
    }
}
