package com.york.certupdater.util;

/**
 * F5 API 呼叫失敗時拋出的例外
 */
public class F5ApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    
	private final int httpStatus;
    private final String responseBody;

    public F5ApiException(String message, int httpStatus, String responseBody) {
        super(String.format("%s (HTTP %d): %s", message, httpStatus, responseBody));
        this.httpStatus = httpStatus;
        this.responseBody = responseBody;
    }

    public F5ApiException(String message, Throwable cause) {
        super(message, cause);
        this.httpStatus = -1;
        this.responseBody = null;
    }

    public int getHttpStatus() { return httpStatus; }
    public String getResponseBody() { return responseBody; }
}
