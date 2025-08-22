package com.gameagent.service;
import com.gameagent.entity.MemoryRecord;import lombok.RequiredArgsConstructor;import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ScanOptions;import org.springframework.stereotype.Service;
import java.util.*;import java.util.concurrent.TimeUnit;
@Slf4j @Service @RequiredArgsConstructor
public class MemoryService {
    private final MongoTemplate mongo;private final RedisTemplate<String,Object> redis;
    private static final String SK="memory:short:";private static final String WK="memory:working:";
    private static final int MAX=10;private static final double IMP=0.6;private static final int COMP=15;
    public void saveShort(Long uid,Long cid,String content){
        String k=SK+uid+":"+cid+":"+System.currentTimeMillis();redis.opsForValue().set(k,content,1,TimeUnit.HOURS);
        limit(uid,cid);compress(uid,cid);
    }
    public List<String> getShort(Long uid,Long cid){Set<String> keys=scan(SK+uid+":"+cid+":*");if(keys==null||keys.isEmpty())return Collections.emptyList();List<String> r=new ArrayList<>();for(String k:keys){Object v=redis.opsForValue().get(k);if(v!=null)r.add(v.toString());}return r;}
    private void limit(Long uid,Long cid){Set<String> keys=scan(SK+uid+":"+cid+":*");if(keys!=null&&keys.size()>MAX)redis.delete(keys.stream().sorted().findFirst().orElse(null));}
    private void compress(Long uid,Long cid){List<String>mem=getShort(uid,cid);if(mem.size()>=COMP){String s=String.join(" | ",mem.subList(0,5));saveLong(uid,cid,"[压缩]"+s,0.7);clearShort(uid,cid);}}
    private void clearShort(Long uid,Long cid){Set<String> keys=scan(SK+uid+":"+cid+":*");if(keys!=null)redis.delete(keys);}
    public void saveLong(Long uid,Long cid,String content,double imp){if(imp<IMP)return;mongo.save(MemoryRecord.builder().userId(uid).conversationId(cid).type("LONG_TERM").content(content).importance(imp).build());}
    public void clear(Long uid,Long cid){
        try{scanAndDelete(SK+uid+":"+cid+":*");redis.delete(WK+uid+":"+cid);}catch(Exception e){log.error("清除失败",e);}
    }
    private void scanAndDelete(String pattern){
        try{Set<String> keys=scan(pattern);if(keys!=null&&!keys.isEmpty())redis.delete(keys);}
        catch(Exception e){log.warn("SCAN失败,降级KEYS");Set<String> keys=redis.keys(pattern);if(keys!=null)redis.delete(keys);}
    }
    private Set<String> scan(String pattern){
        try{return redis.execute(c->{var cur=c.scan(ScanOptions.scanOptions().match(pattern).count(100).build());Set<String> r=new HashSet<>();while(cur.hasNext())r.add(new String(cur.next()));return r;});}
        catch(Exception e){return redis.keys(pattern);}
    }
}
