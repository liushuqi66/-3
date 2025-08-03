package com.gameagent.service;
import com.gameagent.entity.KnowledgeDoc;import lombok.RequiredArgsConstructor;import lombok.extern.slf4j.Slf4j;
import org.springframework.data.mongodb.core.MongoTemplate;import org.springframework.stereotype.Service;
import java.util.*;import java.util.stream.Collectors;
@Slf4j @Service @RequiredArgsConstructor
public class RAGService {
    private final MongoTemplate mongo;private final EmbeddingService emb;
    public List<KnowledgeDoc> search(String q,String gid,int topK){
        List<Double> qEmb=emb.generateEmbedding(q);
        List<KnowledgeDoc> docs=mongo.findAll(KnowledgeDoc.class);
        return docs.stream().filter(d->d.getEmbedding()!=null)
            .sorted((a,b)->Double.compare(emb.cosineSimilarity(b.getEmbedding(),qEmb),emb.cosineSimilarity(a.getEmbedding(),qEmb)))
            .limit(topK).collect(Collectors.toList());
    }
    public String buildContext(String q,String gid){List<KnowledgeDoc> docs=search(q,gid,3);return docs.isEmpty()?"":docs.stream().map(d->String.format("【%s】\n%s",d.getTitle(),d.getContent())).collect(Collectors.joining("\n\n"));}
}
