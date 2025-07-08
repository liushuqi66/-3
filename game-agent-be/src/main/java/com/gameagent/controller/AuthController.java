package com.gameagent.controller;
import com.gameagent.dto.RegisterRequest; import com.gameagent.service.AuthService;
import jakarta.validation.Valid; import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity; import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/auth") @RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest r){
        return ResponseEntity.ok(Map.of("code",200,"message","注册成功","data",authService.register(r)));
    }
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody Map<String,String> r){
        String u=r.get("username"),p=r.get("password");
        if(u==null||p==null) return ResponseEntity.badRequest().body(Map.of("code",400,"message","用户名和密码不能为空"));
        return ResponseEntity.ok(Map.of("code",200,"message","登录成功","data",authService.login(u,p)));
    }
    @PostMapping("/refresh")
    public ResponseEntity<?> refresh(@RequestBody Map<String,String> r){
        String rt=r.get("refreshToken");
        if(rt==null) return ResponseEntity.badRequest().body(Map.of("code",400,"message","refreshToken不能为空"));
        return ResponseEntity.ok(Map.of("code",200,"message","Token刷新成功","data",authService.refreshToken(rt)));
    }
}
