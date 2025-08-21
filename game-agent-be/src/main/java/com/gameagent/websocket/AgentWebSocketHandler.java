package com.gameagent.websocket;
import com.gameagent.service.*;import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;import org.springframework.stereotype.Component;
import org.springframework.web.socket.*;import java.io.IOException;import java.util.*;import java.util.concurrent.ConcurrentHashMap;
@Slf4j @Component
public class AgentWebSocketHandler implements WebSocketHandler {
    private final ConcurrentHashMap<String,WebSocketSession> sessions=new ConcurrentHashMap<>();
    private final AgentService agentService;private final LLMStreamService ls;private final ObjectMapper om=new ObjectMapper();
    public AgentWebSocketHandler(AgentService as,LLMStreamService l){agentService=as;ls=l;}
    @Override public void afterConnectionEstablished(WebSocketSession s){sessions.put(s.getId(),s);log.info("WS连接:{}",s.getId());sendHeartbeat(s);}
    private void sendHeartbeat(WebSocketSession s){new Thread(()->{try{while(s.isOpen()){Thread.sleep(30000);s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","pong"))));}}catch(Exception e){}}).start();}
    @Override public void handleMessage(WebSocketSession s,WebSocketMessage<?> msg) throws IOException {
        Map<String,Object> req;try{req=om.readValue(msg.getPayload().toString(),Map.class);}catch(Exception e){sendError(s,"消息格式错误");return;}
        String action=(String)req.get("action");
        if("stream".equals(action)) handleStream(s,req);
    }
    private void handleStream(WebSocketSession s,Map<String,Object> r) throws IOException {
        // 新增参数校验，防止NPE
        Object cid=r.get("conversationId");Object msg=r.get("message");
        if(cid==null||msg==null||msg.toString().trim().isEmpty()){sendError(s,"参数不完整");return;}
        Long convId=Long.parseLong(cid.toString());String input=msg.toString().trim();
        s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","start"))));
        ls.streamChat("你是游戏助手",input,null,
            c->{try{s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","chunk","content",c))));}catch(Exception e){}},
            f->{try{s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","complete","content",f))));}catch(Exception e){}},
            e->{try{sendError(s,e);}catch(Exception ex){}});
    }
    private void sendError(WebSocketSession s,String msg) throws IOException {s.sendMessage(new TextMessage(om.writeValueAsString(Map.of("type","error","message",msg))));}
    @Override public void handleTransportError(WebSocketSession s,Throwable e){log.error("WS错误");try{sendError(s,e.getMessage());}catch(Exception ex){}}
    @Override public void afterConnectionClosed(WebSocketSession s,CloseStatus cs){sessions.remove(s.getId());}
    @Override public boolean supportsPartialMessages(){return false;}
}
