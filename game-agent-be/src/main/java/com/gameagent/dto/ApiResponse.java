package com.gameagent.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * 统一API响应包装
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiResponse<T> {
    
    private Integer code;
    private String message;
    private T data;
    private Long timestamp;
    
    public static <T> ResponseEntity<ApiResponse<T>> success(T data, String message) {
        return ResponseEntity.ok(ApiResponse.<T>builder()
                .code(200)
                .message(message)
                .data(data)
                .timestamp(System.currentTimeMillis())
                .build());
    }
    
    public static <T> ResponseEntity<ApiResponse<T>> error(String message) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.<T>builder()
                        .code(500)
                        .message(message)
                        .data(null)
                        .timestamp(System.currentTimeMillis())
                        .build());
    }
    
    public static <T> ResponseEntity<ApiResponse<T>> error(int code, String message) {
        return ResponseEntity.status(code)
                .body(ApiResponse.<T>builder()
                        .code(code)
                        .message(message)
                        .data(null)
                        .timestamp(System.currentTimeMillis())
                        .build());
    }
}
