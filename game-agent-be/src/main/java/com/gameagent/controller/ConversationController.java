package com.gameagent.controller;
import com.gameagent.dto.ConversationDTO; import com.gameagent.service.ConversationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity; import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/conversations") @RequiredArgsConstructor
public class ConversationController {
    private final ConversationService conversationService;
    @PostMapping public ResponseEntity<?> create(@RequestBody ConversationDTO d){return ResponseEntity.ok(Map.of("code",200,"data",conversationService.create(1L,d)));}
    @GetMapping public ResponseEntity<?> list(){return ResponseEntity.ok(Map.of("code",200,"data",conversationService.listByUser(1L)));}
    @GetMapping("/{id}") public ResponseEntity<?> get(@PathVariable Long id){return ResponseEntity.ok(Map.of("code",200,"data",conversationService.get(id)));}
}
