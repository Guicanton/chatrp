const sessionKey = "sentinel.sessionId";

const $ = (selector) => document.querySelector(selector);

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
        .replace(/\*([^*]+)\*/g, "<em>$1</em>")
        .split(/\n{2,}/)
        .map((block) => {
            if (block.startsWith("<h2>") || block.startsWith("<h3>")) return block;

            const lines = block.split("\n");
            const listItems = lines.filter((line) => /^- /.test(line));
            if (listItems.length > 0 && listItems.length === lines.length) {
                return `<ul>${listItems.map((line) => `<li>${line.replace(/^- /, "")}</li>`).join("")}</ul>`;
            }

            if (/^>/.test(lines[0])) {
                return `<blockquote>${lines.map((line) => line.replace(/^> ?/, "")).join("<br>")}</blockquote>`;
            }

            return `<p>${block.replaceAll("\n", "<br>")}</p>`;
        })
        .join("");

    return blocks;
};

const setupCharacterCreation = () => {
    const form = $("#character-form");
    if (!form) return;

    const fields = ["attack", "defense", "agility", "wisdom"].map((id) => $(`#${id}`));
    const name = $("#character-name");
    const remaining = $("#remaining-points");
    const message = $("#creation-message");
    const button = $("#start-session");

    const update = () => {
        const total = fields.reduce((sum, field) => sum + Number(field.value || 0), 0);
        const left = Math.max(10 - total, 0);
        remaining.textContent = String(left);
        button.disabled = total !== 10 || !name.value.trim();
        message.textContent = total === 10 ? "A jornada pode comecar." : "Distribua exatamente 10 pontos.";
        message.classList.toggle("ready", total === 10);
    };

    [...fields, name].forEach((field) => field.addEventListener("input", update));
    update();

    form.addEventListener("submit", async (event) => {
        event.preventDefault();
        if (button.disabled) return;

        button.disabled = true;
        const payload = {
            name: name.value.trim(),
            attack: Number($("#attack").value || 0),
            defense: Number($("#defense").value || 0),
            agility: Number($("#agility").value || 0),
            wisdom: Number($("#wisdom").value || 0),
        };

        try {
            const response = await fetch("/api/session", {
                method: "POST",
                headers: { "Content-Type": "application/json" },
                body: JSON.stringify(payload),
            });
            if (!response.ok) throw new Error("session failed");
            const created = await response.json();
            sessionStorage.setItem(sessionKey, created.sessionId);
            window.location.href = "/npcs";
        } catch {
            message.textContent = "A linha do tempo nao se firmou. Revise seus atributos.";
            button.disabled = false;
        }
    });
};

const setupNpcSelection = () => {
    const cards = document.querySelectorAll(".npc-card");
    if (cards.length === 0) return;

    cards.forEach((card) => {
        card.addEventListener("click", async (event) => {
            const sessionId = sessionStorage.getItem(sessionKey);
            if (!sessionId) {
                event.preventDefault();
                window.location.href = "/";
                return;
            }

            event.preventDefault();
            const npcId = card.dataset.npcId;
            await fetch(`/api/session/${sessionId}/npc/${npcId}/select`, { method: "POST" });
            window.location.href = card.href;
        });
    });
};

const appendMessage = (role, content) => {
    const messages = $("#messages");
    if (!messages) return;

    const wrapper = document.createElement("div");
    wrapper.className = `message ${role}`;

    const markdown = document.createElement("div");
    markdown.className = "message-markdown";
    markdown.innerHTML = renderMarkdown(content);

    wrapper.appendChild(markdown);
    messages.appendChild(wrapper);
    messages.scrollTop = messages.scrollHeight;
};

