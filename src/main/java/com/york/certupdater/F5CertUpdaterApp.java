package com.york.certupdater;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.york.certupdater.config.AppConfig;
import com.york.certupdater.config.ConfigLoader;
import com.york.certupdater.service.CertUpdateService;

/**
 * F5 BIG-IP TLS 憑證更新工具 - 主程式
 *
 * 使用方式：
 *   java -jar f5-cert-updater.jar           → 執行完整更新流程
 *   java -jar f5-cert-updater.jar --list    → 只查詢憑證到期日
 *
 * 設定方式：編輯 src/main/resources/application.yml
 */
public class F5CertUpdaterApp {

    private static final Logger log = LoggerFactory.getLogger(F5CertUpdaterApp.class);

    public static void main(String[] args) {
        try {
            // 讀取設定
            AppConfig config = ConfigLoader.load();

            // 建立服務
            CertUpdateService service = new CertUpdateService(config);

            // 判斷執行模式
            boolean listOnly = args.length > 0 && "--list".equalsIgnoreCase(args[0]);

            if (listOnly) {
                // 只查詢憑證到期日
                service.listCert();
            } else {
                // 執行完整更新流程
                service.runFullUpdate();
            }

            System.exit(0);

        } catch (IllegalArgumentException e) {
            log.error("設定錯誤: {}", e.getMessage());
            System.exit(1);
        } catch (Exception e) {
            log.error("執行失敗: {}", e.getMessage(), e);
            System.exit(2);
        }
    }
}
