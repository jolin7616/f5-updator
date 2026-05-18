package com.changingtec.certupdater.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.changingtec.certupdater.config.AppConfig;
import com.changingtec.certupdater.model.CertInfo;
import com.changingtec.certupdater.service.CertUpdateService;

class CertUpdateServiceTest {

    private AppConfig config;

    @BeforeEach
    void setUp() {
        config = new AppConfig();

        AppConfig.F5Config f5 = new AppConfig.F5Config();
        f5.setHost("192.168.15.123");
        f5.setUsername("admin");
        f5.setPassword("testpass");
        f5.setPartition("Common");
        f5.setVerifySsl(false);
        config.setF5(f5);

        AppConfig.CertConfig cert = new AppConfig.CertConfig();
        cert.setName("test_cert");
        cert.setCrtFile("./certs/test.crt");
        cert.setKeyFile("./certs/test.key");
        config.setCert(cert);

        AppConfig.SslProfileConfig profile = new AppConfig.SslProfileConfig();
        profile.setName("clientssl");
        config.setSslProfile(profile);
    }

    @Test
    void testCertInfoDaysUntilExpiry_Future() {
        CertInfo cert = new CertInfo();
        // 設定為 30 天後到期
        long thirtyDaysLater = Instant.now().getEpochSecond() + (30L * 86400);
        cert.setExpirationDate(thirtyDaysLater);

        long days = cert.getDaysUntilExpiry();
        assertTrue(days >= 29 && days <= 30, "應該剩餘約 30 天，實際: " + days);
    }

    @Test
    void testCertInfoDaysUntilExpiry_Expired() {
        CertInfo cert = new CertInfo();
        // 設定為昨天到期
        long yesterday = Instant.now().getEpochSecond() - 86400;
        cert.setExpirationDate(yesterday);

        long days = cert.getDaysUntilExpiry();
        assertTrue(days < 0, "已過期的憑證應該回傳負數，實際: " + days);
    }

    @Test
    void testCertInfoExpirationDateFormatted_NullSafe() {
        CertInfo cert = new CertInfo();
        cert.setExpirationDate(null);

        String result = cert.getExpirationDateFormatted();
        assertEquals("未知", result, "null 到期日應顯示「未知」");
    }

    @Test
    void testConfigValidation_MissingCrtFile() {
        config.getCert().setCrtFile(null);

        CertUpdateService service = new CertUpdateService(config);
        assertThrows(IllegalArgumentException.class, service::runFullUpdate,
                "未設定 crt-file 應拋出 IllegalArgumentException");
    }

    @Test
    void testConfigValidation_FileNotFound() {
        config.getCert().setCrtFile("./nonexistent/file.crt");

        CertUpdateService service = new CertUpdateService(config);
        assertThrows(IllegalArgumentException.class, service::runFullUpdate,
                "找不到檔案應拋出 IllegalArgumentException");
    }
}