const appendCombatSummary = (summary) => {
    const messages = $("#messages");
    if (!messages || !summary) return;

    const wrapper = document.createElement("div");
    wrapper.className = "message sentinel combat-message";

    const status = summary.playerDied
        ? "Derrota"
        : summary.npcDied
            ? "Vitória"
            : "Troca de golpes";

    wrapper.innerHTML = `
        <div class="combat-card">
            <div class="combat-card-header">
                <span class="eyebrow">Resultado do combate</span>
                <strong>${status}</strong>
            </div>
            <div class="combat-grid">
                <div class="combat-stat damage-dealt">
                    <span>Dano causado</span>
                    <strong>${summary.playerAttackDodged ? "Esquivado" : summary.damageDealt}</strong>
                </div>
                <div class="combat-stat damage-taken">
                    <span>Dano sofrido</span>
                    <strong>${summary.npcCounterattackDodged ? "Esquivado" : summary.damageTaken}</strong>
                </div>
                <div class="combat-stat">
                    <span>Vida inimiga</span>
                    <strong>${summary.npcLife}</strong>
                </div>
                <div class="combat-stat">
                    <span>Sua vida</span>
                    <strong>${summary.playerLife}</strong>
                </div>
            </div>
        </div>
    `;

    messages.appendChild(wrapper);
    messages.scrollTop = messages.scrollHeight;
};

const appendTheftSuccessCard = (summary, narration) => {
    const messages = $("#messages");
    if (!messages || !summary?.stolenItem) return;

    const item = summary.stolenItem;
    const wrapper = document.createElement("div");
    wrapper.className = "message sentinel loot-message";
    wrapper.innerHTML = `
        <div class="loot-card rarity-${item.rarity.toLowerCase()}">
            <span class="eyebrow">Item saqueado</span>
            <h2>${escapeHtml(item.name)}</h2>
            <p>${escapeHtml(item.description)}</p>
            <strong>${escapeHtml(item.rarity)} · ${escapeHtml(item.category)}</strong>
            <div class="loot-card-note">${renderMarkdown(narration ?? "*O NPC nao percebeu o saque.*")}</div>
        </div>
    `;

    messages.appendChild(wrapper);
    messages.scrollTop = messages.scrollHeight;
};

const appendTheftSummary = (summary) => {
    const messages = $("#messages");
    if (!messages || !summary) return;

    const wrapper = document.createElement("div");
    wrapper.className = "message sentinel combat-message theft-result-message";
    const status = summary.playerDied
        ? "Derrota"
        : summary.success
            ? "Item saqueado"
            : "Saque frustrado";
    const itemName = summary.stolenItem?.name ?? "Nenhum";
    const slot = summary.slot ?? "Desconhecido";

    wrapper.innerHTML = `
        <div class="combat-card">
            <div class="combat-card-header">
                <span class="eyebrow">Resultado do furto</span>
                <strong>${status}</strong>
            </div>
            <div class="combat-grid">
                <div class="combat-stat damage-dealt">
                    <span>Resultado</span>
                    <strong>${summary.success ? "Sucesso" : "Falhou"}</strong>
                </div>
                <div class="combat-stat">
                    <span>Slot</span>
                    <strong>${escapeHtml(slot)}</strong>
                </div>
                <div class="combat-stat damage-taken">
                    <span>Dano sofrido</span>
                    <strong>${summary.damageTaken}</strong>
                </div>
                <div class="combat-stat">
                    <span>Sua vida</span>
                    <strong>${summary.playerLife}</strong>
                </div>
                <div class="combat-stat">
                    <span>Item</span>
                    <strong>${escapeHtml(itemName)}</strong>
                </div>
            </div>
        </div>
    `;

    messages.appendChild(wrapper);
    messages.scrollTop = messages.scrollHeight;
};

