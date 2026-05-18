package com.york.certupdater.config;

import lombok.Data;

/**
 * 對應 application.yml 的設定模型
 */
@Data
public class AppConfig {

    private F5Config f5 = new F5Config();
    private CertConfig cert = new CertConfig();
    private SslProfileConfig sslProfile = new SslProfileConfig();

    @Data
    public static class F5Config {
        private String host;
        private String username;
        private String password;
        private String partition = "Common";
        private boolean verifySsl = false;
        private int tokenTimeout = 1200;
    }

    @Data
    public static class CertConfig {
        private String name;
        private String crtFile;
        private String keyFile;
        private String chainFile; // 選填
    }

    @Data
    public static class SslProfileConfig {
        private String name;
    }
}
