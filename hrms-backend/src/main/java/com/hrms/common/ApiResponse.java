package com.hrms.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.slf4j.MDC;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    private boolean success;
    private String message;
    private T data;
    private String requestId;
    private LocalDateTime timestamp = LocalDateTime.now();

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(true, null, data, MDC.get("requestId"), LocalDateTime.now());
    }

    public static <T> ApiResponse<T> ok(String message, T data) {
        return new ApiResponse<>(true, message, data, MDC.get("requestId"), LocalDateTime.now());
    }

    public static <T> ApiResponse<T> error(String message) {
        return new ApiResponse<>(false, message, null, MDC.get("requestId"), LocalDateTime.now());
    }

    @SuppressWarnings("unchecked")
    public static <T> ApiResponse<T> error(String message, Map<String, String> fieldErrors) {
        ApiResponse<T> response = error(message);
        response.setData((T) fieldErrors);
        return response;
    }
}
