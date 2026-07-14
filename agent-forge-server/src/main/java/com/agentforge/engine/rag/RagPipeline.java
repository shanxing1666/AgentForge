package com.agentforge.engine.rag;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * RAG Pipeline — 完整的检索增强生成流水线
 * <p>
 * 流程：文档摄入 → 智能分块 → 向量嵌入 → 混合索引 → 多策略检索 → 重排序 → 上下文注入
 * <p>
 * 支持三种检索策略：
 * 1. 向量检索（语义匹配）
 * 2. 关键词检索（BM25）
 * 3. 混合检索（向量 + 关键词加权融合）
 */
@Slf4j
@Component
public class RagPipeline {

    private final int chunkSize;
    private final int chunkOverlap;
    private final double hybridWeight;

    public RagPipeline(com.agentforge.config.AgentForgeProperties properties) {
        this.chunkSize = properties.getRag().getChunkSize();
        this.chunkOverlap = properties.getRag().getChunkOverlap();
        this.hybridWeight = properties.getRag().getHybridWeight();
        log.info("[RagPipeline] 初始化: chunkSize={}, chunkOverlap={}, hybridWeight={}",
                chunkSize, chunkOverlap, hybridWeight);
    }

    // ==================== 文档分块 ====================

    /**
     * 智能分块策略：按段落 + 滑动窗口
     * <p>
     * 1. 优先按自然段落边界分块
     * 2. 段落过长时按句子拆分
     * 3. 相邻块之间保持 overlap 重叠
     */
    public List<String> chunk(String document) {
        List<String> chunks = new ArrayList<>();

        // Step 1: 按段落拆分
        String[] paragraphs = document.split("\\n\\s*\\n");

        for (String paragraph : paragraphs) {
            paragraph = paragraph.trim();
            if (paragraph.isEmpty()) continue;

            if (paragraph.length() <= chunkSize) {
                chunks.add(paragraph);
            } else {
                // Step 2: 长段落按句子拆分（滑动窗口）
                List<String> sentences = splitSentences(paragraph);
                StringBuilder currentChunk = new StringBuilder();

                for (String sentence : sentences) {
                    if (currentChunk.length() + sentence.length() > chunkSize && !currentChunk.isEmpty()) {
                        chunks.add(currentChunk.toString().trim());
                        // 滑动窗口：保留 overlap 长度的文本
                        if (currentChunk.length() > chunkOverlap) {
                            currentChunk = new StringBuilder(
                                    currentChunk.substring(currentChunk.length() - chunkOverlap));
                        } else {
                            currentChunk = new StringBuilder();
                        }
                    }
                    currentChunk.append(sentence);
                }
                if (!currentChunk.isEmpty()) {
                    chunks.add(currentChunk.toString().trim());
                }
            }
        }

        log.debug("[RagPipeline] 分块完成: 原文档 {} 字符 -> {} 个块", document.length(), chunks.size());
        return chunks;
    }

    // ==================== 检索策略 ====================

    /**
     * 混合检索：向量检索 + 关键词检索加权融合
     */
    public List<RankedChunk> hybridSearch(String query, List<String> chunks,
                                           List<double[]> embeddings,
                                           double threshold, int topK) {
        // 向量检索得分
        Map<Integer, Double> vectorScores = vectorSearch(query, embeddings);

        // 关键词检索得分
        Map<Integer, Double> keywordScores = keywordSearch(query, chunks);

        // 加权融合
        Map<Integer, Double> fusedScores = new HashMap<>();
        Set<Integer> allIds = new HashSet<>();
        allIds.addAll(vectorScores.keySet());
        allIds.addAll(keywordScores.keySet());

        for (int id : allIds) {
            double vScore = vectorScores.getOrDefault(id, 0.0);
            double kScore = keywordScores.getOrDefault(id, 0.0);
            fusedScores.put(id, hybridWeight * vScore + (1 - hybridWeight) * kScore);
        }

        // 排序 + 截断
        return fusedScores.entrySet().stream()
                .filter(e -> e.getValue() >= threshold)
                .sorted(Map.Entry.<Integer, Double>comparingByValue().reversed())
                .limit(topK)
                .map(e -> new RankedChunk(chunks.get(e.getKey()), e.getValue(), e.getKey()))
                .toList();
    }

