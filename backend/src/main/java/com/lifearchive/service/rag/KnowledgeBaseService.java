package com.lifearchive.service.rag;

import com.lifearchive.entity.Memory;
import com.lifearchive.mapper.MemoryMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;

/**
 * RAG 知识库服务
 * 负责将用户记忆数据索引到向量存储中，供检索使用
 */
@Service
public class KnowledgeBaseService {

    @Autowired
    private MemoryMapper memoryMapper;

    @Autowired private ObjectProvider<EmbeddingModel> models;

    private record Snapshot(List<Memory> rows, VectorStore index) {}
    private final LinkedHashMap<Long, Snapshot> snapshots = new LinkedHashMap<>(8, 0.75f, true);

    // 时间极值必须覆盖所有候选，不能先按语义相似度截断。
    public Optional<Memory> findTrip(Long userId, boolean first) {
        return Optional.ofNullable(memoryMapper.selectOne(new LambdaQueryWrapper<Memory>()
                .eq(Memory::getUserId, userId)
                .and(q -> q.eq(Memory::getMemoryType, "travel")
                        .or().like(Memory::getTitle, "旅行").or().like(Memory::getContent, "旅行")
                        .or().like(Memory::getDescription, "旅行").or().like(Memory::getTags, "旅行"))
                .orderBy(true, first, Memory::getEventTime, Memory::getId).last("LIMIT 1")));
    }

    public int buildIndex(Long userId) {
        return snapshot(userId, true).rows().size();
    }

    public List<VectorStore.SearchResult> search(Long userId, String query, int limit) {
        return snapshot(userId, false).index().search(query, limit);
    }

    // 每次用当前用户的有效记录核对快照。写入、编辑、分析、删除后，下次检索即可生效。
    private Snapshot snapshot(Long userId, boolean force) {
        Objects.requireNonNull(userId);
        List<Memory> memories = memoryMapper.selectList(
                new LambdaQueryWrapper<Memory>()
                        .eq(Memory::getUserId, userId).orderByDesc(Memory::getEventTime).orderByDesc(Memory::getId));
        synchronized (snapshots) {
            Snapshot cached = snapshots.get(userId);
            if (!force && cached != null && cached.rows().equals(memories)) return cached;
        }
        VectorStore vectorStore = new VectorStore(models.getIfAvailable());
        for (Memory mem : memories) {
            // 拼接文档文本：标题 + 描述 + 内容 + AI标签
            StringBuilder text = new StringBuilder();
            if (mem.getTitle() != null) text.append(mem.getTitle()).append("。");
            if (mem.getDescription() != null) text.append(mem.getDescription()).append("。");
            if (mem.getContent() != null) text.append(mem.getContent()).append("。");
            if (mem.getAiSummary() != null) text.append(mem.getAiSummary()).append("。");
            if (mem.getTags() != null) text.append(mem.getTags()).append("。");
            if (mem.getLocation() != null) text.append("地点在").append(mem.getLocation()).append("。");
            if (mem.getEmotion() != null) text.append("情绪是").append(mem.getEmotion()).append("。");
            if (mem.getMemoryType() != null) text.append("类型是").append(mem.getMemoryType()).append("。");

            if (mem.getEventTime() != null) text.append(mem.getEventTime().toLocalDate());
            if ("travel".equals(mem.getMemoryType())) text.append("旅行");
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("id", mem.getId());
            metadata.put("title", mem.getTitle());
            metadata.put("time", mem.getEventTime() != null ? mem.getEventTime().toString() : "");
            metadata.put("type", mem.getMemoryType());
            metadata.put("location", mem.getLocation());
            metadata.put("emotion", mem.getEmotion());

            vectorStore.put("mem_" + mem.getId(), text.toString(), metadata);
        }

        Snapshot result = new Snapshot(memories, vectorStore);
        synchronized (snapshots) {
            snapshots.put(userId, result);
            if (snapshots.size() > 8) snapshots.pollFirstEntry();
        }
        return result;
    }
}
