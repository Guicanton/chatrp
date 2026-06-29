# The Sentry Design

## Goal

Build a Kotlin application that talks to a local Ollama model and uses local RPG lore files as retrieval context for a chat experience.

## Scope

The first version is intentionally small:

- Kotlin application on Java 25.
- Spring Boot 4.x backend.
- LangChain4j for the AI/Ollama integration layer.
- Local in-memory RAG built from `.md` and `.txt` files.
- Lore is loaded automatically on startup.
- Lore can be reindexed manually.
- Chat history stays in memory only.
- The UI shows only the final conversation, not retrieved chunks.
- The UI has a medieval RPG plus markdown/code aesthetic with honey yellow and light brown tones.

## Architecture

The app is a single Spring Boot project. It owns the web UI, API endpoints, lore indexing, retrieval, prompt composition, and Ollama chat call.

The backend is split into focused units:

- `LoreFileReader` reads supported lore files from a configured directory.
- `LoreChunker` turns files into searchable chunks.
- `InMemoryLoreStore` stores chunks and performs simple lexical scoring.
- `LoreIndexService` loads and reindexes lore.
- `OllamaGateway` calls the local Ollama model through LangChain4j's Ollama chat model.
- `SentinelChatService` combines user input, retrieved lore context, and the sentinel system prompt.
- `ChatController` exposes the chat page and HTTP actions.

This keeps the current storage in memory while leaving the retrieval boundary replaceable by a vector database later.

## Data Flow

1. Application starts.
2. `LoreIndexService` scans `lore/` for `.md` and `.txt`.
3. Files are parsed into `LoreDocument` values.
4. Documents are split into `LoreChunk` values.
5. Chunks are stored in `InMemoryLoreStore`.
6. User sends a chat message from `/chat`.
7. `SentinelChatService` retrieves relevant chunks.
8. It builds a prompt with sentinel persona, lore context, and the user message.
9. `OllamaGateway` sends the prompt to Ollama model `qwen2.5:3b`.
10. UI appends only the final answer.

## UI

The first screen is the chat itself. It uses warm medieval colors, code-like framing, monospace accents, and markdown-rendered assistant answers.

While a response is pending, the page shows an animated ASCII sword/markdown loader. The loader is visual only and does not expose retrieval internals.

## Error Handling

If Ollama is unavailable, the chat returns a friendly error message in the conversation area. If lore files are missing, the app still runs with an empty index and the UI can reindex after files are added.

## Testing

Unit tests cover:

- file extension filtering for `.md` and `.txt`;
- text normalization and token parsing extension functions;
- chunking behavior;
- in-memory retrieval ranking;
- prompt composition with lore context.

Controller and full Ollama integration can be manually verified once Ollama is running locally.
