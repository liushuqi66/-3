package com.gameagent.service;
import com.gameagent.entity.KnowledgeDoc;import lombok.RequiredArgsConstructor;import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;import org.springframework.data.redis.core.RedisTemplate;import org.springframework.stereotype.Service;
import java.util.*;import java.util.concurrent.TimeUnit;import java.util.stream.Collectors;
@Slf4j @Service @RequiredArgsConstructor
public class RAGService {
    private final MongoTemplate mongo;private final EmbeddingService emb;private final RedisTemplate<String,Object> redis;
    private static final String CACHE_P="rag:search:";private static final long CACHE_TTL=30;private static final double THRESHOLD=0.5;
    public List<KnowledgeDoc> search(String q,String gid,int topK){
        String ck=CACHE_P+Objects.hash(q,gid);Object c=redis.opsForValue().get(ck);if(c!=null) return (List<KnowledgeDoc>)c;
        List<Double> qEmb=emb.generateEmbedding(q);
        List<KnowledgeDoc> docs=mongo.findAll(KnowledgeDoc.class);
        List<KnowledgeDoc> r=docs.stream().filter(d->d.getEmbedding()!=null)
            .filter(d->emb.cosineSimilarity(d.getEmbedding(),qEmb)>=THRESHOLD)
            .sorted((a,b)->Double.compare(emb.cosineSimilarity(b.getEmbedding(),qEmb),emb.cosineSimilarity(a.getEmbedding(),qEmb)))
            .limit(topK).collect(Collectors.toList());
        redis.opsForValue().set(ck,r,CACHE_TTL,TimeUnit.MINUTES);return r;
    }
    public String buildContext(String q,String gid){List<KnowledgeDoc> docs=search(q,gid,3);return docs.isEmpty()?"":docs.stream().map(d->String.format("【%s】\n%s",d.getTitle(),d.getContent())).collect(Collectors.joining("\n\n"));}
    public void batchEmbed(List<KnowledgeDoc> docs){final int B=20;for(int i=0;i<docs.size();i+=B){int end=Math.min(i+B,docs.size());for(int j=i;j<end;j++){KnowledgeDoc d=docs.get(j);d.setEmbedding(emb.generateEmbedding(d.getContent()));mongo.save(d);}}}
}
