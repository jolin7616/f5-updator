package com.york.certupdater.service;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.york.certupdater.config.AppConfig;
import com.york.certupdater.model.CertInfo;
import com.york.certupdater.model.SslProfile;
import com.york.certupdater.model.TokenResponse;
import com.york.certupdater.util.F5ApiException;
import com.york.certupdater.util.HttpClientFactory;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * F5 BIG-IP iControl REST API 客戶端
 * 封裝所有與 F5 溝通的 HTTP 呼叫
 */
public class F5ApiClient {

    private static final Logger log = LoggerFactory.getLogger(F5ApiClient.class);
    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final MediaType OCTET_STREAM = MediaType.get("application/octet-stream");

    private final AppConfig.F5Config config;
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;

    private String authToken;

    public F5ApiClient(AppConfig.F5Config config) {
        this.config = config;
        this.httpClient = HttpClientFactory.create(config.isVerifySsl());
        this.objectMapper = new ObjectMapper();
        this.baseUrl = "https://" + config.getHost();
    }

    // =========================================================
    // Step 1：取得 Auth Token
    // =========================================================

    /**
     * 登入並取得 Auth Token，Token 會快取在 authToken 欄位中
     */
    public String authenticate() throws IOException {
        log.info("[Step 1] 正在取得 Auth Token...");

        Map<String, String> body = new HashMap<>();
        body.put("username", config.getUsername());
        body.put("password", config.getPassword());
        body.put("loginProviderName", "tmos");

        String jsonBody = objectMapper.writeValueAsString(body);
        Request request = new Request.Builder()
                .url(baseUrl + "/mgmt/shared/authn/login")
                .post(RequestBody.create(jsonBody, JSON))
                .build();

        String responseBody = executeRequest(request, "取得 Auth Token");
        TokenResponse tokenResponse = objectMapper.readValue(responseBody, TokenResponse.class);

        this.authToken = tokenResponse.getTokenValue();
        if (this.authToken == null || this.authToken.isEmpty()) {
            throw new F5ApiException("Token 回應格式異常，請確認帳號密碼", 200, responseBody);
        }

        log.info("[Step 1] ✅ Token 取得成功（長度: {} 字元）", authToken.length());
        return authToken;
    }

    // =========================================================
    // Step 2 & 3：上傳檔案
    // =========================================================

    /**
     * 上傳本機檔案到 F5 的 /var/config/rest/downloads/
     *
     * @param file       要上傳的本機檔案
     * @param remoteName 上傳後的遠端檔名
     */
    public void uploadFile(File file, String remoteName) throws IOException {
        ensureAuthenticated();
        log.info("[上傳] 正在上傳 {} ({} bytes) → {}", file.getName(), file.length(), remoteName);

        long fileSize = file.length();
        String contentRange = String.format("0-%d/%d", fileSize - 1, fileSize);

        byte[] fileBytes = java.nio.file.Files.readAllBytes(file.toPath());

        Request request = new Request.Builder()
                .url(baseUrl + "/mgmt/shared/file-transfer/uploads/" + remoteName)
                .addHeader("X-F5-Auth-Token", authToken)
                .addHeader("Content-Range", contentRange)
                .post(RequestBody.create(fileBytes, OCTET_STREAM))
                .build();

        executeRequest(request, "上傳檔案 " + remoteName);
        log.info("[上傳] ✅ {} 上傳完成", remoteName);
    }

    // =========================================================
    // Step 4 & 5：安裝憑證/私鑰
    // =========================================================

    /**
     * 將已上傳的憑證安裝到 BIG-IP crypto 系統
     *
     * @param certName 憑證名稱（在 F5 中的識別名稱）
     * @param fileName 上傳時使用的遠端檔名（含副檔名）
     * @param type     "cert" 或 "key"
     */
    public void installCryptoObject(String certName, String fileName, String type) throws IOException {
        ensureAuthenticated();
        String stepLabel = "cert".equals(type) ? "憑證" : "私鑰";
        log.info("[Step {}] 正在安裝{}到 BIG-IP...", "cert".equals(type) ? "4" : "5", stepLabel);

        Map<String, String> body = new HashMap<>();
        body.put("command", "install");
        body.put("name", certName);
        body.put("partition", config.getPartition());
        body.put("from-local-file", "/var/config/rest/downloads/" + fileName);

        String jsonBody = objectMapper.writeValueAsString(body);
        Request request = new Request.Builder()
                .url(baseUrl + "/mgmt/tm/sys/crypto/" + type)
                .addHeader("X-F5-Auth-Token", authToken)
                .post(RequestBody.create(jsonBody, JSON))
                .build();

        executeRequest(request, "安裝" + stepLabel);
        log.info("[Step {}] ✅ {}安裝成功：/{}/ {}", "cert".equals(type) ? "4" : "5",
                stepLabel, config.getPartition(), certName);
    }

