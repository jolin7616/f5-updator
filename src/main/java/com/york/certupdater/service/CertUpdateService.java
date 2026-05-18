package com.york.certupdater.service;

import java.io.File;
import java.io.IOException;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.york.certupdater.config.AppConfig;
import com.york.certupdater.model.CertInfo;
import com.york.certupdater.model.SslProfile;

/**
 * 憑證更新流程編排器
 * 依照 Step 1 ~ Step 8 的順序執行完整的憑證更新流程
 */
public class CertUpdateService {

    private static final Logger log = LoggerFactory.getLogger(CertUpdateService.class);

    private final AppConfig config;
    private final F5ApiClient apiClient;

    public CertUpdateService(AppConfig config) {
        this.config = config;
        this.apiClient = new F5ApiClient(config.getF5());
    }

    /**
     * 執行完整憑證更新流程（Step 1 ~ 8）
     */
    public void runFullUpdate() throws IOException {
        log.info("========================================");
        log.info("  F5 BIG-IP TLS 憑證更新流程開始");
        log.info("  目標主機: {}", config.getF5().getHost());
        log.info("  憑證名稱: {}", config.getCert().getName());
        log.info("  SSL Profile: {}", config.getSslProfile().getName());
        log.info("========================================");

        AppConfig.CertConfig certConfig = config.getCert();
        String certName = certConfig.getName();

        // 驗證本機憑證檔案存在
        File crtFile = validateFile(certConfig.getCrtFile(), "憑證 (.crt)");
        File keyFile = validateFile(certConfig.getKeyFile(), "私鑰 (.key)");
        File chainFile = null;
        if (certConfig.getChainFile() != null && !certConfig.getChainFile().isEmpty()) {
            chainFile = validateFile(certConfig.getChainFile(), "中繼憑證 (chain)");
        }

        // Step 1：取得 Token
        apiClient.authenticate();

        // Step 2：上傳憑證
        log.info("[Step 2] 上傳憑證檔案...");
        apiClient.uploadFile(crtFile, certName + ".crt");

        // Step 3：上傳私鑰
        log.info("[Step 3] 上傳私鑰檔案...");
        apiClient.uploadFile(keyFile, certName + ".key");

        // 若有中繼憑證也一起上傳
        if (chainFile != null) {
            log.info("[Step 3+] 上傳中繼憑證...");
            apiClient.uploadFile(chainFile, certName + "_chain.crt");
        }

        // Step 4：安裝憑證
        apiClient.installCryptoObject(certName + ".crt", certName + ".crt", "cert");

        // Step 5：安裝私鑰
        apiClient.installCryptoObject(certName + ".key", certName + ".key", "key");

        // Step 6：查詢並列出現有 SSL Profile（供確認用）
        List<SslProfile> profiles = apiClient.listSslProfiles();
        printSslProfileList(profiles);

        // Step 7：更新 SSL Profile
        String chainName = (chainFile != null) ? certName + "_chain" : null;
        apiClient.updateSslProfile(config.getSslProfile().getName(), certName, chainName);

        // Step 8：儲存設定
        apiClient.saveConfig();

        log.info("========================================");
        log.info("  ✅ 憑證更新流程全部完成！");
        log.info("========================================");
    }

    /**
     * 只查詢憑證（不更新）
     */
    public void listCert() throws IOException {
        log.info("========================================");
        log.info("  F5 BIG-IP 憑證到期日查詢");
        log.info("  目標主機: {}", config.getF5().getHost());
        log.info("========================================");

        apiClient.authenticate();
        List<CertInfo> certs = apiClient.listCertificates();

        if (certs == null || certs.isEmpty()) {
            log.info("查無憑證資料");
            return;
        }

        for (CertInfo cert : certs) {
            log.info("name[{}], subject[{}], ExpirationDate[{}]", cert.getName(),cert.getSubject(), cert.getExpirationDate());
        }
    }

    // =========================================================
    // 內部工具
    // =========================================================

    private File validateFile(String path, String description) {
        if (path == null || path.isEmpty()) {
            throw new IllegalArgumentException(description + " 路徑未設定，請確認 application.yml");
        }
        File file = new File(path);
        if (!file.exists()) {
            throw new IllegalArgumentException(
                    description + " 檔案不存在: " + file.getAbsolutePath());
        }
        if (!file.isFile()) {
            throw new IllegalArgumentException(description + " 路徑不是檔案: " + file.getAbsolutePath());
        }
        return file;
    }

    private void printSslProfileList(List<SslProfile> profiles) {
        if (profiles == null || profiles.isEmpty()) {
            log.warn("[Step 6] 查無 SSL Profile，請確認 F5 設定");
            return;
        }
        log.info("[Step 6] 目前 SSL Profile 清單：");
        for (SslProfile p : profiles) {
            log.info("  - {} | cert: {} | key: {}", p.getName(), p.getCert(), p.getKey());
        }
    }
}
