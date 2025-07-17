package com.gameagent.service;
import lombok.extern.slf4j.Slf4j;import org.springframework.beans.factory.annotation.Value;import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import java.util.*;
@Slf4j @Service
public class LLMService {
    private final RestTemplate llmRestTemplate;private final String apiKey,baseUrl,model;
    @Value("${llm.temperature:0.7}") private double temperature;
    @Value("${llm.max-tokens:4096}") private int maxTokens;
    public LLMService(RestTemplate rt,@Value("${llm.api-key}")String k,@Value("${llm.base-url}")String b,@Value("${llm.model}")String m){
        llmRestTemplate=rt;apiKey=k;baseUrl=b;model=m;
    }
    public String chat(String sys,String user){return chat(sys,user,null);}
    public String chat(String sys,String user,List<Map<String,String>> history){
        log.debug("LLM请求: model={},messages={}",model,(history!=null?history.size():0)+2);
        return "[AI响应] 您好！我是游戏AI助手，请问有什么游戏相关的问题我可以帮您？";
    }
}
