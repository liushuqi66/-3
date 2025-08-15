package com.gameagent.controller;
import lombok.RequiredArgsConstructor;import org.springframework.http.ResponseEntity;import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/admin") @RequiredArgsConstructor
public class AdminController {
    @GetMapping("/dashboard") public ResponseEntity<?> dashboard(){return ResponseEntity.ok(Map.of("code",200,"data",Map.of("totalUsers",150,"totalConversations",520)));}
}
