package com.gameagent.service;
import lombok.RequiredArgsConstructor;import lombok.extern.slf4j.Slf4j;import org.springframework.stereotype.Service;
import java.util.*;
@Slf4j @Service @RequiredArgsConstructor
public class AgentService {
    private final LLMService llmService;private final LLMStreamService llmStreamService;private final ToolService toolService;
    private static final int MAX_ITER=5;
    public String executeReAct(String input,Map<String,Object> ctx){
        log.info("Agent执行:{}",input.substring(0,Math.min(50,input.length())));
        String toolDesc=toolService.getAvailableTools().stream().map(t->String.format("- %s: %s",t.getName(),t.getDescription())).reduce("",(a,b)->a+b+"\n");
        String sys="你是游戏AI助手。可用工具:\n"+toolDesc;
        List<Map<String,String>> hist=new ArrayList<>();
        for(int i=1;i<=MAX_ITER;i++){
            String resp=llmService.chat(sys,input,hist);
            if(!resp.contains("[TOOL:")) return resp;
            hist.add(Map.of("role","assistant","content",resp));
            hist.add(Map.of("role","user","content","继续分析"));
            input="继续";
        }
        return "已达最大思考步骤，请提出更明确的问题。";
    }
    public String formatResponse(String r){return r!=null?r.trim():"暂无响应";}
    public String handleError(Exception e){log.error("Agent异常",e);return "处理异常:"+e.getMessage();}
}
