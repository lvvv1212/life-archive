package com.lifearchive;

import com.lifearchive.entity.Memory;
import com.lifearchive.service.MemoryService;
import com.lifearchive.service.StoryService;
import com.lifearchive.service.TimelineService;
import com.lifearchive.service.UserService;
import com.lifearchive.service.rag.RAGService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

@ActiveProfiles("dev")
@AutoConfigureMockMvc
@SpringBootTest(properties = {"app.ai.llm.enabled=false", "app.upload.path=target/test-upload/"})
@Transactional
class LifeArchiveApplicationTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired MemoryService memories;

    @Test
    void bookshelfIsPrivateAndSurvivesSourceDeletion() throws Exception {
        var owner = users.register("writer", "test-password", null);
        users.register("reader", "test-password", null);
        String a = "Bearer " + users.login("writer", "test-password");
        String b = "Bearer " + users.login("reader", "test-password");
        var m = memories.createTextMemory(owner.getId(), "校园", "银杏", "diary", "", "", date);
        String draft = json.writeValueAsString(java.util.Map.of("title","我的秋天","content","一起看银杏",
                "mode","manual","ids",List.of(m.getId())));
        mvc.perform(post("/api/books").header("Authorization",b).contentType("application/json").content(draft))
                .andExpect(jsonPath("$.code").value(500));
        var response = mvc.perform(post("/api/books").header("Authorization",a)
                .contentType("application/json").content(draft)).andExpect(jsonPath("$.code").value(200))
                .andReturn().getResponse();
        String path = "/api/books/" + json.readTree(response.getContentAsByteArray()).at("/data/id").asText();
        mvc.perform(get("/api/books").header("Authorization",b)).andExpect(jsonPath("$.data").isEmpty());
        mvc.perform(get(path).header("Authorization",b)).andExpect(jsonPath("$.code").value(500));
        mvc.perform(delete(path).header("Authorization",b)).andExpect(jsonPath("$.code").value(500));
        mvc.perform(post(path).header("Authorization",a).contentType("application/json")
                .content(draft.replace("我的秋天","秋日"))).andExpect(jsonPath("$.code").value(200));
        mvc.perform(get(path).header("Authorization",a)).andExpect(jsonPath("$.data.sources[0].title").value("校园"));
        memories.deleteMemory(m.getId(),owner.getId());
        mvc.perform(get(path).header("Authorization",a)).andExpect(jsonPath("$.data.title").value("秋日"))
                .andExpect(jsonPath("$.data.sources").isEmpty()).andExpect(jsonPath("$.data.content").value("一起看银杏"));
        mvc.perform(delete(path).header("Authorization",a)).andExpect(jsonPath("$.code").value(200));
    }

    @Test
    void privateMediaRequiresItsOwner() throws Exception {
        users.register("owner", "test-password", null);
        users.register("guest", "test-password", null);
        String owner = "Bearer " + users.login("owner", "test-password");
        String guest = "Bearer " + users.login("guest", "test-password");
        byte[] bytes = {1, 2, 3};
        var file = new MockMultipartFile("file", "test.jpg", "image/jpeg", bytes);
        String response = mvc.perform(multipart("/api/memory/upload").file(file)
                        .param("eventTime", date.toString()).header("Authorization", owner))
                .andExpect(jsonPath("$.code").value(200)).andReturn().getResponse().getContentAsString();
        var data = json.readTree(response).get("data");
        String path = "/api/memory/" + data.get("id").asLong();
        try {
            mvc.perform(get(path + "/media")).andExpect(status().isUnauthorized());
            mvc.perform(get(data.get("fileUrl").asText())).andExpect(status().isUnauthorized());
            mvc.perform(get(path + "/media").header("Authorization", guest)).andExpect(status().isNotFound());
            mvc.perform(get(path + "/media").header("Authorization", owner))
                    .andExpect(status().isOk()).andExpect(content().bytes(bytes));
        } finally {
            mvc.perform(delete(path).header("Authorization", owner)).andExpect(jsonPath("$.code").value(200));
        }
    }
    @Autowired StoryService stories;
    @Autowired RAGService assistant;
    @Autowired TimelineService timeline;
    @Autowired UserService users;
    final LocalDateTime date = LocalDateTime.of(2024, 12, 31, 23, 59, 59);

    @Test
    void accountIsolationAndIndexRefresh() {
        Memory a = memories.createTextMemory(1L, "海边甲", "散步", "diary", "平静", "厦门", date);
        memories.createTextMemory(2L, "海边乙", "骑车", "diary", "开心", "青岛", date);
        assertThat(assistant.chat(1L, "海边", List.of()).toString()).contains("海边甲").doesNotContain("海边乙");
        assertThat(assistant.chat(2L, "海边", List.of()).toString()).contains("海边乙").doesNotContain("海边甲");
        assertThat(stories.generateStory(1L, "我的旅行回忆").toString()).contains("散步").doesNotContain("骑车");
        assertThat(stories.generateStory(2L, "海边旅行").toString()).contains("骑车").doesNotContain("散步");
        Memory changes = new Memory();
        changes.setTitle("海边新标题");
        memories.updateMemory(a.getId(), 1L, changes);
        assertThat(assistant.chat(1L, "海边", List.of()).toString()).contains("海边新标题");
        memories.deleteMemory(a.getId(), 1L);
        assertThat(assistant.chat(1L, "海边", List.of()).get("sources")).isEqualTo(List.of());
    }

    @Test
    void tripsUseEventDatesInsteadOfUploadOrder() {
        memories.createTextMemory(1L, "看海", "散步", "travel", "平静", "厦门", date);
        memories.createTextMemory(1L, "旅行日记", "骑车", "diary", "开心", "青岛", date.minusMonths(2));
        memories.createTextMemory(2L, "远足", "散步", "travel", "平静", "上海", date.plusDays(1));
        assertThat(assistant.chat(1L, "我最近一次旅行是什么时候？", List.of()).toString())
                .contains("厦门", "2024-12-31").doesNotContain("青岛", "上海");
        assertThat(assistant.chat(1L, "我第一次旅行是什么时候？", List.of()).toString()).contains("青岛");
    }

    @Test
    void searchAndCalendarRespectFilters() {
        for (int i = 0; i < 3; i++) {
            memories.createTextMemory(1L, "晚风", "图书馆", "diary", "开心", "上海", date);
        }
        memories.createTextMemory(2L, "晚风", "图书馆", "diary", "开心", "上海", date);
        var page = memories.getMemoryList(1L, "diary", "图书馆", 2, 2);
        assertThat(page.getTotal()).isEqualTo(3);
        assertThat(page.getRecords()).hasSize(1);
        assertThat(memories.getMemoryList(1L, "travel", "上海", 1, 10).getTotal()).isZero();
        assertThat(timeline.getTimelineByYear(1L, 2024).getFirst().get("count")).isEqualTo(3);
    }

    @Test
    void registrationAndLogin() {
        users.register("student", "test-password", "");
        assertThat(users.login("student", "test-password")).isNotBlank();
        assertThatThrownBy(() -> users.login("student", "wrong")).isInstanceOf(RuntimeException.class);
    }
}
