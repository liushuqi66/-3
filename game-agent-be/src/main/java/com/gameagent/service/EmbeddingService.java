package com.gameagent.service;
import lombok.extern.slf4j.Slf4j;import org.springframework.stereotype.Service;
import java.util.*;
@Slf4j @Service
public class EmbeddingService {
    public List<Double> generateEmbedding(String t){return Collections.nCopies(1536,0.0);}
    public double cosineSimilarity(List<Double> a,List<Double> b){
        if(a.size()!=b.size()) return 0.0;double dot=0,nA=0,nB=0;
        for(int i=0;i<a.size();i++){dot+=a.get(i)*b.get(i);nA+=a.get(i)*a.get(i);nB+=b.get(i)*b.get(i);}
        return dot/(Math.sqrt(nA)*Math.sqrt(nB)+1e-10);
    }
}
