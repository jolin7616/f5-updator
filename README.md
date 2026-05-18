# F5 BIG-IP TLS 憑證更新工具

Java Gradle 專案，透過 F5 iControl REST API 自動更新 TLS 憑證。

## 專案結構

```
f5-cert-updater/
├── build.gradle
├── settings.gradle
├── README.md
├── certs/                          ← 放你的憑證檔案（需自行建立）
│   ├── server.crt
│   └── server.key
└── src/
    └── main/
        ├── java/com/f5/certupdater/
        │   ├── F5CertUpdaterApp.java          # 主程式入口
        │   ├── config/
        │   │   ├── AppConfig.java             # 設定模型
        │   │   └── ConfigLoader.java          # 讀取 application.yml
        │   ├── model/
        │   │   ├── TokenResponse.java         # Token 回應模型
        │   │   ├── CertInfo.java              # 憑證資訊模型
        │   │   └── SslProfile.java            # SSL Profile 模型
        │   ├── service/
        │   │   ├── F5ApiClient.java           # F5 REST API 封裝
        │   │   └── CertUpdateService.java     # 流程編排
        │   └── util/
        │       ├── HttpClientFactory.java     # HTTP Client 工廠
        │       └── F5ApiException.java        # 自訂例外
        └── resources/
            ├── application.yml               # 設定檔
            └── logback.xml                   # Log 設定
```

## 快速開始

### 1. 前置需求

- Java 11+
- Gradle 7+（或使用 `./gradlew`）

### 2. 設定

編輯 `src/main/resources/application.yml`：

```yaml
f5:
  host: 192.168.15.123      # F5 管理 IP
  username: admin
  password: your_password
  partition: Common
  verify-ssl: false          # 自簽憑證環境設 false

cert:
  name: my_new_cert          # 憑證在 F5 的識別名稱
  crt-file: ./certs/server.crt
  key-file: ./certs/server.key
  chain-file:                # 中繼憑證（選填）

ssl-profile:
  name: clientssl            # 要更新的 Client SSL Profile 名稱
```

### 3. 準備憑證檔案

```
mkdir certs
# 將 server.crt 和 server.key 放到 certs/ 目錄
```

### 4. 編譯與執行

```bash
# 執行完整更新流程（Step 1 ~ 8）
./gradlew run

# 只查詢憑證到期日（不更新）
./gradlew run --args="--list"

# 打包成 fat jar
./gradlew jar

# 執行 jar
java -jar build/libs/f5-cert-updater-1.0.0.jar
java -jar build/libs/f5-cert-updater-1.0.0.jar --list
```

### 5. 執行測試

```bash
./gradlew test
```

## 執行流程說明

| Step | 說明 |
|------|------|
| Step 1 | 登入取得 Auth Token |
| Step 2 | 上傳 .crt 憑證到 F5 |
| Step 3 | 上傳 .key 私鑰到 F5 |
| Step 4 | 安裝憑證到 BIG-IP crypto 系統 |
| Step 5 | 安裝私鑰到 BIG-IP crypto 系統 |
| Step 6 | 查詢現有 SSL Profile 清單 |
| Step 7 | 更新 SSL Profile 指向新憑證 |
| Step 8 | 儲存 BIG-IP 設定 |

## Log 輸出範例

```
08:21:05 [INFO] F5CertUpdaterApp - ========================================
08:21:05 [INFO] F5CertUpdaterApp -   F5 BIG-IP TLS 憑證更新流程開始
08:21:05 [INFO] F5CertUpdaterApp -   目標主機: 192.168.15.123
08:21:05 [INFO] F5CertUpdaterApp -   憑證名稱: my_new_cert
08:21:05 [INFO] F5CertUpdaterApp -   SSL Profile: clientssl
08:21:05 [INFO] F5ApiClient - [Step 1] Token 取得成功
08:21:06 [INFO] F5ApiClient - [上傳] ✅ my_new_cert.crt 上傳完成
08:21:06 [INFO] F5ApiClient - [上傳] ✅ my_new_cert.key 上傳完成
08:21:07 [INFO] F5ApiClient - [Step 4] ✅ 憑證安裝成功
08:21:07 [INFO] F5ApiClient - [Step 5] ✅ 私鑰安裝成功
08:21:08 [INFO] F5ApiClient - [Step 7] ✅ SSL Profile 更新成功
08:21:08 [INFO] F5ApiClient - [Step 8] ✅ 設定已成功儲存
08:21:08 [INFO] CertUpdateService - ✅ 憑證更新流程全部完成！
```
