package com.lifearchive.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lifearchive.entity.Memory;
import com.lifearchive.mapper.MemoryMapper;
import com.lifearchive.service.StoryService;
import com.lifearchive.service.ai.LLMClient;
import com.lifearchive.service.rag.KnowledgeBaseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * AI 回忆故事生成服务实现
 */
@Service
public class StoryServiceImpl implements StoryService {

    @Autowired
    private MemoryMapper memoryMapper;

    @Autowired
    private KnowledgeBaseService knowledgeBase;

    @Autowired
    private LLMClient llmClient;

    @Value("${app.ai.story.max-memories:10}")
    private int maxMemories;

    // 预设主题及其对应的检索关键词
    private static final Map<String, String> THEME_KEYWORDS = new LinkedHashMap<>() {{
        put("我的大学生活", "大学 校园 毕业 考试 学习 同学 图书馆 宿舍 社团 比赛");
        put("我的旅行回忆", "旅行 旅游 出游 景点 风景 海边 山川 露营");
        put("我的成长故事", "成长 第一次 生日 毕业 面试 入职 获奖 比赛");
        put("我的美食之旅", "美食 餐厅 火锅 小吃 晚餐 午餐 好吃 美味");
        put("我的2024年", "2024");
        put("我的2025年", "2025");
        put("珍贵的友情", "朋友 同学 聚会 聚餐 一起 合照 合影 社团");
        put("我的学习之路", "学习 考试 读书 论文 项目 比赛 课程 讲座");
    }};

    @Override
    public Map<String, Object> generateStory(Long userId, String theme) {
        // Step 1: 检索相关记忆
        List<Memory> relevantMemories = retrieveMemories(userId, theme);

        // Step 2: 构建故事
        Story story;
        if (!relevantMemories.isEmpty() && llmClient.isEnabled()) {
            story = generateWithLLM(theme, relevantMemories);
        } else {
            story = generateWithTemplate(theme, relevantMemories);
        }

        // Step 3: 返回结果
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("title", story.title);
        result.put("content", story.content);
        result.put("wordCount", countChineseWords(story.content));
        result.put("memoryCount", relevantMemories.size());
        result.put("mode", story.mode);
        result.put("sources", relevantMemories.stream().map(m -> Map.of(
                "id", m.getId(), "title", m.getTitle(),
                "photo", "image".equals(m.getFileType()) ? Objects.toString(m.getFileUrl(), "") : "")).toList());
        return result;
    }

    // ========== 记忆检索 ==========

    /**
     * 基于关键词检索相关记忆，结合向量检索
     */
    private List<Memory> retrieveMemories(Long userId, String theme) {
        // 按类型关键词精确匹配
        LambdaQueryWrapper<Memory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Memory::getUserId, userId)
                .orderByAsc(Memory::getEventTime);

        List<Memory> allMemories = memoryMapper.selectList(wrapper);