const renderEquipmentItem = (entry, owner) => {
    const slot = entry.slot;
    const item = entry.item;
    if (!item) {
        return `
            <article class="equipment-card empty">
                <span>${slot}</span>
                <strong>Vazio</strong>
                <p>Nenhum item equipado.</p>
            </article>
        `;
    }

    const bonuses = owner === "player"
        ? `<p class="equipment-bonus">Ataque +${item.attackBonus ?? 0} · Defesa +${item.defenseBonus ?? 0}</p>`
        : "";
    const action = owner === "npc"
        ? `<button type="button" class="steal-button" data-slot="${slot}">Saquear</button>`
        : "";

    return `
        <article class="equipment-card rarity-${item.rarity.toLowerCase()}">
            <span>${slot} · ${item.category}</span>
            <strong>${escapeHtml(item.name)}</strong>
            <p>${escapeHtml(item.description)}</p>
            <small>${escapeHtml(item.rarity)}</small>
            ${bonuses}
            ${action}
        </article>
    `;
};

const renderEquipmentPanel = (selector, entries, owner) => {
    const panel = $(selector);
    if (!panel) return;

    panel.innerHTML = entries.map((entry) => renderEquipmentItem(entry, owner)).join("");
};

const renderPlayerStatus = (status) => {
    const panel = $("#player-status");
    if (!panel || !status) return;

    const maxLife = 20;
    const currentLife = Math.max(0, Math.min(status.life, maxLife));
    const lifePercent = (currentLife / maxLife) * 100;

    panel.innerHTML = `
        <span class="eyebrow">Seu estado</span>
        <div class="status-life">
            <div class="status-life-label">
                <span>Vida</span>
                <strong>${currentLife} / 20</strong>
            </div>
            <div class="life-bar" aria-label="Vida ${currentLife} de ${maxLife}">
                <div class="life-bar-fill" style="width: ${lifePercent}%"></div>
            </div>
        </div>
        <div class="status-list">
            <div><span>Ataque</span><strong>${status.attack}</strong></div>
            <div><span>Defesa</span><strong>${status.defense}</strong></div>
            <div><span>Agilidade</span><strong>${status.agility}</strong></div>
            <div><span>Sabedoria</span><strong>${status.wisdom}</strong></div>
        </div>
    `;
};

const loadEquipmentPanel = async (npcId) => {
    const sessionId = sessionStorage.getItem(sessionKey);
    if (!sessionId) return;

    try {
        const response = await fetch(`/api/session/${sessionId}/npc/${npcId}/equipment`);
        if (!response.ok) return;
        const body = await response.json();

        renderEquipmentPanel("#npc-equipment", body.npc ?? [], "npc");
        renderEquipmentPanel("#player-equipment", body.player ?? [], "player");
        renderPlayerStatus(body.playerStatus);
    } catch {
        renderEquipmentPanel("#npc-equipment", [], "npc");
        renderEquipmentPanel("#player-equipment", [], "player");
    }
};

const loadConversationHistory = async (npcId) => {
    const sessionId = sessionStorage.getItem(sessionKey);
    const messages = $("#messages");
    if (!sessionId || !messages) return;

    try {
        const response = await fetch(`/api/session/${sessionId}/npc/${npcId}/history`);
        if (!response.ok) return;

        const body = await response.json();
        const history = body.messages ?? [];
        if (history.length === 0) return;

        messages.innerHTML = "";
        history.forEach((message) => appendMessage(message.role, message.content));
    } catch {
        // The greeting remains visible if history cannot be restored.
    }
};

const showDeathPanel = () => {
    const panel = $("#death-panel");
    if (!panel) return;

    panel.classList.remove("hidden");
    panel.scrollIntoView({ behavior: "smooth", block: "end" });
    $("#restart-session")?.focus();
};

const setLoading = (state) => {
    const loader = $("#loader");
    if (loader) loader.classList.toggle("hidden", !state);
    document.querySelectorAll("form button, form input").forEach((node) => {
        node.disabled = state;
    });
};

