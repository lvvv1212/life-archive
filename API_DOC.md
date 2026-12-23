# LifeArchive API

本机后端地址为 `http://localhost:8080`。以下路径均以 `/api` 开头。除健康检查、注册和登录外均需请求头 `Authorization: Bearer <token>`。前端通过 Vite 代理访问接口。

普通响应包含 `code`、`message` 和 `data`，业务成功时 `code` 为 200。未登录或登录失效返回 HTTP 401。媒体接口直接返回二进制内容，找不到记录或无权读取时返回 HTTP 404。

## 用户与记忆

| 方法与路径 | 参数或请求体 | 返回数据 |
| --- | --- | --- |
| GET `/api/health` | 无 | 服务状态 |
| POST `/api/user/register` | JSON，username、password、可选 email | userId、username |
| POST `/api/user/login` | JSON，username、password | token、userId |
| GET `/api/user/info` | 无 | 当前用户，密码字段为空 |
| POST `/api/memory/text` | JSON，title、content 和可选的分类、心情、地点、发生时间 | 新记录 |
| POST `/api/memory/upload` | multipart/form-data，file、title、description 和可选元数据 | id、文件类型及元数据 |
| GET `/api/memory/list` | 查询参数见下文 | 数组或分页对象 |
| GET `/api/memory/{id}` | 记忆 ID | 本人记录详情 |
| GET `/api/memory/{id}/media` | 记忆 ID | 图片或视频流 |
| PUT `/api/memory/{id}` | JSON，传入需更新的字段 | 更新后的记录 |
| DELETE `/api/memory/{id}` | 记忆 ID | 删除记录和关联的本地文件 |
| GET `/api/memory/stats` | 无 | total |

日记创建示例

```json
{
  "title": "海边骑行",
  "content": "沿着海岸线骑到灯塔。",
  "memoryType": "travel",
  "emotion": "开心",
  "location": "厦门",
  "eventTime": "2026-07-21T16:20:00"
}
```

发生时间使用本地时间，缺省取服务器当前时间。上传文件上限为 100 MB。文件类型与记忆分类分开保存，一张图片可以归类为旅行。记录中的 fileUrl 是存储标识，浏览器应使用媒体接口读取。

列表按创建时间、ID 倒序排列。page 从 1 开始，size 默认 12，上限 100。memoryType 精确筛选分类，keyword 匹配标题、正文、描述、地点、心情和标签。默认 data 为记录数组。传入 withTotal=true 后，data 包含 items 和 total，total 是当前筛选下的总条数。

## 回顾与创作

| 方法与路径 | 用法 |
| --- | --- |
| GET `/api/timeline/list` | 按发生年份返回 year、count、events |
| GET `/api/timeline/year/{year}` | 查询指定年份 |
| GET `/api/stats/dashboard` | 记忆总数、地点总数、年度和月度趋势、地点、心情与分类分布、最近记录 |
| POST `/api/ai/analyze` | 传入 memoryId，按文件类型选择文字分析方式 |
| POST `/api/ai/analyze/image` | 传入 memoryId，分析标题和描述 |
| POST `/api/ai/analyze/text` | 传入 memoryId，分析文本 |
| POST `/api/assistant/chat` | 传入 question 和可选的 history 数组，返回 answer、sources |
| POST `/api/assistant/rebuild-index` | 重建当前账号索引，返回 indexedCount |
| POST `/api/story/generate` | 传入 theme，返回 title、content、wordCount、memoryCount、mode 和 sources |

history 每项含 role 和 content。引用项含 id 与 title，可通过记忆详情接口核对。故事默认最多选取 10 条相关记忆。mode 为 ai 或 template，memoryCount 为 0 时前端提示更换主题。

## 个人书架

仅限已登录用户操作自己的回忆录。

| 请求 | 用途 |
| --- | --- |
| GET `/api/books` | 获取书架列表 |
| GET `/api/books/{id}` | 获取正文及可用素材 |
| POST `/api/books` | 保存新书 |
| POST `/api/books/{id}` | 更新书稿 |
| DELETE `/api/books/{id}` | 删除书稿，保留原始记忆 |

保存和更新时提交 title、content、mode（manual、template 或 ai）与 ids（最多 10 个素材 ID）。
