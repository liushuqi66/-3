package com.gameagent.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gameagent.config.KafkaEventProducer;
import com.gameagent.dto.SearchRequest;
import com.gameagent.dto.SearchResult;
import com.gameagent.entity.DocumentChunk;
import com.gameagent.entity.KnowledgeDocument;
import com.gameagent.repository.DocumentChunkRepository;
import com.gameagent.repository.KnowledgeDocumentRepository;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatLanguageModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * RAG检索服务 - LangChain4j实现
 * 提供文档摄入、向量检索、混合检索、重排序等功能
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RAGService {

    private final KnowledgeDocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final EmbeddingModel embeddingModel;
    private final ChatLanguageModel chatLanguageModel;
    private final ObjectMapper objectMapper;
    
    @Qualifier("ragEventProducer")
    private final KafkaEventProducer ragEventProducer;

    private static final int CHUNK_SIZE = 500;
    private static final int EMBEDDING_DIM = 1536;

    /**
     * 文档摄入与向量化
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean ingestDocument(KnowledgeDocument document) {
        log.info("文档摄入: title={}, gameId={}", document.getTitle(), document.getGameId());

        try {
            document = documentRepository.save(document);
            List<String> chunks = splitText(document.getContent(), CHUNK_SIZE);
            List<DocumentChunk> chunkEntities = new ArrayList<>();

            for (int i = 0; i < chunks.size(); i++) {
                String chunkText = chunks.get(i);
                float[] embedding = generateEmbedding(chunkText);

                DocumentChunk chunk = DocumentChunk.builder()
                        .documentId(document.getId())
                        .gameId(document.getGameId())
                        .content(chunkText)
                        .chunkIndex(i)
                        .category(document.getCategory())
                        .keywords(extractKeywords(chunkText))
                        .embedding(embedding)
                        .metadata(Map.of(
                                "title", document.getTitle(),
                                "source", document.getSource() != null ? document.getSource() : "",
                                "tags", document.getTags() != null ? document.getTags() : ""
                        ))
                        .createdAt(LocalDateTime.now())
                        .build();

                chunkEntities.add(chunk);
            }

            chunkRepository.saveAll(chunkEntities);

            document.setStatus(1);
            document.setIndexedAt(LocalDateTime.now());
            documentRepository.save(document);

            log.info("文档摄入成功: documentId={}, chunkCount={}", document.getId(), chunks.size());
            
            // 发布RAG索引事件
            publishRAGEvent("ingest:" + document.getTitle(), chunks.size(), 0);
            
            return true;

        } catch (Exception e) {
            log.error("文档摄入失败", e);
            throw new RuntimeException("文档摄入失败: " + e.getMessage());
        }
    }

    /**
     * 批量文档摄入
     */
    @Async
    public CompletableFuture<Integer> ingestDocuments(List<KnowledgeDocument> documents) {
        log.info("批量文档摄入: count={}", documents.size());
        int successCount = 0;
        for (KnowledgeDocument document : documents) {
            try {
                if (ingestDocument(document)) successCount++;
            } catch (Exception e) {
                log.error("文档摄入失败: documentId={}", document.getId(), e);
            }
        }
        log.info("批量文档摄入完成: success={}, total={}", successCount, documents.size());
        return CompletableFuture.completedFuture(successCount);
    }

    /**
     * 语义向量检索（仅检索已审核通过的文档）
     */
    public List<SearchResult> semanticSearch(String query, Long gameId, int topK) {
        log.info("语义检索: query={}, gameId={}, topK={}", query, gameId, topK);

        try {
            float[] queryEmbedding = generateEmbedding(query);
            List<DocumentChunk> allChunks = chunkRepository.findByGameIdAndCategory(gameId, null);

            // 计算余弦相似度并排序，仅返回审核通过的文档
            return allChunks.stream()
                    .filter(c -> c.getEmbedding() != null)
                    .map(chunk -> {
                        float similarity = cosineSimilarity(queryEmbedding, chunk.getEmbedding());
                        KnowledgeDocument doc = documentRepository.findById(chunk.getDocumentId()).orElse(null);
                        // 过滤非审核通过的文档
                        if (doc == null || doc.getReviewStatus() == null || doc.getReviewStatus() != 1) {
                            return null;
                        }
                        return SearchResult.builder()
                                .documentId(chunk.getDocumentId())
                                .title(doc.getTitle())
                                .content(chunk.getContent())
                                .category(chunk.getCategory())
                                .score(similarity)
                                .metadata(chunk.getMetadata())
                                .source(doc.getSource())
                                .url(doc.getUrl())
                                .build();
                    })
                    .filter(r -> r != null)
                    .sorted((a, b) -> Float.compare(b.getScore(), a.getScore()))
                    .limit(topK)
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("语义检索失败", e);
            return Collections.emptyList();
        }
    }

    /**
     * 关键词全文检索（仅检索已审核通过的文档）
     */
    public List<SearchResult> keywordSearch(String query, Long gameId, int topK) {
        log.info("关键词检索: query={}, gameId={}, topK={}", query, gameId, topK);
        return chunkRepository.searchByKeyword(gameId, query, Pageable.ofSize(topK))
                .getContent().stream()
                .map(chunk -> {
                    KnowledgeDocument doc = documentRepository.findById(chunk.getDocumentId()).orElse(null);
                    // 过滤非审核通过的文档
                    if (doc == null || doc.getReviewStatus() == null || doc.getReviewStatus() != 1) {
                        return null;
                    }
                    return SearchResult.builder()
                            .documentId(chunk.getDocumentId())
                            .title(doc.getTitle())
                            .content(chunk.getContent())
                            .category(chunk.getCategory())
                            .score(1.0f)
                            .metadata(chunk.getMetadata())
                            .source(doc.getSource())
                            .url(doc.getUrl())
                            .build();
                })
                .filter(r -> r != null)
                .collect(Collectors.toList());
    }

    /**
     * 混合检索（向量+关键词融合）
     */
    public List<SearchResult> hybridSearch(String query, Long gameId, int topK) {
        log.info("混合检索: query={}, gameId={}, topK={}", query, gameId, topK);

        List<SearchResult> semanticResults = semanticSearch(query, gameId, topK * 2);
        List<SearchResult> keywordResults = keywordSearch(query, gameId, topK * 2);

        Map<Long, SearchResult> merged = new LinkedHashMap<>();
        for (SearchResult r : semanticResults) {
            r.setScore(r.getScore() * 0.6f);
            merged.put(r.getDocumentId(), r);
        }
        for (SearchResult r : keywordResults) {
            if (merged.containsKey(r.getDocumentId())) {
                merged.get(r.getDocumentId()).setScore(merged.get(r.getDocumentId()).getScore() + 0.4f);
            } else {
                r.setScore(0.4f);
                merged.put(r.getDocumentId(), r);
            }
        }

        return merged.values().stream()
                .sorted((a, b) -> Float.compare(b.getScore(), a.getScore()))
                .limit(topK)
                .collect(Collectors.toList());
    }

    /**
     * 使用LLM重排序
     */
    public List<SearchResult> rerankResults(String query, List<SearchResult> results) {
        log.info("重排序: query={}, resultCount={}", query, results.size());
        if (results.isEmpty()) return results;

        try {
            StringBuilder docsText = new StringBuilder();
            int idx = 0;
            for (SearchResult r : results) {
                String snippet = r.getContent().length() > 200
                        ? r.getContent().substring(0, 200) : r.getContent();
                docsText.append(idx++).append(": ").append(snippet).append("\n");
            }

            String prompt = String.format(
                    "请根据查询相关性对以下文档排序。查询: %s\n文档:\n%s\n只返回排序后的索引号，逗号分隔。",
                    query, docsText);

            String ranked = chatLanguageModel.generate(prompt);
            Map<Integer, Float> rankMap = parseRankedIndices(ranked, results.size());

            results.forEach(r -> {
                int i = results.indexOf(r);
                Float rank = rankMap.get(i);
                if (rank != null) r.setRerankScore(rank);
            });

            return results.stream()
                    .sorted((a, b) -> Float.compare(
                            b.getRerankScore() != null ? b.getRerankScore() : b.getScore(),
                            a.getRerankScore() != null ? a.getRerankScore() : a.getScore()))
                    .collect(Collectors.toList());

        } catch (Exception e) {
            log.error("重排序失败", e);
            return results;
        }
    }

    /**
     * 更新文档及向量
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDocument(Long docId, KnowledgeDocument document) {
        log.info("更新文档: docId={}", docId);
        KnowledgeDocument existing = documentRepository.findById(docId)
                .orElseThrow(() -> new RuntimeException("文档不存在"));
        chunkRepository.deleteByDocumentId(docId);
        document.setId(docId);
        document.setVersion(existing.getVersion() + 1);
        document.setStatus(0);
        return ingestDocument(document);
    }

    /**
     * 删除文档及向量
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDocument(Long docId) {
        log.info("删除文档: docId={}", docId);
        chunkRepository.deleteByDocumentId(docId);
        documentRepository.findById(docId).ifPresent(doc -> {
            doc.setDeleted(1);
            documentRepository.save(doc);
        });
        return true;
    }

    /**
     * 获取相关上下文
     */
    public String getRelevantContext(String query, Long gameId, int maxTokens) {
        long startTime = System.currentTimeMillis();
        List<SearchResult> results = hybridSearch(query, gameId, 10);
        results = rerankResults(query, results);

        StringBuilder context = new StringBuilder();
        int totalTokens = 0;
        for (SearchResult result : results) {
            int estimatedTokens = result.getContent().length() / 4;
            if (totalTokens + estimatedTokens > maxTokens) break;
            context.append("【").append(result.getTitle()).append("】\n");
            context.append(result.getContent()).append("\n\n");
            totalTokens += estimatedTokens;
        }
        
        // 发布RAG检索事件
        long latency = System.currentTimeMillis() - startTime;
        publishRAGEvent(query, results.size(), latency);
        
        return context.toString();
    }

    /**
     * 构建Prompt
     */
    public String buildPrompt(String query, String context, Map<String, Object> userPreferences) {
        String style = userPreferences != null && userPreferences.containsKey("responseStyle")
                ? userPreferences.get("responseStyle").toString() : "详细";

        return String.format(
                "你是一个专业的游戏攻略助手。请根据以下上下文信息回答用户的问题。\n\n" +
                "上下文信息:\n%s\n\n" +
                "用户问题: %s\n\n" +
                "请用%s的风格回答，确保信息准确、有用。", context, query, style);
    }

    /**
     * 评估答案质量
     */
    public Map<String, Object> evaluateAnswer(String question, String answer, String context) {
        log.info("评估答案质量: question={}", question);
        try {
            String evalPrompt = String.format(
                    "评估回答质量。\n问题: %s\n回答: %s\n上下文: %s\n" +
                    "评估1-5分: 准确性,相关性,完整性,可读性。返回JSON。",
                    question, answer, context);

            String response = chatLanguageModel.generate(evalPrompt);
            Map<String, Object> evaluation = new HashMap<>();
            evaluation.put("response", response);
            evaluation.put("timestamp", LocalDateTime.now());
            return evaluation;

        } catch (Exception e) {
            log.error("评估答案失败", e);
            Map<String, Object> error = new HashMap<>();
            error.put("error", e.getMessage());
            return error;
        }
    }

    /**
     * 索引文档
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean indexDocument(Long docId) {
        KnowledgeDocument document = documentRepository.findById(docId)
                .orElseThrow(() -> new RuntimeException("文档不存在"));
        return ingestDocument(document);
    }

    // ===== 优化方法：动态权重 + 事实校验 =====

    /**
     * 根据意图类型调整混合检索权重
     * strategy/damage → 语义优先(0.7:0.3)
     * quest/equipment → 关键词优先(0.3:0.7)
     * 默认 → 标准混合(0.6:0.4)
     */
    public List<SearchResult> hybridSearchWithIntent(String query, Long gameId, int topK, String intent) {
        log.info("意图感知混合检索: query={}, intent={}", query, intent);

        float semanticWeight = 0.6f;
        float keywordWeight = 0.4f;

        if (intent != null) {
            switch (intent) {
                case "strategy", "damage" -> {
                    // 攻略/伤害计算：语义理解更重要
                    semanticWeight = 0.7f;
                    keywordWeight = 0.3f;
                }
                case "quest", "equipment" -> {
                    // 任务/装备：精确关键词匹配更重要
                    semanticWeight = 0.3f;
                    keywordWeight = 0.7f;
                }
                case "comparison" -> {
                    // 对比分析：语义为主，扩大召回
                    semanticWeight = 0.65f;
                    keywordWeight = 0.35f;
                    topK = Math.max(topK, 8);  // 扩大 topK
                }
            }
        }

        List<SearchResult> semanticResults = semanticSearch(query, gameId, Math.max(topK, 5));
        List<SearchResult> keywordResults = keywordSearch(query, gameId, Math.max(topK, 5));

        Map<Long, SearchResult> merged = new LinkedHashMap<>();
        for (SearchResult r : semanticResults) {
            r.setScore(r.getScore() * semanticWeight);
            merged.put(r.getDocumentId(), r);
        }
        for (SearchResult r : keywordResults) {
            if (merged.containsKey(r.getDocumentId())) {
                merged.get(r.getDocumentId()).setScore(
                    merged.get(r.getDocumentId()).getScore() + keywordWeight * r.getScore());
            } else {
                r.setScore(keywordWeight * r.getScore());
                merged.put(r.getDocumentId(), r);
            }
        }

        return merged.values().stream()
                .sorted((a, b) -> Float.compare(b.getScore(), a.getScore()))
                .limit(topK)
                .collect(Collectors.toList());
    }

    /**
     * 事实核查：验证回答中的关键声明能否在知识库中找到依据
     */
    public Map<String, Object> factCheck(String answer, String context, Long gameId) {
        log.info("事实核查: answer.length={}", answer != null ? answer.length() : 0);
        Map<String, Object> result = new HashMap<>();

        try {
            // 提取回答中的关键声明（数值、人名、专有名词）
            List<String> claims = extractClaims(answer);

            // 对每条声明进行知识库验证
            List<Map<String, Object>> claimResults = new ArrayList<>();
            int verifiedCount = 0;
            int unverifiedCount = 0;

            for (String claim : claims) {
                // 在上下文中搜索验证
                boolean found = context != null &&
                    context.toLowerCase().contains(claim.toLowerCase());
                Map<String, Object> claimCheck = new HashMap<>();
                claimCheck.put("claim", claim);
                claimCheck.put("verified", found);

                if (!found && gameId != null) {
                    // 回退到关键词搜索
                    List<SearchResult> backupCheck = keywordSearch(claim, gameId, 1);
                    found = !backupCheck.isEmpty();
                    claimCheck.put("verifiedInKB", found);
                    claimCheck.put("backupSource", backupCheck.isEmpty() ? null :
                        backupCheck.get(0).getTitle());
                }

                if (found) verifiedCount++;
                else unverifiedCount++;

                claimResults.add(claimCheck);
            }

            double verificationRate = claims.isEmpty() ? 1.0 :
                (double) verifiedCount / claims.size();
            result.put("verified", verificationRate >= 0.6);
            result.put("verificationRate", verificationRate);
            result.put("verifiedCount", verifiedCount);
            result.put("unverifiedCount", unverifiedCount);
            result.put("claims", claimResults);

            if (verificationRate < 0.5) {
                result.put("warning", "回答中多项声称无法在知识库中验证，建议标注为'仅供参考'");
            }

        } catch (Exception e) {
            log.error("事实核查失败", e);
            result.put("error", e.getMessage());
            result.put("verified", true);  // 保守策略：不因核查失败而丢弃回答
        }

        return result;
    }

    /**
     * 从回答中提取关键声明
     */
    private List<String> extractClaims(String text) {
        if (text == null || text.isEmpty()) return List.of();
        List<String> claims = new ArrayList<>();

        // 提取数值声明
        java.util.regex.Pattern numPattern = java.util.regex.Pattern.compile(
            "(\\d+[~\\-]?\\d*)\\s*(伤害|级|万|亿|秒|%|攻|防)");
        java.util.regex.Matcher m = numPattern.matcher(text);
        while (m.find() && claims.size() < 5) {
            claims.add(m.group());
        }

        // 提取专有名词（引号中的）
        java.util.regex.Pattern namePattern = java.util.regex.Pattern.compile(
            "[「《]([^」》]{2,8})[」》]");
        m = namePattern.matcher(text);
        while (m.find() && claims.size() < 10) {
            claims.add(m.group(1));
        }

        return claims;
    }

    // ===== 辅助方法 =====

    private List<String> splitText(String text, int chunkSize) {
        List<String> chunks = new ArrayList<>();
        for (int i = 0; i < text.length(); i += chunkSize) {
            chunks.add(text.substring(i, Math.min(i + chunkSize, text.length())));
        }
        return chunks;
    }

    private float[] generateEmbedding(String text) {
        try {
            Response<Embedding> response = embeddingModel.embed(TextSegment.from(text));
            float[] vector = response.content().vectorAsList().stream()
                    .mapToDouble(Float::floatValue)
                    .collect(() -> new float[EMBEDDING_DIM],
                            (arr, d) -> {},
                            (a, b) -> {});
            // 直接从List转换
            List<Float> floats = response.content().vectorAsList();
            float[] result = new float[floats.size()];
            for (int i = 0; i < floats.size(); i++) {
                result[i] = floats.get(i);
            }
            return result;
        } catch (Exception e) {
            log.error("生成嵌入失败", e);
            return new float[EMBEDDING_DIM];
        }
    }

    private List<String> extractKeywords(String text) {
        return Arrays.stream(text.split("\\s+"))
                .filter(w -> w.length() > 2)
                .distinct()
                .limit(10)
                .collect(Collectors.toList());
    }

    private float cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) return 0f;
        float dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return (normA == 0 || normB == 0) ? 0f : dot / (float) (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private Map<Integer, Float> parseRankedIndices(String ranked, int total) {
        Map<Integer, Float> map = new HashMap<>();
        try {
            String[] ids = ranked.replaceAll("[^0-9,]", "").split(",");
            for (int i = 0; i < ids.length; i++) {
                String trimmed = ids[i].trim();
                if (!trimmed.isEmpty()) {
                    map.put(Integer.parseInt(trimmed), (float) (ids.length - i));
                }
            }
        } catch (Exception e) {
            log.error("解析重排序结果失败", e);
        }
        return map;
    }
    
    /**
     * 发布RAG事件到Kafka
     */
    private void publishRAGEvent(String query, int resultCount, long latencyMs) {
        try {
            Map<String, Object> event = new HashMap<>();
            event.put("type", "RAG_SEARCHED");
            event.put("query", query != null ? query.substring(0, Math.min(100, query.length())) : "");
            event.put("resultCount", resultCount);
            event.put("latencyMs", latencyMs);
            event.put("timestamp", System.currentTimeMillis());
            ragEventProducer.sendEvent(query != null ? String.valueOf(query.hashCode()) : "unknown", event);
        } catch (Exception e) {
            log.warn("Kafka RAG事件发布失败(非关键): {}", e.getMessage());
        }
    }
}
