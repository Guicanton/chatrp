# The Sentry

Aplicacao Kotlin/Spring Boot para conversar com um LLM local no Ollama usando RAG em memoria sobre arquivos de lore RPG.

## Requisitos

- Java 25
- Ollama rodando em `http://localhost:11434`
- Modelo `qwen2.5:3b` disponivel no Ollama

## Rodando

```powershell
.\gradlew.bat bootRun
```

Acesse:

```text
http://localhost:8080/chat
```

## Lore

Coloque arquivos `.md` ou `.txt` na pasta `lore/`.

A aplicacao indexa a lore automaticamente na inicializacao. Na tela de chat, use o botao `reindex` para recarregar manualmente os arquivos sem reiniciar.

## Configuracao

As principais configuracoes ficam em `src/main/resources/application.yml`:

- `sentinel.ollama.base-url`
- `sentinel.ollama.model`
- `sentinel.lore.directory`
- `sentinel.lore.max-chunks`
- `sentinel.lore.chunk-size`
- `sentinel.lore.overlap`

## Testes

```powershell
.\gradlew.bat test
```