const sendConversationAction = async (npcId, endpoint, payload) => {
    const sessionId = sessionStorage.getItem(sessionKey);
    if (!sessionId) {
        window.location.href = "/";
        return;
    }

    setLoading(true);
    try {
        const response = await fetch(`/api/session/${sessionId}/npc/${npcId}/${endpoint}`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload),
        });
        if (!response.ok) throw new Error("conversation failed");
        const body = await response.json();
        appendCombatSummary(body.combatSummary);
        appendMessage("sentinel", body.answer ?? "*Silencio.*");
        if (body.sessionEnded) {
            sessionStorage.removeItem(sessionKey);
            if (body.combatSummary?.playerDied) {
                showDeathPanel();
            } else {
                appendMessage("sentinel", "*A linha do tempo se desfaz. Um novo inicio aguarda.*");
            }
        }
        await loadEquipmentPanel(npcId);
    } catch {
        appendMessage("sentinel", "*A voz se perde por um instante.*");
    } finally {
        setLoading(false);
        $("#message")?.focus();
    }
};

const sendStealAction = async (npcId, slot) => {
    const sessionId = sessionStorage.getItem(sessionKey);
    if (!sessionId) {
        window.location.href = "/";
        return;
    }

    setLoading(true);
    try {
        const response = await fetch(`/api/session/${sessionId}/npc/${npcId}/steal`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ slot }),
        });
        if (!response.ok) throw new Error("steal failed");
        const body = await response.json();

        if (body.theftSummary?.success) {
            appendTheftSummary(body.theftSummary);
            appendTheftSuccessCard(body.theftSummary, body.answer);
        } else {
            appendTheftSummary(body.theftSummary);
            appendMessage("sentinel", body.answer ?? "*O saque falha.*");
        }
        if (body.equipment) {
            renderEquipmentPanel("#npc-equipment", body.equipment.npc ?? [], "npc");
            renderEquipmentPanel("#player-equipment", body.equipment.player ?? [], "player");
            renderPlayerStatus(body.equipment.playerStatus);
        } else {
            await loadEquipmentPanel(npcId);
        }
        if (body.sessionEnded && body.theftSummary?.playerDied) {
            sessionStorage.removeItem(sessionKey);
            showDeathPanel();
        }
    } catch {
        appendMessage("sentinel", "*Seus dedos hesitam antes do saque.*");
    } finally {
        setLoading(false);
        $("#message")?.focus();
    }
};

const setupConversation = () => {
    const shell = $("#conversation");
    if (!shell) return;

    const npcId = shell.dataset.npcId;
    const chatForm = $("#chat-form");
    const input = $("#message");
    const talkMode = $("#talk-mode");
    const attackMode = $("#attack-mode");
    if (!chatForm || !input) return;

    const talkPlaceholder = input.placeholder;
    let mode = "talk";

    const setMode = (nextMode) => {
        mode = nextMode;
        input.placeholder = mode === "attack"
            ? "Ataque: golpe de espada, fogo, punho..."
            : talkPlaceholder;
        talkMode?.classList.toggle("active", mode === "talk");
        attackMode?.classList.toggle("active", mode === "attack");
    };

    talkMode?.addEventListener("click", () => setMode("talk"));
    attackMode?.addEventListener("click", () => setMode("attack"));
    $("#npc-equipment")?.addEventListener("click", async (event) => {
        const button = event.target?.closest?.(".steal-button");
        if (!button) return;

        await sendStealAction(npcId, button.dataset.slot);
    });

    chatForm.addEventListener("submit", async (event) => {
        event.preventDefault();
        const message = input.value.trim();
        if (!message) return;

        const isAttack = mode === "attack";
        appendMessage("user", isAttack ? `**Ataque:** ${message}` : message);
        input.value = "";
        await sendConversationAction(
            npcId,
            isAttack ? "attack" : "talk",
            isAttack ? { flavor: message } : { message },
        );
    });

    document.querySelectorAll(".message-markdown").forEach((node) => {
        node.innerHTML = renderMarkdown(node.textContent);
    });

    setMode(mode);
    loadConversationHistory(npcId);
    loadEquipmentPanel(npcId);

    $("#restart-session")?.addEventListener("click", () => {
        sessionStorage.removeItem(sessionKey);
        window.location.href = "/";
    });
};

setupCharacterCreation();
setupNpcSelection();
setupConversation();
