# ChatRP

Aplicacao Kotlin/Spring Boot para jogar uma conversa RPG com NPC controlado por IA.

Release 1.0 segue tres telas:

1. Character Creation
2. NPC Selection
3. Conversation

Kotlin executa as regras. Markdown define o mundo. O LLM narra a cena.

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
http://localhost:8080/
```

## Lore

Coloque arquivos Markdown com front matter na pasta `lore/`.

Lore e indexada durante o build Gradle. Em runtime, a aplicacao carrega o indice gerado em `build/generated-resources/lore/generated/lore-index.json`.

Ao alterar Markdown em `lore/`, rode o build novamente.

## Configuracao

As principais configuracoes ficam em `src/main/resources/application.yml`:

- `sentinel.ollama.base-url`
- `sentinel.ollama.model`
- `sentinel.lore.max-chunks`

## Ranking local de aventureiros

As jornadas encerradas são gravadas em `data/best-adventurers.json` e
`data/recent-adventurers.json`. A atualização dos dois arquivos é serializada
por um lock em memória e cada arquivo é substituído atomicamente sempre que o
sistema de arquivos oferece suporte.

Essa solução foi desenhada para **uma única instância** da aplicação. Para
execução com múltiplas instâncias, o repositório deve ser substituído por banco
de dados, Redis ou storage compartilhado com coordenação distribuída.

## Testes

```powershell
.\gradlew.bat test
```
