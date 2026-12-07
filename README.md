# Spring AI Constitution RAG

A Retrieval-Augmented Generation (RAG) application built with **Spring Boot 4** and **Spring AI 2** that answers questions about the **Indian Constitution**. The PDF is split into chunks, embedded locally, and stored in **PostgreSQL + pgvector**. Each question is matched against those chunks with semantic search, and **Claude Haiku** writes an answer grounded in the retrieved text.

## Tech Stack

| Layer | Technology |
|---|---|
| Framework | Spring Boot 4.2, Spring AI 2.1, Java 21 |
| LLM (chat) | Anthropic Claude Haiku (`claude-haiku-5-5`) |
| Embeddings | Spring AI Transformers, all-MiniLM-L6-v2 via ONNX (runs locally, 384 dimensions) |
| Vector store | PostgreSQL 16 + pgvector (HNSW index, cosine distance) |
| Document parsing | Spring AI PDF Document Reader (Apache PDFBox) |
| Database access | Spring JDBC / `JdbcClient` |
| Local infrastructure | Docker Compose, started automatically by Spring Boot |

## Architecture

```mermaid
flowchart TB
    subgraph Ingestion["1. Ingestion (runs once at startup)"]
        PDF["India_Constitution.pdf<br/>(classpath)"] --> Reader["PagePdfDocumentReader<br/>one Document per page"]
        Reader --> Splitter["TokenTextSplitter<br/>~300-token chunks"]
        Splitter --> Embed1["Transformers EmbeddingModel<br/>all-MiniLM-L6-v2 → 384-dim vector"]
        Embed1 --> Store[("PostgreSQL + pgvector<br/>vector_store table")]
    end

    subgraph Query["2. Question answering (per request)"]
        User["Client<br/>GET /?question=..."] --> Controller["ICSController"]
        Controller --> Embed2["Embed the question<br/>(same local model)"]
        Embed2 --> Search["Similarity search<br/>top 5 chunks, cosine distance"]
        Search --> Store
        Store --> Context["Relevant chunks"]
        Context --> Prompt["PromptTemplate<br/>question + retrieved chunks"]
        Prompt --> Claude["Anthropic Claude Haiku"]
        Claude --> Answer["Answer returned to client"]
    end
```

### Flow in detail

**Ingestion, at startup (`DataLoader`)**
1. Spring Boot starts the `pgvector/pgvector:pg16` container from `compose.yaml` and connects to it automatically.
2. Spring AI creates the `vector_store` table with an HNSW index (`initialize-schema: true`).
3. `DataLoader` uses `JdbcClient` to count the rows in `vector_store`. If the table already has data, ingestion is skipped, so restarts don't create duplicates.
4. Otherwise, the PDF is read one page at a time, split into ~300-token chunks, and each chunk is embedded by the local MiniLM model and saved to pgvector.

**Question answering, per request (`ICSController`)**
1. The client calls `GET /?question=...`.
2. The question is embedded with the same model, and pgvector returns the 5 most similar chunks.
3. The chunks and the question fill a prompt that tells Claude to answer only from the provided context and to say "I don't know" when unsure.
4. Claude Haiku generates the answer, which is returned as plain text.

### Why two AI models?
- **Embeddings (local MiniLM):** turn text into vectors for semantic search. It runs inside the JVM, so it costs nothing and needs no API key.
- **Chat (Claude Haiku):** reads the retrieved chunks and writes a natural-language answer. Anthropic doesn't offer an embeddings API, so a separate embedding model is required.

## Project Structure

```
src/main/java/Spring_rag/ics/
├── IcsApplication.java   # Spring Boot entry point
├── DataLoader.java       # PDF → chunks → embeddings → pgvector (startup)
└── ICSController.java    # REST endpoint: retrieve chunks + ask Claude
src/main/resources/
├── application.yaml      # Spring AI, pgvector and model configuration
├── India_Constitution.pdf
└── secrets.properties    # API key (git-ignored, create locally)
compose.yaml              # pgvector Postgres container
```

## Getting Started

### Prerequisites
- Java 21
- Docker Desktop (running)
- An Anthropic API key from [console.anthropic.com](https://console.anthropic.com) (starts with `sk-ant-api03-`)

### 1. Add your API key
Create `src/main/resources/secrets.properties` (it is git-ignored):
```properties
ANTHROPIC_API_KEY=sk-ant-api03-your-key
```

### 2. Run
```bash
./mvnw spring-boot:run        # macOS / Linux
mvnw.cmd spring-boot:run      # Windows
```
The first start downloads the embedding model (~90 MB) and embeds the whole PDF, so it takes a few minutes. Later starts skip ingestion.

### 3. Ask a question
```bash
curl "http://localhost:8080/?question=What%20does%20Article%2021%20guarantee"
```

## Configuration Highlights

```yaml
spring:
  ai:
    model:
      chat: anthropic          # Claude for answers
      embedding: transformers  # local MiniLM for vectors
    anthropic:
      chat:
        options:
          model: claude-haiku-5-5
    vectorstore:
      pgvector:
        initialize-schema: true
        index-type: HNSW
        distance-type: COSINE_DISTANCE
        dimensions: 384        # must match the embedding model
```

## Possible Improvements
- Use `ChatClient` with `QuestionAnswerAdvisor` to simplify the retrieval + prompt code
- Return source page numbers along with each answer
- Add a simple web UI and streaming responses
- Add conversation memory for follow-up questions
- Use Testcontainers for integration tests
