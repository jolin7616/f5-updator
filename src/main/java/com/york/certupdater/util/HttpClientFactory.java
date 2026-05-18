package com.york.certupdater.util;

import okhttp3.OkHttpClient;

import javax.net.ssl.*;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.concurrent.TimeUnit;

/**
 * 建立 OkHttpClient，支援關閉 SSL 驗證（F5 管理介面為自簽憑證）
 */
public class HttpClientFactory {

    private HttpClientFactory() {}

    /**
     * @param verifySsl true = 正常 SSL 驗證；false = 跳過驗證（自簽憑證環境）
     */
    public static OkHttpClient create(boolean verifySsl) {
        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS);

        if (!verifySsl) {
            try {
                TrustManager[] trustAll = new TrustManager[]{
                        new X509TrustManager() {
                            @Override
                            public void checkClientTrusted(X509Certificate[] chain, String authType)
                                    throws CertificateException {}
                            @Override
                            public void checkServerTrusted(X509Certificate[] chain, String authType)
                                    throws CertificateException {}
                            @Override
                            public X509Certificate[] getAcceptedIssuers() {
                                return new X509Certificate[0];
                            }
                        }
                };
                SSLContext sslContext = SSLContext.getInstance("TLS");
                sslContext.init(null, trustAll, new java.security.SecureRandom());

                builder.sslSocketFactory(sslContext.getSocketFactory(), (X509TrustManager) trustAll[0]);
                builder.hostnameVerifier((hostname, session) -> true);
            } catch (Exception e) {
                throw new RuntimeException("無法初始化 SSL 設定: " + e.getMessage(), e);
            }
        }

        return builder.build();
    }
}
