# Spring AI Hub

基于 **Spring AI + Vue 3** 的 AI 智能对话平台，集成多模态对话、RAG 文档问答、语音识别、智能客服等功能。

## 项目结构

```
spring-ai-hub/
├── backend/                # Spring Boot 后端
│   ├── src/main/java/com/itheima/ai/
│   │   ├── config/         # AI 客户端配置（多机器人）
│   │   ├── controller/     # API 接口层
│   │   ├── service/        # 业务逻辑层
│   │   ├── tools/          # AI 工具调用（Function Calling）
│   │   ├── repository/     # 数据持久层
│   │   ├── entity/         # 实体 & VO
│   │   └── constants/      # 系统提示词常量
│   └── pom.xml
├── frontend/               # Vue 3 前端
│   ├── src/
│   │   ├── views/          # 页面视图
│   │   ├── components/     # UI 组件
│   │   ├── services/       # API 调用封装
│   │   ├── router/         # 路由配置
│   │   └── stores/         # Pinia 状态管理
│   └── package.json
└── .gitignore
```

## 功能模块

| 模块 | 说明 | 技术点 |
|------|------|--------|
| **AI 智能对话** | 多模态对话（文本/图片/音频），流式输出 | Spring AI ChatClient、Qwen-VL 多模态 |
| **PDF 文档问答** | 上传 PDF，向量化存储，基于 RAG 的文档问答 | Spring AI VectorStore、RAG、PagePdfDocumentReader |
| **哄女友大作战** | AI 角色扮演游戏，数值系统 + 情绪状态机 | System Prompt 工程、ChatMemory 会话管理 |
| **智能客服** | 课程咨询 + 校区查询 + 试听预约，Function Calling | Spring AI Tool、MyBatis-Plus、MySQL |
| **语音识别** | 语音 → 文字 → AI 对话 | 阿里云 DashScope ASR（paraformer-v2） |

## 技术栈

### 后端

- **Spring Boot** 3.3.5
- **Spring AI** 1.0.0（ChatClient、VectorStore、RAG、Tool Calling）
- **MyBatis-Plus** 3.5.10 + MySQL
- **Qwen 系列模型**（qwen-omni-turbo / qwen-plus，兼容 OpenAI 协议）
- **Ollama** 本地模型支持
- **Lombok**

### 前端

- **Vue 3** + Composition API
- **Vite** 6.x
- **Naive UI** 组件库
- **Pinia** 状态管理
- **Vue Router** 4.x
- **marked** + **highlight.js**（Markdown 渲染 & 代码高亮）
- **@pdftron/webviewer**（PDF 预览）

## 快速开始

### 环境要求

- JDK 17+
- Node.js 18+
- MySQL 8.0+
- Maven 3.8+

### 后端启动

```bash
cd backend

# 配置数据库连接（application.yml 中修改 MySQL 用户名/密码）
# 导入数据库表结构后启动

./mvnw spring-boot:run
# 或 Windows: mvnw.cmd spring-boot:run
```

### 前端启动

```bash
cd frontend

npm install
npm run dev
```

### 配置说明

在 `backend/src/main/resources/application.yml` 中配置 AI 服务：

```yaml
spring:
  ai:
    openai:
      api-key: your-dashscope-api-key
      base-url: https://dashscope.aliyuncs.com/compatible-mode
    ollama:
      base-url: http://localhost:11434
  datasource:
    url: jdbc:mysql://localhost:3306/heima_ai
    username: root
    password: your-password
```

## API 接口

| 接口 | 方法 | 说明 |
|------|------|------|
| `/ai/chat` | POST | 通用 AI 对话（支持文本/图片/音频） |
| `/ai/game` | POST | 游戏角色扮演对话 |
| `/ai/service` | POST | 智能客服对话 |
| `/ai/pdf/chat` | POST | PDF 文档问答 |
| `/ai/pdf/upload/{chatId}` | POST | 上传 PDF 文档 |
| `/ai/pdf/file/{chatId}` | GET | 下载 PDF 文档 |

所有对话接口均支持 **SSE 流式输出**（`produces = text/html;charset=UTF-8`）。
