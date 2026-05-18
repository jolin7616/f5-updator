package com.york.certupdater.config;

import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.Map;

/**
 * 讀取 application.yml 並轉為 AppConfig 物件
 */
public class ConfigLoader {

    public static AppConfig load() {
        Yaml yaml = new Yaml();
        try (InputStream in = ConfigLoader.class
                .getClassLoader()
                .getResourceAsStream("application.yml")) {

            if (in == null) {
                throw new RuntimeException("找不到 application.yml，請確認檔案在 src/main/resources/ 下");
            }

            Map<String, Object> raw = yaml.load(in);
            AppConfig config = new AppConfig();

            // F5 設定
            if (raw.containsKey("f5")) {
                Map<String, Object> f5Map = (Map<String, Object>) raw.get("f5");
                AppConfig.F5Config f5 = new AppConfig.F5Config();
                f5.setHost(getString(f5Map, "host"));
                f5.setUsername(getString(f5Map, "username"));
                f5.setPassword(getString(f5Map, "password"));
                if (f5Map.containsKey("partition")) f5.setPartition(getString(f5Map, "partition"));
                if (f5Map.containsKey("verify-ssl")) f5.setVerifySsl((Boolean) f5Map.get("verify-ssl"));
                if (f5Map.containsKey("token-timeout")) f5.setTokenTimeout((Integer) f5Map.get("token-timeout"));
                config.setF5(f5);
            }

            // 憑證設定
            if (raw.containsKey("cert")) {
                Map<String, Object> certMap = (Map<String, Object>) raw.get("cert");
                AppConfig.CertConfig cert = new AppConfig.CertConfig();
                cert.setName(getString(certMap, "name"));
                cert.setCrtFile(getString(certMap, "crt-file"));
                cert.setKeyFile(getString(certMap, "key-file"));
                if (certMap.containsKey("chain-file") && certMap.get("chain-file") != null) {
                    cert.setChainFile(getString(certMap, "chain-file"));
                }
                config.setCert(cert);
            }

            // SSL Profile 設定
            if (raw.containsKey("ssl-profile")) {
                Map<String, Object> profileMap = (Map<String, Object>) raw.get("ssl-profile");
                AppConfig.SslProfileConfig profile = new AppConfig.SslProfileConfig();
                profile.setName(getString(profileMap, "name"));
                config.setSslProfile(profile);
            }

            return config;

        } catch (Exception e) {
            throw new RuntimeException("讀取設定檔失敗: " + e.getMessage(), e);
        }
    }

    private static String getString(Map<String, Object> map, String key) {
        Object val = map.get(key);
        return val != null ? val.toString() : null;
    }
}
