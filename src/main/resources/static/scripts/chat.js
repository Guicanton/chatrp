const form = document.querySelector("#chat-form");
const input = document.querySelector("#message");
const messages = document.querySelector("#messages");
const loader = document.querySelector("#loader");
const reindex = document.querySelector("#reindex");

const escapeHtml = (value) =>
    value
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#039;");

const renderMarkdown = (value) => {
    const escaped = escapeHtml(value);
    const blocks = escaped
        .replace(/^### (.*)$/gm, "<h3>$1</h3>")
        .replace(/^## (.*)$/gm, "<h2>$1</h2>")
        .replace(/`([^`]+)`/g, "<code>$1</code>")
        .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
        .split(/\n{2,}/)
        .map((block) => {
            if (block.startsWith("<h2>") || block.startsWith("<h3>")) {
                return block;
            }

            const lines = block.split("\n");
            const listItems = lines.filter((line) => /^- /.test(line) || /^> ?- /.test(line));
            if (listItems.length > 0 && listItems.length === lines.length) {
                return `<blockquote><ul>${listItems
                    .map((line) => `<li>${line.replace(/^> ?- /, "").replace(/^- /, "")}</li>`)
                    .join("")}</ul></blockquote>`;
            }

            if (/^>/.test(lines[0])) {
                return `<blockquote>${lines
                    .map((line) => line.replace(/^> ?/, ""))
                    .join("<br>")}</blockquote>`;
            }

            return `<p>${block.replaceAll("\n", "<br>")}</p>`;
        })
        .join("");

    return blocks
        .replace(/<blockquote>\s*<ul>/g, '<blockquote><ul class="quote-list">')
        .replace(/<blockquote>/g, '<blockquote class="quote-block">');
};

const appendMessage = (role, content) => {
    const emptyWelcome = messages.querySelector(".sentinel");
    if (messages.children.length === 1 && emptyWelcome?.textContent.includes("A vigilia comeca")) {
        messages.innerHTML = "";
    }

    const wrapper = document.createElement("div");
    wrapper.className = `message ${role}`;

    const markdown = document.createElement("div");
    markdown.className = "message-markdown";
    markdown.innerHTML = renderMarkdown(content);

    wrapper.appendChild(markdown);
    messages.appendChild(wrapper);
    messages.scrollTop = messages.scrollHeight;
};

const setLoading = (state) => {
    loader.classList.toggle("hidden", !state);
    input.disabled = state;
    form.querySelector("button").disabled = state;
};

form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const message = input.value.trim();
    if (!message) return;

    appendMessage("user", message);
    input.value = "";
    setLoading(true);

    try {
        const response = await fetch("/api/chat", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ message }),
        });
        const payload = await response.json();
        appendMessage("sentinel", payload.answer ?? "O Sentinela nao encontrou palavras.");
    } catch {
        appendMessage("sentinel", "A ponte ate o oraculo local falhou. Verifique se a aplicacao continua ativa.");
    } finally {
        setLoading(false);
        input.focus();
    }
});

reindex.addEventListener("click", async () => {
    reindex.disabled = true;
    try {
        const response = await fetch("/api/lore/reindex", { method: "POST" });
        const snapshot = await response.json();
        appendMessage("sentinel", `## Indice refeito\n\nLore carregada: **${snapshot.sources}** fontes e **${snapshot.chunks}** trechos.`);
    } catch {
        appendMessage("sentinel", "Nao consegui reindexar a lore agora.");
    } finally {
        reindex.disabled = false;
    }
});

document.querySelectorAll(".message-markdown").forEach((node) => {
    node.innerHTML = renderMarkdown(node.textContent);
});
