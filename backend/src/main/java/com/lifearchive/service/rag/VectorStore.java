package com.lifearchive.service.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;

import java.util.*;

/** 单个用户的只读检索快照，在发布前完成所有写入。 */
public class VectorStore {

    /**
     * Spring AI 向量库（进程内，零外部依赖）。
     * 类型为 org.springframework.ai.vectorstore.VectorStore，因与本项目类名冲突，此处用全限定名。
     */
    private final org.springframework.ai.vectorstore.VectorStore delegate;

    // 离线检索保留原文，按建索引时的时间顺序处理同分结果。
    private final Map<String, Document> docIndex = new LinkedHashMap<>();

    /**
     * 注入本地 ONNX 向量化模型（由 spring-ai-starter-model-transformers 自动配置）。
     */
    public VectorStore(EmbeddingModel embeddingModel) {
        this.delegate = embeddingModel == null ? null : SimpleVectorStore.builder(embeddingModel).build();
    }

    /**
     * 注意：Spring AI 的 Document 不允许 metadata 含 null 值，此处统一剔除 null 项
     * （调用方可能传入 location/emotion 等为 null 的字段；检索侧对缺失 key 均有兜底）。
     */
    public void put(String id, String text, Map<String, Object> metadata) {
        Map<String, Object> meta = new HashMap<>();
        if (metadata != null) {
            metadata.forEach((k, v) -> {
                if (v != null) meta.put(k, v);
            });
        }
        Document doc = new Document(id, text, meta);
        docIndex.put(id, doc);
        if (delegate != null) delegate.add(List.of(doc));
    }

    /**
     * 检索与 query 最相似的 topK 个文档，按相似度降序返回。
     * 返回的相似度为真实余弦相似度（约 [0,1]，相关越高越接近 1）。
     */
    public List<SearchResult> search(String query, int topK) {
        if (docIndex.isEmpty()) {
            return Collections.emptyList();
        }
        if (delegate == null) {
            // 离线开发模式按关键词和连续双字匹配。分数仅用于排序。
            String q = query.toLowerCase(Locale.ROOT);
            Set<String> terms = new HashSet<>(Arrays.asList(q.split(" +")));
            for (int i = 0; i + 1 < q.length(); i++) terms.add(q.substring(i, i + 2));
            terms.removeIf(String::isBlank);
            return docIndex.values().stream().map(doc -> {
                String text = doc.getText().toLowerCase(Locale.ROOT);
                long matches = terms.stream().filter(text::contains).count();
                return new SearchResult(doc.getId(), Math.min(1, matches * 0.5), doc.getText(), doc.getMetadata());
            }).filter(hit -> hit.similarity > 0)
              .sorted(Comparator.comparingDouble((SearchResult hit) -> hit.similarity).reversed())
              .limit(topK).toList();
        }
        SearchRequest request = SearchRequest.builder().query(query).topK(topK).build();
        return delegate.similaritySearch(request).stream()
                .map(d -> new SearchResult(d.getId(), d.getScore() != null ? d.getScore() : 0.0,
                        d.getText(), d.getMetadata())).toList();
    }

    // ========== 对外结果结构（与旧实现保持兼容） ==========

    /**
     * 检索结果：调用方依赖的字段 id / similarity / text / metadata 全部保留。
     */
    public static class SearchResult {
        public String id;
        public double similarity;
        public String text;
        public Map<String, Object> metadata;

        SearchResult(String id, double similarity, String text, Map<String, Object> metadata) {
            this.id = id;
            this.similarity = similarity;
            this.text = text;
            this.metadata = metadata;
        }
    }
}
