# The Sentry Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a Kotlin/Spring Boot 4 app that chats with local Ollama and enriches answers with in-memory lore RAG from `.md` and `.txt` files.

**Architecture:** The app is a single Spring Boot service with server-rendered chat UI. Lore indexing is isolated behind focused services so the in-memory store can later be replaced by a vector database.

**Tech Stack:** Kotlin 2.4.0, Java 25, Spring Boot 4.1.0, LangChain4j Ollama 1.17.0, Gradle Kotlin DSL, JUnit 5.

---

## File Structure

- `settings.gradle.kts`: Gradle project identity.
- `build.gradle.kts`: plugins, Java toolchain, and dependencies.
- `src/main/kotlin/br/com/sentinel/SentinelApplication.kt`: Spring Boot entry point.
- `src/main/kotlin/br/com/sentinel/lore/LoreModels.kt`: lore and retrieval data classes.
- `src/main/kotlin/br/com/sentinel/lore/TextParsingExtensions.kt`: parsing and normalization extension functions.
- `src/main/kotlin/br/com/sentinel/lore/LoreFileReader.kt`: reads `.md` and `.txt` lore files.
- `src/main/kotlin/br/com/sentinel/lore/LoreChunker.kt`: chunks lore into retrieval units.
- `src/main/kotlin/br/com/sentinel/lore/InMemoryLoreStore.kt`: stores and scores chunks.
- `src/main/kotlin/br/com/sentinel/lore/LoreIndexService.kt`: startup load and manual reindex.
- `src/main/kotlin/br/com/sentinel/ai/OllamaGateway.kt`: LangChain4j Ollama adapter.
- `src/main/kotlin/br/com/sentinel/chat/ChatModels.kt`: chat request/response data classes.
- `src/main/kotlin/br/com/sentinel/chat/SentinelPromptBuilder.kt`: prompt assembly.
- `src/main/kotlin/br/com/sentinel/chat/SentinelChatService.kt`: chat orchestration.
- `src/main/kotlin/br/com/sentinel/web/ChatController.kt`: web endpoints.
- `src/main/resources/application.yml`: app configuration.
- `src/main/resources/templates/chat.html`: chat view.
- `src/main/resources/static/styles/sentinel.css`: RPG/markdown styling.
- `src/main/resources/static/scripts/chat.js`: chat interaction and loader.
- `lore/sentinel-gate.md`: starter lore.
- `src/test/kotlin/br/com/sentinel/lore/*Test.kt`: lore unit tests.
- `src/test/kotlin/br/com/sentinel/chat/*Test.kt`: prompt/chat unit tests.

## Tasks

### Task 1: Project Skeleton

- [ ] Create Gradle project files.
- [ ] Add Spring Boot application entry point.
- [ ] Add baseline configuration for Ollama and lore directory.
- [ ] Verify Gradle can resolve dependencies.

### Task 2: Lore Parsing And Loading

- [ ] Write tests for supported file filtering and text tokenization.
- [ ] Implement `LoreFileReader` and parsing extension functions.
- [ ] Verify tests pass.

### Task 3: In-Memory Retrieval

- [ ] Write tests for chunking and lexical ranking.
- [ ] Implement `LoreChunker` and `InMemoryLoreStore`.
- [ ] Verify tests pass.

### Task 4: Index Lifecycle

- [ ] Write tests for index replacement on reindex.
- [ ] Implement `LoreIndexService` startup loading and manual reindex.
- [ ] Verify tests pass.

### Task 5: Chat Orchestration

- [ ] Write tests for prompt composition with retrieved lore.
- [ ] Implement prompt builder, Ollama gateway interface, and chat service.
- [ ] Verify tests pass.

### Task 6: Web Chat UI

- [ ] Add controller endpoints for `/`, `/chat`, `/api/chat`, and `/api/lore/reindex`.
- [ ] Add server-rendered chat template.
- [ ] Add CSS and JavaScript for RPG/markdown chat and animated ASCII sword loader.
- [ ] Verify app builds.

### Task 7: Final Verification

- [ ] Run the full test suite.
- [ ] Run a full build.
- [ ] Start the app if the local Java/Gradle environment supports it.
- [ ] Report exact verification evidence and any local environment gaps.
