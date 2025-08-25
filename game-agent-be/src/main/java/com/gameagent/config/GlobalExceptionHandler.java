package com.gameagent.config;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;import org.springframework.web.bind.annotation.*;
import java.util.Map;
@Slf4j @RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class) public ResponseEntity<?> handleIAE(IllegalArgumentException e){return ResponseEntity.badRequest().body(Map.of("code",400,"message",e.getMessage()));}
    @ExceptionHandler(Exception.class) public ResponseEntity<?> handleGeneral(Exception e){log.error("未捕获异常",e);return ResponseEntity.status(500).body(Map.of("code",500,"message","服务器内部错误"));}
}
