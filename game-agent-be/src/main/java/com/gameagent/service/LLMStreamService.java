package com.gameagent.service;
import lombok.extern.slf4j.Slf4j;import org.springframework.stereotype.Service;
import java.util.List;import java.util.Map;import java.util.function.Consumer;
@Slf4j @Service
public class LLMStreamService {
    public void streamChat(String sys,String user,List<Map<String,String>> history,Consumer<String> onC,Consumer<String> onDone,Consumer<String> onErr){
        try{String r="这是流式AI响应示例文本，在实际部署中会连接LLM API获取实时流式内容。";Thread.sleep(200);onC.accept(r);onDone.accept(r);}
        catch(Exception e){onErr.accept("流式调用异常:"+e.getMessage());}
    }
}
