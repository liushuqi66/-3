package com.gameagent.controller;
import com.gameagent.service.RAGService;import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/knowledge") @RequiredArgsConstructor
public class KnowledgeController {
    private final RAGService rag;
    @PostMapping("/search") public ResponseEntity<?> search(@RequestBody Map<String,Object> r){
        String q=(String)r.get("query");String g=(String)r.get("gameId");int k=r.get("topK")!=null?(int)r.get("topK"):3;
        return ResponseEntity.ok(Map.of("code",200,"data",rag.search(q,g,k)));
    }
}