        // 向量检索相关记忆
        String keywords = THEME_KEYWORDS.getOrDefault(theme, theme);
        Set<Long> matches = new LinkedHashSet<>();
        for (Memory m : allMemories) {
            String text = buildMemoryText(m).toLowerCase(Locale.ROOT);
            if (Arrays.stream(keywords.toLowerCase(Locale.ROOT).split(" +")).anyMatch(text::contains)) {
                matches.add(m.getId());
            }
        }
        if (matches.isEmpty() && !allMemories.isEmpty()) {
            for (var hit : knowledgeBase.search(userId, keywords, maxMemories)) {
                if (hit.similarity > 0.20) matches.add(((Number) hit.metadata.get("id")).longValue());
            }
        }
        // 只从当前账号的数据库结果取材，即使索引已过期也不会越权。
        List<Memory> relevant = allMemories.stream().filter(m -> matches.contains(m.getId())).toList();
        return relevant.subList(Math.max(0, relevant.size() - maxMemories), relevant.size());
    }

    private String buildMemoryText(Memory mem) {
        StringBuilder sb = new StringBuilder();
        if (mem.getTitle() != null) sb.append(mem.getTitle()).append("。");
        if (mem.getDescription() != null) sb.append(mem.getDescription()).append("。");
        if (mem.getContent() != null) sb.append(mem.getContent()).append("。");
        if (mem.getTags() != null) sb.append(mem.getTags()).append("。");
        if (mem.getLocation() != null) sb.append("地点在").append(mem.getLocation()).append("。");
        if (mem.getEmotion() != null) sb.append("情绪是").append(mem.getEmotion()).append("。");
        if (mem.getEventTime() != null) sb.append(mem.getEventTime().toLocalDate());
        if ("travel".equals(mem.getMemoryType())) sb.append("旅行");
        return sb.toString();
    }

    // ========== LLM 生成 ==========

    private Story generateWithLLM(String theme, List<Memory> memories) {
        StringBuilder memoryData = new StringBuilder();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy年MM月dd日");
        int limit = Math.min(memories.size(), maxMemories);
        for (int i = 0; i < limit; i++) {
            Memory m = memories.get(i);
            memoryData.append(i + 1).append(". ");
            memoryData.append("标题：").append(m.getTitle()).append("\n");
            if (m.getEventTime() != null) {
                memoryData.append("   时间：").append(m.getEventTime().format(fmt)).append("\n");
            }
            if (m.getLocation() != null) {
                memoryData.append("   地点：").append(m.getLocation()).append("\n");
            }
            if (m.getEmotion() != null) {
                memoryData.append("   情绪：").append(m.getEmotion()).append("\n");
            }
            if (m.getContent() != null) memoryData.append("   正文：").append(truncate(m.getContent(), 800)).append("\n");
            if (m.getDescription() != null) {
                memoryData.append("   描述：").append(m.getDescription()).append("\n");
            }
            if (m.getAiSummary() != null) {
                memoryData.append("   摘要：").append(m.getAiSummary()).append("\n");
            }
        }

        String prompt = String.format("""
                用第一人称写一篇关于「%s」的回忆文章。
                要求：按时间顺序，情感真挚，Markdown格式，约400-800字。
                记忆数据：
                %s""", theme, memoryData.toString());

        Map<String, String> system = Map.of("role", "system", "content",
                "你是个人传记作家。简洁温暖。用中文。");
        Map<String, String> user = Map.of("role", "user", "content", prompt);

        String content = llmClient.chat(List.of(system, user), 2000);
        if (content == null || content.isEmpty()) {
            // Fallback to template
            return generateWithTemplate(theme, memories);
        }

        // 清理 LLM 回复中可能包裹的 Markdown 代码块
        content = cleanLLMResponse(content);

        return new Story("《" + theme + "》", content, "ai");
    }

    /**
     * 清理 LLM 回复：去除可能包裹的 Markdown 代码块、修复换行等
     */
    private String cleanLLMResponse(String content) {
        if (content == null || content.isEmpty()) return content;

        String trimmed = content.trim();

        // 去除开头的 ```markdown 或 ``` 代码块标记
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
        }
        // 去除结尾的 ``` 代码块标记
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3).trim();
        }

        // 确保段落间有双换行（将单换行转为双换行，但保留已有的双换行）
        // 先将连续3个以上换行压缩为2个
        trimmed = trimmed.replaceAll("\n{3,}", "\n\n");
        // 将非标题行后的单换行转为双换行
        StringBuilder sb = new StringBuilder();
        String[] lines = trimmed.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            sb.append(line);
            if (i < lines.length - 1) {
                String nextLine = lines[i + 1];
                // 如果当前行或下一行是空行、标题、列表、引用，保持原样
                if (line.isEmpty() || nextLine.isEmpty()
                        || line.matches("^#{1,3}\\s.*")
                        || nextLine.matches("^#{1,3}\\s.*")
                        || nextLine.matches("^[-*]\\s.*")
                        || nextLine.matches("^\\d+\\.\\s.*")
                        || nextLine.matches("^>\\s.*")) {
                    sb.append("\n");
                } else {
                    // 段落文本：确保双换行分隔
                    sb.append("\n\n");
                }
            }
        }

        return sb.toString();
    }

    // ========== 模板生成（无LLM回退） ==========

    private Story generateWithTemplate(String theme, List<Memory> memories) {
        String title = "《" + theme + "》";
        StringBuilder article = new StringBuilder();

        for (Memory memory : memories) {
            article.append("## ").append(safeTime(memory).toLocalDate());
            if (memory.getLocation() != null && !memory.getLocation().isBlank()) {
                article.append(" · ").append(memory.getLocation());
            }
            article.append("\n\n**").append(memory.getTitle()).append("**\n\n");
            String body = java.util.stream.Stream.of(memory.getContent(), memory.getDescription(), memory.getAiSummary())
                    .filter(t -> t != null && !t.isBlank()).findFirst().orElse("");
            article.append(body).append("\n\n");
        }
        return new Story(title, article.toString(), "template");
    }

    // ========== 工具方法 ==========

    /**
     * 统计中文字数（中文字符 + 英文单词 + 数字）
     */
    private int countChineseWords(String text) {
        if (text == null || text.isEmpty()) return 0;
        int count = 0;
        boolean inWord = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
                    || Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
                    || Character.UnicodeBlock.of(c) == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_B) {
                count++;  // 每个中文字符计1字
                inWord = false;
            } else if (Character.isLetterOrDigit(c)) {
                if (!inWord) {
                    count++;  // 连续英文字母/数字计1词
                    inWord = true;
                }
            } else {
                inWord = false;
            }
        }
        return count;
    }

    private String truncate(String text, int maxLen) {
        return text.length() > maxLen ? text.substring(0, maxLen) + "…" : text;
    }

    private LocalDateTime safeTime(Memory m) {
        if (m.getEventTime() != null) return m.getEventTime();
        if (m.getCreatedAt() != null) return m.getCreatedAt();
        return LocalDateTime.now();
    }

    private record Story(String title, String content, String mode) {}
}