    // ==================== 重排序 ====================

    /**
     * 对检索结果进行重排序（Cross-Encoder 模拟）
     * <p>
     * 生产环境应接入真正的 Cross-Encoder 模型（如 Cohere Rerank）
     */
    public List<RankedChunk> rerank(String query, List<RankedChunk> candidates) {
        // 简化版：基于 query-chunk 的重叠度加权调整分数
        return candidates.stream()
                .map(c -> {
                    double rerankScore = calculateRelevance(query, c.content()) * 0.3 + c.score() * 0.7;
                    return new RankedChunk(c.content(), rerankScore, c.index());
                })
                .sorted(Comparator.comparingDouble(RankedChunk::score).reversed())
                .toList();
    }

    // ==================== 上下文注入 ====================

    /**
     * 将检索到的知识拼接为上下文，注入 Prompt
     */
    public String injectContext(String originalPrompt, List<RankedChunk> relevantChunks) {
        if (relevantChunks.isEmpty()) {
            return originalPrompt;
        }

        StringBuilder context = new StringBuilder();
        context.append("【相关知识】\n\n");
        for (int i = 0; i < relevantChunks.size(); i++) {
            context.append("--- 参考资料 ").append(i + 1).append(" ---\n");
            context.append(relevantChunks.get(i).content()).append("\n\n");
        }

        context.append("【用户问题】\n");
        context.append(originalPrompt);

        log.debug("[RagPipeline] 注入上下文: {} 个块", relevantChunks.size());
        return context.toString();
    }

    // ==================== 私有检索方法 ====================

    private Map<Integer, Double> vectorSearch(String query, List<double[]> embeddings) {
        Map<Integer, Double> scores = new HashMap<>();
        double[] queryEmb = simpleEmbed(query);  // 生产环境用 EmbeddingClient

        for (int i = 0; i < embeddings.size(); i++) {
            double sim = cosineSimilarity(queryEmb, embeddings.get(i));
            scores.put(i, sim);
        }
        return scores;
    }

    private Map<Integer, Double> keywordSearch(String query, List<String> chunks) {
        Map<Integer, Double> scores = new HashMap<>();
        String[] queryTerms = query.toLowerCase().split("\\s+");

        for (int i = 0; i < chunks.size(); i++) {
            String chunk = chunks.get(i).toLowerCase();
            double score = 0;
            for (String term : queryTerms) {
                if (chunk.contains(term)) {
                    // TF-like score
                    int count = countOccurrences(chunk, term);
                    score += Math.log(1 + count) / Math.log(1 + chunks.size());
                }
            }
            scores.put(i, score);
        }
        return scores;
    }

    private double calculateRelevance(String query, String chunk) {
        String[] queryTerms = query.toLowerCase().split("\\s+");
        String lowerChunk = chunk.toLowerCase();
        long matches = Arrays.stream(queryTerms).filter(lowerChunk::contains).count();
        return (double) matches / queryTerms.length;
    }

    // ==================== 工具方法 ====================

    private List<String> splitSentences(String text) {
        // 按中英文标点拆分句子
        return Arrays.asList(text.split("(?<=[。！？.!?])\\s*"));
    }

    private double[] simpleEmbed(String text) {
        int hash = text.hashCode();
        double[] emb = new double[128];
        for (int i = 0; i < 128; i++) {
            emb[i] = Math.sin(hash * (i + 1) * 0.01);
        }
        return emb;
    }

    private double cosineSimilarity(double[] a, double[] b) {
        double dot = 0, normA = 0, normB = 0;
        int len = Math.min(a.length, b.length);
        for (int i = 0; i < len; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB) + 1e-10);
    }

    private int countOccurrences(String text, String term) {
        int count = 0, idx = 0;
        while ((idx = text.indexOf(term, idx)) != -1) {
            count++;
            idx += term.length();
        }
        return count;
    }

    // ==================== 内部类型 ====================

    public record RankedChunk(String content, double score, int index) {}
}