    // =========================================================
    // Step 6：查詢 SSL Profile 清單
    // =========================================================

    /**
     * 查詢所有 Client SSL Profile
     */
    public List<SslProfile> listSslProfiles() throws IOException {
        ensureAuthenticated();
        log.info("[Step 6] 查詢所有 Client SSL Profile...");

        Request request = new Request.Builder()
                .url(baseUrl + "/mgmt/tm/ltm/profile/client-ssl?$select=name,cert,key,chain")
                .addHeader("X-F5-Auth-Token", authToken)
                .get()
                .build();

        String responseBody = executeRequest(request, "查詢 SSL Profile 清單");
        SslProfile.SslProfileList list = objectMapper.readValue(responseBody, SslProfile.SslProfileList.class);
        log.info("[Step 6] ✅ 找到 {} 個 SSL Profile", list.getItems() != null ? list.getItems().size() : 0);
        return list.getItems();
    }

    // =========================================================
    // Step 7：更新 SSL Profile
    // =========================================================

    /**
     * 更新指定 SSL Profile 的憑證與私鑰
     *
     * @param profileName SSL Profile 名稱
     * @param certName    憑證名稱（不含 partition 前綴，程式會自動加）
     * @param chainName   中繼憑證名稱（可為 null）
     */
    public void updateSslProfile(String profileName, String certName, String chainName) throws IOException {
        ensureAuthenticated();
        log.info("[Step 7] 正在更新 SSL Profile: {} → 憑證: {}", profileName, certName);

        String partition = config.getPartition();
        Map<String, String> body = new HashMap<>();
        body.put("cert", "/" + partition + "/" + certName + ".crt");
        body.put("key", "/" + partition + "/" + certName + ".key");
        if (chainName != null && !chainName.isEmpty()) {
            body.put("chain", "/" + partition + "/" + chainName + ".crt");
        }

        String jsonBody = objectMapper.writeValueAsString(body);
        Request request = new Request.Builder()
                .url(baseUrl + "/mgmt/tm/ltm/profile/client-ssl/" + profileName)
                .addHeader("X-F5-Auth-Token", authToken)
                .patch(RequestBody.create(jsonBody, JSON))
                .build();

        String responseBody = executeRequest(request, "更新 SSL Profile");
        SslProfile updated = objectMapper.readValue(responseBody, SslProfile.class);
        log.info("[Step 7] ✅ SSL Profile 更新成功，目前憑證: {}", updated.getCert());
    }

    // =========================================================
    // Step 8：儲存設定
    // =========================================================

    /**
     * 儲存 BIG-IP 設定（相當於 tmsh save sys config）
     */
    public void saveConfig() throws IOException {
        ensureAuthenticated();
        log.info("[Step 8] 正在儲存 BIG-IP 設定...");

        Map<String, String> body = new HashMap<>();
        body.put("command", "save");

        String jsonBody = objectMapper.writeValueAsString(body);
        Request request = new Request.Builder()
                .url(baseUrl + "/mgmt/tm/sys/config")
                .addHeader("X-F5-Auth-Token", authToken)
                .post(RequestBody.create(jsonBody, JSON))
                .build();

        executeRequest(request, "儲存設定");
        log.info("[Step 8] ✅ 設定已成功儲存");
    }

    // =========================================================
    // 輔助：查詢憑證清單與到期日
    // =========================================================

    /**
     * 查詢 F5 上所有憑證及到期日
     */
    public List<CertInfo> listCertificates() throws IOException {
        ensureAuthenticated();
        log.info("[輔助] 查詢憑證清單...");

        Request request = new Request.Builder()
                .url(baseUrl + "/mgmt/tm/sys/file/ssl-cert?$select=name,expirationDate,subject,issuer")
                .addHeader("X-F5-Auth-Token", authToken)
                .get()
                .build();

        String responseBody = executeRequest(request, "查詢憑證清單");
        CertInfo.CertList certList = objectMapper.readValue(responseBody, CertInfo.CertList.class);
        return certList.getItems();
    }

    // =========================================================
    // 內部工具方法
    // =========================================================

    private void ensureAuthenticated() throws IOException {
        if (authToken == null || authToken.isEmpty()) {
            authenticate();
        }
    }

    private String executeRequest(Request request, String operationName) throws IOException {
        try (Response response = httpClient.newCall(request).execute()) {
            String body = response.body() != null ? response.body().string() : "";

            if (!response.isSuccessful()) {
                log.error("[錯誤] {} 失敗 - HTTP {}: {}", operationName, response.code(), body);
                throw new F5ApiException(operationName + " 失敗", response.code(), body);
            }

            log.debug("[HTTP] {} - {} {}", operationName, response.code(), request.url());
            return body;
        } catch (IOException e) {
            log.error("[錯誤] {} 網路連線失敗: {}", operationName, e.getMessage());
            throw new F5ApiException("網路連線失敗: " + operationName, e);
        }
    }
}
