# LifeArchive 人生档案

LifeArchive 把照片、视频和日记放在同一条时间轴上。补录旧照片时可以选择实际发生时间，按地点或心情找回相关片段，再按主题整理成带原始记录链接的图文回忆。浏览器打印功能可以将文章另存为 PDF。

## 快速体验

解压后直接用 Chrome 或 Edge 打开 `LifeArchive-demo.html`，点击「打开示例档案」。这个文件内置页面、照片和 10 条虚构记录，可以单独使用。六张示例图片由 AI 生成。

1. 首页点「播放回忆」，用方向键切换画面，点「开启音乐」听配乐。影院循环展示最近 12 条记录，视频以文字展示，可打开原始记忆播放。
2. 点「制作明信片」，选奶油、松绿或午夜，写一句寄语并下载 PNG。导出内容包含日期和已填写的地点，分享前请检查。
3. 在「记忆日历」打开六月，点照片查看海边列车，或选一个空白日期补写日记。
4. 在「回忆成书」点「自己选素材」，勾选照片、命名、预览，编辑后保存到「我的书架」。也可以选「我的旅行回忆」自动成文。
5. 搜「厦门」，再问记忆助手「我最近一次旅行是什么时候？」，点开引用核对原记录。

**示例档案只在当前页面内存中运行。** 刷新、退出或关闭页面后修改会消失。问答按关键词查找，文章使用本地模板。示例模式不会将文件或问题发到后端。

## 选择运行方式

| 使用方式 | 数据保存位置 | 检索和文章 |
| --- | --- | --- |
| 单文件或登录页的示例档案 | 浏览器内存，刷新重置 | 关键词、模板 |
| 本机版 `dev,local` | 后端工作目录下的 `data/`，重启保留 | 关键词，可选 DeepSeek |
| 开发测试 `dev` | H2 内存库，重启清空记录。上传文件留在 `upload/` | 关键词，可选 DeepSeek |
| Docker Compose | MySQL 和上传文件数据卷 | 本地 ONNX 向量、关键词，可选 DeepSeek |

## Windows 一键运行

双击根目录的 **启动项目.bat**，服务就绪后会打开 http://127.0.0.1:5173 。重复启动会复用当前项目的服务。双击 **停止项目.bat** 关闭前后端，账号、记忆和文件保留在 `backend/data/`。关闭浏览器不会停止服务，请先保存正在编辑的内容再停止。

`start.bat` 和 `stop.bat` 是对应的英文入口，均不依赖 Docker。启动脚本会读取根目录 `.env` 中的 JWT 和 DeepSeek 配置。首次运行需要 JDK 22、Node.js 和联网下载依赖。修改后端源码后请先停止再启动。若端口被其他程序占用，脚本会提示并退出，日志和进程记录位于 `.runtime/`。

## 本机版手动启动

需要 JDK 22 和 Node.js 20 系列（20.19 及以上）或 22.12 及以上版本。本项目使用 Windows、JDK 22、Node.js 24 和 Maven 3.9 测试。首次安装依赖需要网络。设置好 `JAVA_HOME` 后，在项目根目录打开两个 PowerShell 终端。

第一个终端启动后端。

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev,local"
```

已安装 Maven 时可以使用 `mvn` 替换 `.\mvnw.cmd`。macOS 或 Linux 使用 `sh ./mvnw`。如只需临时开发库，把 `dev,local` 改成 `dev`。本机版需要同时启用两个配置，顺序如上。

第二个终端启动前端。

```powershell
cd frontend
npm ci
npm run dev
```

访问 [LifeArchive](http://localhost:5173)，注册并登录自己的账号。Vite 将 `/api` 请求代理到后端。可通过 [健康检查](http://localhost:8080/api/health) 确认服务已启动。使用 Ctrl+C 停止各终端。

固定从 `backend` 目录启动，以免改变数据目录。备份前先停止服务，完整复制 `backend/data/`，其中包含数据库和上传的文件。请妥善保管该目录，文件未做本地加密。

## Docker 版

安装并启动 Docker Desktop。在根目录运行 `docker compose up -d --build`，前端仍按上文单独启动。后端默认配置会加载向量模型，首次需联网下载。首次启动可能耗时较长，等待健康检查成功后再登录。

| 服务 | 本机端口 |
| --- | --- |
| MySQL | 3307 |
| Redis | 6379 |
| Spring Boot | 8080 |
| Vite | 5173 |

用 `docker compose down` 停止服务并保留卷。请勿把本地数据、密钥或 `docker-compose.override.yml` 放入提交包。Docker 配置用于本地运行，未针对公网部署做完整加固。

## 配置与数据范围

Docker Compose 会读取项目根目录的 `.env`。直接启动 Java 时，需要在启动后端的终端中设置环境变量。请按需配置。

| 环境变量 | 用途 |
| --- | --- |
| `LIFEARCHIVE_JWT_SECRET` | 至少 32 字节的随机密钥。未设置或长度不足时，服务使用临时密钥，重启后需重新登录 |
| `DB_PASSWORD` | Docker 的 MySQL 密码，本机 H2 模式无需设置 |
| `DEEPSEEK_API_KEY` | 可选。设置后可使用在线文本分析、问答与文章生成 |

未启用在线模型时，后端使用规则分析、检索和文章模板。启用后，分析会使用标题、描述或日记文字。问答可能会发送问题、近期对话和检索到的文本，生成文章时会发送所选的记忆文字。图片和视频本身不送给语言模型。生成内容需要结合原记录核对。对话和生成结果在当前页面会话内保留，刷新或退出前请复制或导出需要的文章。

旧账号可用原密码登录。原有 MD5 密码记录在成功登录后迁移至 BCrypt，超过 72 字节的旧密码保留旧格式以避免截断。图片和视频需通过带登录凭据的接口读取，原来的公开静态链接不再生效。

## 开发和检查

后端使用 Spring Boot、MyBatis-Plus、H2 或 MySQL。前端使用 Vue 3、TypeScript、Element Plus 和 ECharts。接口见 [API_DOC.md](API_DOC.md)。

```powershell
# 在根目录执行后端测试
mvn -f backend/pom.xml test

# 已安装前端依赖时
cd frontend
npm run build
npm run demo
```

`npm run build` 进行类型检查并生成 `frontend/dist/`。`npm run demo` 重新生成根目录的单文件体验版，使用同一套 Vue 页面和独立的本地数据适配器。
