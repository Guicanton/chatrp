# Padrao de avatares dos NPCs

Os avatares dos NPCs devem ser imagens quadradas, preferencialmente `1024x1024`.

Regras praticas:

- Salvar o arquivo em `src/main/resources/static/images/npcs/`.
- Referenciar no profile markdown do NPC com `avatar: /images/npcs/nome-do-npc-avatar.png`.
- Usar `png`, `webp` ou `jpg`.
- Manter o personagem centralizado, em busto ou meio corpo.
- Usar fundo escuro, transparente ou pouco detalhado.
- Evitar texto, molduras internas e elementos cortados nas bordas.

A interface recorta o avatar em `1:1` com foco no topo central. Isso mantem o mesmo padrao visual no submapa e na tela de conversa.
