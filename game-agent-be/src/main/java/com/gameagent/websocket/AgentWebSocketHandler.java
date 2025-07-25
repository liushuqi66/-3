package com.gameagent.websocket;
import com.gameagent.service.*;import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;import java.io.IOException;import java.util.*;import java.util.concurrent.ConcurrentHashMap;
@Slf4j @Component
public class AgentWebSocketHandler implements WebSocketHandler {
    private final ConcurrentHashMap<String,WebSocketSession> sessions=new ConcurrentHashMap<>();
    private final AgentService agentService;private final LLMStreamService llmStreamService;
    private final ObjectMapper om=new ObjectMapper();
    public AgentWebSocketHandler(AgentService as,LLMStreamService ls){agentService=as;llmStreamService=ls;}
    @Override public void afterConnectionEstablished(WebSocketSession s){sessions.put(s.getId(),s);log.info("WS连接:{}",s.getId());}
    @Override public void handleMessage(WebSocketSession s,WebSocketMessage<?> msg) throws IOException {
        Map<String,Object> req=om.readValue(msg.getPayload().toString(),Map.class);
        String action=(String)req.get("action");
        if("chat".equals(action)) handleChat(s,req);
        else if("stream".equals(action)) handleStream(s,req);
    }
    private void handleChat(WebSocketSession s,Map<String,Object> r) throws IOException {
        Long cid=Long.parseLong(r.get("conversationId").toString());
        String input=(String)r.get("message");
        String resp=agentService.executeReAct(input,Map.of("conversationId",cid));
        s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","complete","content",resp))));
    }
    private void handleStream(WebSocketSession s,Map<String,Object> r) throws IOException {
        Long cid=Long.parseLong(r.get("conversationId").toString());
        String input=(String)r.get("message");
        s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","start","message","开始处理"))));
        llmStreamService.streamChat("你是一个游戏助手",input,null,chunk->{
            try{s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","chunk","content",chunk))));}catch(Exception e){}
        },full->{
            try{s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","complete","content",full))));}catch(Exception e){}
        },err->{
            try{s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","error","message",err))));}catch(Exception e){}
        });
    }
    @Override public void handleTransportError(WebSocketSession s,Throwable e){log.error("WS错误",e);}
    @Override public void afterConnectionClosed(WebSocketSession s,CloseStatus cs){sessions.remove(s.getId());log.info("WS断开:{} code={}",s.getId(),cs.getCode());}
    @Override public boolean supportsPartialMessages(){return false;}
}
