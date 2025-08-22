package com.gameagent.service;
import com.gameagent.entity.AgentTool;import com.gameagent.repository.ToolRepository;
import lombok.RequiredArgsConstructor;import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;import org.springframework.data.redis.core.ScanOptions;import org.springframework.stereotype.Service;
import java.util.*;import java.util.concurrent.TimeUnit;
@Slf4j @Service @RequiredArgsConstructor
public class ToolService {
    private final ToolRepository tr;private final RedisTemplate<String,Object> redis;
    private static final String P="tool:result:";private static final long TTL=30;
    public List<AgentTool> getAvailableTools(){Object c=redis.opsForValue().get("available_tools");if(c!=null)return(List<AgentTool>)c;List<AgentTool> tools=tr.findAll();redis.opsForValue().set("available_tools",tools,TTL,TimeUnit.MINUTES);return tools;}
    public void clearToolCache(String toolName){
        String p=toolName!=null&&!toolName.isEmpty()?P+toolName+":*":P+"*";
        Set<String> keys=scanKeys(p);if(keys!=null&&!keys.isEmpty())redis.delete(keys);
    }
    private Set<String> scanKeys(String pattern){return redis.execute(c->{var cur=c.scan(ScanOptions.scanOptions().match(pattern).count(100).build());Set<String> r=new HashSet<>();while(cur.hasNext())r.add(new String(cur.next()));return r;});}
}
