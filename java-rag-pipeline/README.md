# 🚀 Java RAG Pipeline -  No Python, No Compromise

[![CI](https://github.com/your-username/java-rag-pipeline/actions/workflows/ci.yml/badge.svg)](https://github.com/your-username/java-rag-pipeline/actions)
[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-brightgreen?logo=spring)](https://spring.io/projects/spring-boot)
[![LangChain4j](https://img.shields.io/badge/LangChain4j-0.36-blue)](https://github.com/langchain4j/langchain4j)
[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

> A production-ready **Retrieval-Augmented Generation (RAG)** pipeline built entirely in Java.  
> No Python. No subprocess hacks. No excuses.
---

## 📐 Architecture

```
┌─────────────────────────────────────────────────────────────────┐
│                       RAG Pipeline                              │
│                                                                 │
│  ┌──────────┐    ┌──────────┐    ┌──────────┐    ┌──────────┐  │
│  │ Document │───▶│ Chunker  │───▶│ Embedder │───▶│pgvector  │  │
│  │  Parser  │    │(LangChain│    │(OpenAI)  │    │  Store   │  │
│  │  (Tika)  │    │   4j)    │    │          │    │          │  │
│  └──────────┘    └──────────┘    └──────────┘    └──────────┘  │
│                                                        │        │
│  ┌──────────┐    ┌──────────┐    ┌──────────┐         │        │
│  │  Answer  │◀───│  Claude  │◀───│ Retrieval│◀────────┘        │
│  │          │    │   LLM    │    │  Search  │  cosine sim.     │
│  └──────────┘    └──────────┘    └──────────┘                  │
└─────────────────────────────────────────────────────────────────┘
```

## 🛠 Tech Stack

| Component         | Technology                    |
|-------------------|-------------------------------|
| Language          | Java 21 (virtual threads)     |
| Framework         | Spring Boot 3.3               |
| RAG Orchestration | LangChain4j 0.36              |
| Generation LLM    | Anthropic Claude (Sonnet)     |
| Embedding Model   | OpenAI text-embedding-3-small |
| Vector Store      | PostgreSQL + pgvector         |
| Cache             | Caffeine                      |
| Tests             | JUnit 5 + Mockito             |
| CI                | GitHub Actions                |

---

## ⚡ Quick Start

### Prerequisites

- Java 21+
- Docker & Docker Compose
- Anthropic API key
- OpenAI API key (for embeddings)

### 1. Clone and configure

```bash
git clone https://github.com/agarwal24garima/java-rag-pipeline.git
cd java-rag-pipeline

cp .env.example .env
# Edit .env and add your API keys
```

### 2. Start dependencies

```bash
docker-compose up pgvector -d
```

### 3. Run the app

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The API is now available at `http://localhost:8080`.

---

## 🔌 API Reference

### Ingest Text

```bash
curl -X POST http://localhost:8080/api/rag/ingest/text \
  -H "Content-Type: application/json" \
  -d '{
    "text": "Our refund policy allows returns within 30 days of purchase...",
    "sourceId": "refund-policy-v2",
    "metadata": { "department": "support", "version": "2" }
  }'
```

### Ingest a File (PDF, DOCX, TXT...)

```bash
curl -X POST http://localhost:8080/api/rag/ingest/file \
  -F "file=@/path/to/your/document.pdf"
```

### Ingest a File (Async — returns immediately)

```bash
curl -X POST http://localhost:8080/api/rag/ingest/file/async \
  -F "file=@/path/to/large-document.pdf"
```

### Query

```bash
curl -X POST http://localhost:8080/api/rag/query \
  -H "Content-Type: application/json" \
  -d '{
    "question": "Can I return a digital product?",
    "maxResults": 5
  }'
```

**Response:**

```json
{
  "question": "Can I return a digital product?",
  "answer": "No, digital products are non-refundable according to the policy.",
  "sources": ["refund-policy-v2"],
  "retrievedChunks": [
    {
      "text": "Digital products are non-refundable...",
      "source": "refund-policy-v2",
      "relevanceScore": 0.91
    }
  ],
  "hasContext": true,
  "durationMs": 340
}
```

---

## ⚙️ Configuration

All tunable parameters live in `application.yml`:

| Property | Default | Description |
|----------|---------|-------------|
| `rag.chunking.size` | `500` | Characters per chunk |
| `rag.chunking.overlap` | `50` | Overlap between chunks |
| `rag.retrieval.max-results` | `5` | Chunks returned per query |
| `rag.retrieval.min-score` | `0.70` | Minimum cosine similarity |
| `rag.chat.temperature` | `0.3` | Lower = more factual |
| `rag.chat.max-tokens` | `2048` | Max tokens in LLM response |

---

## 🧪 Running Tests

```bash
# Unit tests only (no external dependencies)
./mvnw test

# With coverage report
./mvnw verify
```

---

## 🐳 Docker

```bash
# Build and run everything
docker-compose up --build

# App only (assumes pgvector is running)
docker build -t java-rag-pipeline .
docker run -p 8080:8080 \
  -e ANTHROPIC_API_KEY=your-key \
  -e OPENAI_API_KEY=your-key \
  -e DB_HOST=host.docker.internal \
  java-rag-pipeline
```

---

## 🤝 Contributing

PRs welcome! Please open an issue first if you're planning a significant change.

1. Fork the repo
2. Create your feature branch: `git checkout -b feature/your-feature`
3. Commit your changes: `git commit -m 'feat: add your feature'`
4. Push to the branch: `git push origin feature/your-feature`
5. Open a Pull Request

---

*Built by Java developers, for Java developers. The JVM is not going anywhere.*
