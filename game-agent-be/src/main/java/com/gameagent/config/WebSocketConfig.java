package com.gameagent.config;
import com.gameagent.websocket.AgentWebSocketHandler;
import org.springframework.context.annotation.Configuration;import org.springframework.web.socket.config.annotation.*;
@Configuration @EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final AgentWebSocketHandler h;
    public WebSocketConfig(AgentWebSocketHandler h){this.h=h;}
    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry r){r.addHandler(h,"/ws/agent").setAllowedOrigins("*");}
}
