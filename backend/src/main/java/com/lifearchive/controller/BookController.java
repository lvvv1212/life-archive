package com.lifearchive.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lifearchive.common.Result;
import com.lifearchive.entity.Memory;
import com.lifearchive.mapper.MemoryMapper;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

/** 书稿独立于记忆库，不会被再次当作原始素材检索。 */
@RestController
@RequestMapping("/api/books")
public class BookController {
    private final JdbcTemplate db;
    private final MemoryMapper memories;

    public BookController(JdbcTemplate db, MemoryMapper memories) {
        this.db = db;
        this.memories = memories;
    }

    @PostConstruct
    void initialize() {
        db.execute("""
                CREATE TABLE IF NOT EXISTS archive_book (
                    id VARCHAR(36) PRIMARY KEY,
                    owner_id BIGINT NOT NULL,
                    title VARCHAR(160) NOT NULL,
                    body LONGTEXT NOT NULL,
                    origin VARCHAR(12) NOT NULL,
                    memory_ids VARCHAR(250) NOT NULL,
                    modified TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    INDEX idx_book_owner (owner_id, modified)
                )
                """);
    }

    public record Draft(@NotBlank @Size(max=160) String title,
                        @NotBlank @Size(max=180000) String content,
                        @NotNull @Pattern(regexp="ai|template|manual") String mode,
                        @NotNull @Size(max=10) List<@NotNull @Positive Long> ids) {}

    @GetMapping
    public Result<?> list(@RequestAttribute Long userId) {
        return Result.success(db.query("""
                SELECT id,title,modified FROM archive_book
                WHERE owner_id=? ORDER BY modified DESC,id
                """, (rs, i) -> Map.of("id", rs.getString(1), "title", rs.getString(2),
                "date", rs.getTimestamp(3).toLocalDateTime().toLocalDate()), userId));
    }

    private Map<Long,Memory> available(Long owner, List<Long> ids) {
        if (ids.isEmpty()) return Map.of();
        return memories.selectList(new LambdaQueryWrapper<Memory>()
                .select(Memory::getId, Memory::getTitle, Memory::getFileType, Memory::getFileUrl)
                .eq(Memory::getUserId, owner).in(Memory::getId, ids))
                .stream().collect(Collectors.toMap(Memory::getId, m -> m));
    }

    @GetMapping("/{id}")
    public Result<?> read(@RequestAttribute Long userId, @PathVariable String id) {
        var rows = db.query("SELECT title,body,origin,memory_ids FROM archive_book WHERE owner_id=? AND id=?",
                (rs, i) -> new Draft(rs.getString(1),rs.getString(2),rs.getString(3),
                        Arrays.stream(rs.getString(4).split(",")).filter(s -> !s.isBlank()).map(Long::valueOf).toList()),
                userId, id);
        if (rows.isEmpty()) return Result.error("没有找到这本回忆录");
        Draft book = rows.getFirst();
        var owned = available(userId, book.ids());
        var sources = book.ids().stream().map(owned::get).filter(Objects::nonNull)
                .map(m -> Map.of("id",m.getId(),"title",m.getTitle(),"photo",
                        "image".equals(m.getFileType()) ? Objects.toString(m.getFileUrl(),"") : "")).toList();
        return Result.success(Map.of("id", id, "title", book.title(), "content", book.content(),
                "mode", book.mode(), "sources", sources));
    }

    @PostMapping({"", "/{id}"})
    public Result<?> save(@RequestAttribute Long userId, @PathVariable(required=false) String id,
                          @Valid @RequestBody Draft draft) {
        if (available(userId,draft.ids()).size() != draft.ids().size())
            return Result.error("素材有变动，请重新选择记忆");
        String ids = draft.ids().stream().map(String::valueOf).collect(Collectors.joining(","));
        if (id == null) {
            id = UUID.randomUUID().toString();
            db.update("INSERT INTO archive_book(id,owner_id,title,body,origin,memory_ids) VALUES(?,?,?,?,?,?)",
                    id,userId,draft.title(),draft.content(),draft.mode(),ids);
        } else if (db.update("""
                UPDATE archive_book SET title=?,body=?,origin=?,memory_ids=?,modified=CURRENT_TIMESTAMP
                WHERE id=? AND owner_id=?
                """,draft.title(),draft.content(),draft.mode(),ids,id,userId) == 0) {
            return Result.error("没有找到这本回忆录");
        }
        return Result.success(Map.of("id",id));
    }

    @DeleteMapping("/{id}")
    public Result<Void> delete(@RequestAttribute Long userId, @PathVariable String id) {
        return db.update("DELETE FROM archive_book WHERE id=? AND owner_id=?",id,userId) == 1
                ? Result.success() : Result.error("没有找到这本回忆录");
    }
}
