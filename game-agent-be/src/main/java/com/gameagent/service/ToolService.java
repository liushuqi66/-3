package com.gameagent.service;
import com.gameagent.entity.AgentTool;import com.gameagent.repository.ToolRepository;
import lombok.RequiredArgsConstructor;import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;import org.springframework.stereotype.Service;
import java.util.*;import java.util.concurrent.TimeUnit;
@Slf4j @Service @RequiredArgsConstructor
public class ToolService {
    private final ToolRepository toolRepository;private final RedisTemplate<String,Object> redisTemplate;
    private static final String TOOL_PREFIX="tool:result:";
    public List<AgentTool> getAvailableTools(){
        Object c=redisTemplate.opsForValue().get("available_tools");
        if(c!=null) return (List<AgentTool>)c;
        List<AgentTool> tools=toolRepository.findAll();
        redisTemplate.opsForValue().set("available_tools",tools,30,TimeUnit.MINUTES);
        return tools;
    }
    public void clearToolCache(String toolName){
        String p=toolName!=null&&!toolName.isEmpty()?TOOL_PREFIX+toolName+":*":TOOL_PREFIX+"*";
        Set<String> keys=redisTemplate.keys(p);
        if(keys!=null&&!keys.isEmpty()) redisTemplate.delete(keys);
    }
}
