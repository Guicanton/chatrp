const sessionKey = "sentinel.sessionId";
const soundtrackMuteKey = "sentinel.soundtrackMuted";

const $ = (selector) => document.querySelector(selector);

const SessionStore = {
    get: () => localStorage.getItem(sessionKey),
    set: (sessionId) => localStorage.setItem(sessionKey, sessionId),
    clear: () => localStorage.removeItem(sessionKey),
    requireOrRedirect: () => {
        const sessionId = localStorage.getItem(sessionKey);
        if (!sessionId) {
            window.location.href = "/";
            return null;
        }
        return sessionId;
    },
};

const SoundtrackController = {
    audio: null,
    button: null,
    fadeTimer: null,
    targetVolume: 0.24,
    timelineEndVolumeMultiplier: 1.15,
    muted: localStorage.getItem(soundtrackMuteKey) === "true",

    init: () => {
        const shell = document.querySelector("[data-soundtrack-src]");
        SoundtrackController.button = $("#soundtrack-toggle");
        const source = shell?.dataset.soundtrackSrc;

        if (!source) {
            SoundtrackController.button?.classList.add("hidden");
            return;
        }

        SoundtrackController.audio = new Audio(source);
        SoundtrackController.audio.loop = true;
        SoundtrackController.audio.preload = "auto";
        SoundtrackController.audio.volume = 0;
        SoundtrackController.audio.muted = SoundtrackController.muted;
        SoundtrackController.updateButton();

        SoundtrackController.button?.addEventListener("click", SoundtrackController.toggleMute);

        if (!SoundtrackController.muted) {
            SoundtrackController.playFromStart();
        }
    },

    playFromStart: async () => {
        const audio = SoundtrackController.audio;
        if (!audio || SoundtrackController.muted) return;

        SoundtrackController.clearFade();
        audio.currentTime = 0;
        audio.volume = 0;

        try {
            await audio.play();
            SoundtrackController.fadeTo(SoundtrackController.targetVolume, 900);
        } catch {
            SoundtrackController.waitForUserGesture();
        }
    },

    waitForUserGesture: () => {
        const resume = () => {
            if (!SoundtrackController.muted) {
                SoundtrackController.playFromStart();
            }
        };

        document.addEventListener("pointerdown", resume, { once: true });
        document.addEventListener("keydown", resume, { once: true });
    },

    toggleMute: () => {
        SoundtrackController.muted = !SoundtrackController.muted;
        localStorage.setItem(soundtrackMuteKey, String(SoundtrackController.muted));
        SoundtrackController.updateButton();

        if (SoundtrackController.muted) {
            SoundtrackController.fadeOut(420);
            return;
        }

        const audio = SoundtrackController.audio;
        if (!audio) return;

        audio.muted = false;
        if (audio.paused) {
            SoundtrackController.playFromStart();
        } else {
            SoundtrackController.fadeTo(SoundtrackController.targetVolume, 420);
        }
    },

    fadeOut: (duration = 700) => {
        const audio = SoundtrackController.audio;
        if (!audio) return;

        SoundtrackController.fadeTo(0, duration, () => {
            audio.pause();
            audio.muted = SoundtrackController.muted;
        });
    },

    raiseForTimelineEnd: async () => {
        const audio = SoundtrackController.audio;
        if (!audio || SoundtrackController.muted) return;

        audio.muted = false;

        if (audio.paused) {
            try {
                await audio.play();
            } catch {
                return;
            }
        }

        SoundtrackController.fadeTo(
            Math.min(1, SoundtrackController.targetVolume * SoundtrackController.timelineEndVolumeMultiplier),
            1400,
        );
    },

    fadeTo: (volume, duration, afterFade) => {
        const audio = SoundtrackController.audio;
        if (!audio) return;

        SoundtrackController.clearFade();
        const startVolume = audio.volume;
        const startedAt = performance.now();

        const tick = () => {
            const progress = Math.min((performance.now() - startedAt) / duration, 1);
            audio.volume = startVolume + (volume - startVolume) * progress;

            if (progress < 1) {
                SoundtrackController.fadeTimer = window.requestAnimationFrame(tick);
                return;
            }

            SoundtrackController.fadeTimer = null;
            afterFade?.();
        };

        tick();
    },

    clearFade: () => {
        if (SoundtrackController.fadeTimer) {
            window.cancelAnimationFrame(SoundtrackController.fadeTimer);
            SoundtrackController.fadeTimer = null;
        }
    },

    updateButton: () => {
        const button = SoundtrackController.button;
        if (!button) return;

        button.classList.toggle("is-muted", SoundtrackController.muted);
        button.setAttribute("aria-pressed", String(SoundtrackController.muted));
        button.setAttribute(
            "aria-label",
            SoundtrackController.muted ? "Ativar trilha sonora" : "Silenciar trilha sonora",
        );
        button.setAttribute(
            "title",
            SoundtrackController.muted ? "Ativar trilha sonora" : "Silenciar trilha sonora",
        );
        button.textContent = SoundtrackController.muted ? "Mudo" : "Som";
    },
};

const escapeHtml = (value) =>
    String(value ?? "")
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

const ApiClient = {
    createSession: (payload) =>
        postJson("/api/session", payload),

    selectNpc: (sessionId, npcId) =>
        fetch(`/api/session/${sessionId}/npc/${npcId}/select`, { method: "POST" }),

    beginMonsterEncounter: (sessionId, npcId) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/encounter`, {}),

    loadHistory: (sessionId, npcId) =>
        getJson(`/api/session/${sessionId}/npc/${npcId}/history`),

    loadEquipment: (sessionId, npcId) =>
        getJson(`/api/session/${sessionId}/npc/${npcId}/equipment`),

    loadJourneySummary: (sessionId) =>
        getJson(`/api/session/${sessionId}/journey-summary`),

    sendConversationAction: (sessionId, npcId, endpoint, payload) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/${endpoint}`, payload),

    steal: (sessionId, npcId, slot, message = "", confirmed = false) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/steal`, { slot, message, confirmed }),

    claimLoot: (sessionId, npcId, slot, confirmed = false) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/loot`, { slot, confirmed }),

    equipInventoryItem: (sessionId, itemId) =>
        postJson(`/api/session/${sessionId}/inventory/equip`, { itemId }),

    consumeInventoryItem: async (sessionId, itemId) => {
        const response = await fetch(`/api/session/${sessionId}/inventory/items/${itemId}/consume`, {
            method: "POST",
        });
        const body = await response.json();
        if (!response.ok && !body.message) throw new Error("O item não pôde ser consumido.");
        return body;
    },

    increaseAttribute: (sessionId, npcId, attribute) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/player/attribute`, { attribute }),

    increaseProfileAttribute: (sessionId, attribute) =>
        postJson(`/api/session/${sessionId}/player/attribute`, { attribute }),

    offerTrade: (sessionId, npcId, itemId, source) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/trade/offer`, { itemId, source }),

    offerPurchase: (sessionId, npcId, itemId) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/trade/purchase/offer`, { itemId }),

    acceptTrade: (sessionId, npcId) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/trade/accept`, {}),

    declineTrade: (sessionId, npcId) =>
        postJson(`/api/session/${sessionId}/npc/${npcId}/trade/decline`, {}),

    loadHouse: (sessionId, houseId) =>
        getJson(`/api/session/${sessionId}/houses/${houseId}`),

    loadHouseInterior: (sessionId, houseId) =>
        houseRequest(`/api/session/${sessionId}/houses/${houseId}/interior`),

    purchaseHouse: (sessionId, houseId) =>
        houseRequest(`/api/session/${sessionId}/houses/${houseId}/purchase`, { method: "POST" }),

    upgradeHouse: (sessionId, houseId, targetStage) =>
        houseRequest(`/api/session/${sessionId}/houses/${houseId}/upgrade`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ targetStage }),
        }),

    loadChest: (sessionId, chestId) =>
        getJson(`/api/session/${sessionId}/chests/${chestId}`),

    openChest: (sessionId, chestId) =>
        chestRequest(`/api/session/${sessionId}/chests/${chestId}/open`, { method: "POST" }),

    attemptRandomEncounter: (sessionId, regionSlug, source) =>
        postJson(`/api/session/${sessionId}/regions/${regionSlug}/encounters/attempt`, { source }),

    loadActiveRandomEncounter: (sessionId) =>
        getJson(`/api/session/${sessionId}/encounters/active`),

    actInRandomEncounter: (sessionId, action) =>
        postJson(`/api/session/${sessionId}/encounters/action`, { action }),

    resolveRandomEncounterLoot: (sessionId, choice) =>
        postJson(`/api/session/${sessionId}/encounters/loot`, { choice }),

    bestAdventurers: () =>
        getJson("/api/adventurers/best"),

    recentAdventurers: () =>
        getJson("/api/adventurers/recent"),
};

const getJson = async (url) => {
    const response = await fetch(url);
    if (!response.ok) throw new Error(`GET failed: ${url}`);
    return response.json();
};

const houseRequest = async (url, options = {}) => {
    const response = await fetch(url, options);
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
        const error = new Error(body.message || "A operação da casa não pôde ser concluída.");
        error.payload = body;
        throw error;
    }
    return body;
};

const chestRequest = async (url, options = {}) => {
    const response = await fetch(url, options);
    const body = await response.json().catch(() => ({}));
    if (!response.ok) {
        const error = new Error(body.message || "O baú não pôde ser aberto.");
        error.payload = body;
        throw error;
    }
    return body;
};

const updateProfileAttributeAlert = (points) => {
    const trigger = $("#player-profile-trigger");
    if (!trigger) return;

    const availablePoints = Math.max(0, Number(points ?? 0));
    const hasPoints = availablePoints > 0;
    const alert = trigger.querySelector(".profile-nav-alert");
    trigger.classList.toggle("has-pending-attributes", hasPoints);
    trigger.setAttribute(
        "aria-label",
        hasPoints
            ? `Info, ${availablePoints} ${availablePoints === 1 ? "ponto de atributo disponível" : "pontos de atributo disponíveis"}`
            : "Abrir informações do viajante",
    );
    if (alert) alert.hidden = !hasPoints;
};

const setupPlayerProfile = () => {
    const tabs = $(".sentry-tabs");
    if (!tabs || $("#player-profile-trigger")) return;
    tabs.querySelectorAll("span").forEach((node) => node.remove());
    const trigger = document.createElement("button");
    trigger.id = "player-profile-trigger";
    trigger.className = "profile-nav-button";
    trigger.type = "button";
    trigger.setAttribute("aria-label", "Abrir informações do viajante");
    trigger.innerHTML = `Info <span class="profile-nav-alert" aria-hidden="true" hidden>!</span>`;
    trigger.addEventListener("click", async () => {
        const id = SessionStore.get();
        if (!id) return;
        let profile = await getJson(`/api/session/${id}/profile`);
        const items = Object.fromEntries(profile.equipment.map((entry) => [entry.slot, entry.item]));
        const profileEquipmentBonuses = (equipment) => {
            const bonuses = [
                {
                    key: "attack",
                    icon: "⚔",
                    shortLabel: "ATQ",
                    fullLabel: "Ataque",
                    value: Number(equipment.attackBonus ?? 0),
                },
                {
                    key: "defense",
                    icon: "◆",
                    shortLabel: "DEF",
                    fullLabel: "Defesa",
                    value: Number(equipment.defenseBonus ?? 0),
                },
                {
                    key: "agility",
                    icon: "↗",
                    shortLabel: "AGI",
                    fullLabel: "Agilidade",
                    value: Number(equipment.agilityBonus ?? 0),
                },
            ].filter((bonus) => bonus.value > 0);

            if (bonuses.length === 0) {
                return {
                    label: "Sem bônus de atributo",
                    markup: `<span class="profile-item-no-bonus">Sem bônus de atributo</span>`,
                };
            }

            return {
                label: bonuses.map((bonus) => `mais ${bonus.value} de ${bonus.fullLabel}`).join(", "),
                markup: bonuses.map((bonus) => `
                    <span class="profile-item-bonus is-${bonus.key}">
                        <span aria-hidden="true">${bonus.icon}</span>
                        <strong>+${bonus.value} ${bonus.shortLabel}</strong>
                    </span>
                `).join(""),
            };
        };
        const item = (slot, label) => {
            const equipment = items[slot];
            const modifier = `profile-${slot.toLowerCase()}`;
            const emptySlotMark = {
                HELMET: "◉",
                HAND_WEAPON: "⚔",
                ARMOR: "◇",
                SHIELD: "◆",
                LEGS: "Ⅱ",
            }[slot] ?? "✦";

            if (!equipment) {
                return `
                    <article class="profile-item ${modifier} empty" aria-label="${label}: slot vazio">
                        <header class="profile-item-header">
                            <span>${label}</span>
                        </header>
                        <div class="profile-item-empty-mark" aria-hidden="true"><span>${emptySlotMark}</span></div>
                        <strong class="profile-item-name">Slot vazio</strong>
                        <span class="profile-item-no-bonus">Sem equipamento</span>
                    </article>
                `;
            }

            const bonuses = profileEquipmentBonuses(equipment);
            const rarity = String(equipment.rarity ?? "COMMON").toLowerCase();
            const rarityLabel = {
                common: "Comum",
                uncommon: "Incomum",
                rare: "Raro",
                epic: "Épico",
                legendary: "Lendário",
            }[rarity] ?? equipment.rarity ?? "Comum";

            return `
                <article class="profile-item ${modifier} rarity-${escapeHtml(rarity)}" aria-label="${label}: ${escapeHtml(equipment.name)}. ${escapeHtml(bonuses.label)}">
                    <header class="profile-item-header">
                        <span>${label}</span>
                        <small class="profile-item-rarity"><span aria-hidden="true"></span>${escapeHtml(rarityLabel)}</small>
                    </header>
                    <figure class="profile-item-art">
                        <img src="${escapeHtml(equipment.icon || "")}" alt="" loading="lazy">
                    </figure>
                    <strong class="profile-item-name">${escapeHtml(equipment.name)}</strong>
                    <div class="profile-item-bonuses" aria-label="${escapeHtml(bonuses.label)}">
                        ${bonuses.markup}
                    </div>
                </article>
            `;
        };
        const maximumLife = Math.max(1, Number(profile.status.maxLife));
        const lifePercent = Math.max(0, Math.min(100, (profile.status.life / maximumLife) * 100));
        const experiencePercent = Math.max(0, Math.min(100, profile.progression.progressPercent || 0));
        const nextLevelExperience = profile.progression.nextLevelExperience;
        const experienceMaximum = nextLevelExperience == null
            ? profile.progression.experience
            : nextLevelExperience - profile.progression.currentLevelExperience;
        const experienceCurrent = nextLevelExperience == null
            ? profile.progression.experience
            : profile.progression.experienceIntoLevel;
        const modal = document.createElement("div");
        modal.className = "player-profile-modal";
        const profileName = escapeHtml(profile.name);
        const profileNameLength = Array.from(profile.name).length;
        const profileNameSize = profileNameLength > 18
            ? "is-long"
            : profileNameLength > 12
                ? "is-medium"
                : "";
        const availablePoints = Math.max(0, Number(profile.progression.unspentAttributePoints ?? 0));
        const profileStatIcons = {
            ATTACK: "⚔",
            DEFENSE: "◆",
            AGILITY: "↗",
            WISDOM: "✦",
        };
        const profileStat = (label, value, attribute) => `
            <div class="profile-stat" data-profile-attribute="${attribute}">
                <span class="profile-stat-label">
                    <span aria-hidden="true">${profileStatIcons[attribute]}</span>
                    ${label}
                </span>
                <strong>${value}</strong>
                <button
                    type="button"
                    class="profile-attribute-upgrade"
                    data-profile-upgrade-attribute="${attribute}"
                    aria-label="Aumentar ${label}"
                    ${availablePoints > 0 && Number(value) < 20 ? "" : "disabled"}
                >+</button>
            </div>
        `;
        modal.innerHTML = `
            <section class="player-profile-card" role="dialog" aria-modal="true" aria-labelledby="player-profile-name">
                <button type="button" class="profile-close" aria-label="Fechar perfil">×</button>
                <div class="profile-portrait">
                    <img src="${escapeHtml(profile.avatar)}" alt="Avatar de ${profileName}">
                </div>
                <div class="profile-loadout" aria-label="Equipamentos atuais">
                    ${item("HELMET", "Capacete")}
                    ${item("HAND_WEAPON", "Arma")}
                    ${item("ARMOR", "Armadura")}
                    ${item("SHIELD", "Escudo")}
                    ${item("LEGS", "Pernas")}
                </div>
                <div class="profile-summary">
                    <span class="eyebrow">Dossiê do viajante</span>
                    <div class="profile-heading">
                        <div>
                            <h1 id="player-profile-name" class="${profileNameSize}" title="${profileName}">${profileName}</h1>
                            <p>Seu estado e seus instrumentos de jornada.</p>
                        </div>
                        <div class="profile-level" aria-label="Nível ${profile.progression.level}">
                            <span>Nível</span>
                            <strong>${profile.progression.level}</strong>
                        </div>
                    </div>
                    <div class="profile-meters">
                        <div class="profile-meter life-meter">
                            <div class="profile-meter-heading"><span><span aria-hidden="true">♡</span> Vida</span><strong>${profile.status.life} / ${maximumLife}</strong></div>
                            <div class="profile-meter-track" role="progressbar" aria-label="Vida" aria-valuemin="0" aria-valuemax="${maximumLife}" aria-valuenow="${profile.status.life}"><span style="width:${lifePercent}%"></span></div>
                        </div>
                        <div class="profile-meter experience-meter">
                            <div class="profile-meter-heading"><span><span aria-hidden="true">✦</span> Experiência</span><strong>${experienceCurrent} / ${experienceMaximum || "—"} EXP</strong></div>
                            <div class="profile-meter-track" role="progressbar" aria-label="Experiência" aria-valuemin="0" aria-valuemax="${experienceMaximum}" aria-valuenow="${experienceCurrent}"><span style="width:${experiencePercent}%"></span></div>
                        </div>
                    </div>
                    <div class="profile-context">
                        <div class="profile-gold-balance" aria-label="Saldo de moedas de ouro">
                            <span class="gold-coin-mark" aria-hidden="true">G</span>
                            <span>Saldo</span>
                            <strong>${formatNumber(profile.goldCoins)} moedas</strong>
                        </div>
                        <div class="profile-citizenship" aria-label="Cidadania atual">
                            <span>Cidadania</span>
                            <strong>${escapeHtml(profile.citizenship || "Sem cidadania")}</strong>
                        </div>
                    </div>
                    <div class="profile-attribute-allocation ${availablePoints > 0 ? "has-points" : ""}">
                        <div>
                            <span>Pontos para distribuir</span>
                            <strong data-profile-points>${availablePoints}</strong>
                        </div>
                        <p data-profile-points-copy>${availablePoints > 0 ? "Escolha o atributo que receberá seu novo ponto." : "Nenhum ponto de atributo disponível agora."}</p>
                    </div>
                    <div class="profile-stats">
                        ${profileStat("Ataque", profile.status.attack, "ATTACK")}
                        ${profileStat("Defesa", profile.status.defense, "DEFENSE")}
                        ${profileStat("Agilidade", profile.status.agility, "AGILITY")}
                        ${profileStat("Sabedoria", profile.status.wisdom, "WISDOM")}
                    </div>
                    <p class="profile-attribute-feedback" role="status" aria-live="polite"></p>
                </div>
            </section>`;
        modal.querySelector(".profile-close").onclick = () => modal.remove();
        modal.addEventListener("click", async (event) => {
            if (event.target === modal) {
                modal.remove();
                return;
            }

            const button = event.target?.closest?.("[data-profile-upgrade-attribute]");
            if (!button || button.disabled) return;

            const attribute = button.dataset.profileUpgradeAttribute;
            const feedback = modal.querySelector(".profile-attribute-feedback");
            const upgradeButtons = [...modal.querySelectorAll("[data-profile-upgrade-attribute]")];
            upgradeButtons.forEach((control) => { control.disabled = true; });
            if (feedback) {
                feedback.classList.remove("is-error");
                feedback.textContent = "Registrando seu novo vigor...";
            }

            try {
                profile = await ApiClient.increaseProfileAttribute(id, attribute);
                const points = Math.max(0, Number(profile.progression.unspentAttributePoints ?? 0));
                const statusByAttribute = {
                    ATTACK: profile.status.attack,
                    DEFENSE: profile.status.defense,
                    AGILITY: profile.status.agility,
                    WISDOM: profile.status.wisdom,
                };

                Object.entries(statusByAttribute).forEach(([key, value]) => {
                    const row = modal.querySelector(`[data-profile-attribute="${key}"]`);
                    const valueLabel = row?.querySelector("strong");
                    const upgrade = row?.querySelector("[data-profile-upgrade-attribute]");
                    if (valueLabel) valueLabel.textContent = String(value);
                    if (upgrade) upgrade.disabled = points <= 0 || Number(value) >= 20;
                });

                const maximumLife = Math.max(1, Number(profile.status.maxLife));
                const lifePercent = Math.max(0, Math.min(100, (profile.status.life / maximumLife) * 100));
                const lifeLabel = modal.querySelector(".life-meter .profile-meter-heading strong");
                const lifeTrack = modal.querySelector(".life-meter .profile-meter-track");
                const lifeFill = lifeTrack?.querySelector("span");
                if (lifeLabel) lifeLabel.textContent = `${profile.status.life} / ${maximumLife}`;
                if (lifeTrack) {
                    lifeTrack.setAttribute("aria-valuemax", String(maximumLife));
                    lifeTrack.setAttribute("aria-valuenow", String(profile.status.life));
                }
                if (lifeFill) lifeFill.style.width = `${lifePercent}%`;

                const allocation = modal.querySelector(".profile-attribute-allocation");
                const pointsLabel = modal.querySelector("[data-profile-points]");
                const pointsCopy = modal.querySelector("[data-profile-points-copy]");
                allocation?.classList.toggle("has-points", points > 0);
                if (pointsLabel) pointsLabel.textContent = String(points);
                if (pointsCopy) {
                    pointsCopy.textContent = points > 0
                        ? "Escolha o atributo que receberá seu novo ponto."
                        : "Todos os pontos disponíveis foram distribuídos.";
                }
                if (feedback) {
                    feedback.textContent = `${profileAttributeLabel(attribute)} aumentado. ${points} ${points === 1 ? "ponto restante" : "pontos restantes"}.`;
                }

                renderPlayerProgression(profile.progression, profile.goldCoins);
                updateProfileAttributeAlert(points);
            } catch {
                const points = Math.max(0, Number(profile.progression.unspentAttributePoints ?? 0));
                const statusByAttribute = {
                    ATTACK: profile.status.attack,
                    DEFENSE: profile.status.defense,
                    AGILITY: profile.status.agility,
                    WISDOM: profile.status.wisdom,
                };
                upgradeButtons.forEach((control) => {
                    const value = statusByAttribute[control.dataset.profileUpgradeAttribute];
                    control.disabled = points <= 0 || Number(value) >= 20;
                });
                if (feedback) {
                    feedback.classList.add("is-error");
                    feedback.textContent = "O ponto não pôde ser distribuído. Tente novamente.";
                }
            }
        });
        document.body.appendChild(modal);
        updateProfileAttributeAlert(availablePoints);
    });
    tabs.append(trigger);
};

const profileAttributeLabel = (attribute) => ({
    ATTACK: "Ataque",
    DEFENSE: "Defesa",
    AGILITY: "Agilidade",
    WISDOM: "Sabedoria",
})[attribute] ?? attribute;

const InventoryView = {
    items: [],
    modal: null,
    profile: null,

    sync: (equipmentItems = [], itemStacks = []) => {
        InventoryView.items = [
            ...equipmentItems.map((item) => ({
                ...item,
                quantity: 1,
                equippable: true,
            })),
            ...itemStacks.map((item) => ({
                ...item,
                quantity: Math.max(1, Number(item.quantity ?? 1)),
                equippable: Boolean(item.equippable),
            })),
        ];
        const itemCount = InventoryView.items.reduce((total, item) => total + Number(item.quantity ?? 1), 0);
        const trigger = $("#player-inventory-trigger");
        const count = trigger?.querySelector(".inventory-nav-count");
        if (count) count.textContent = String(itemCount);
        if (trigger) {
            trigger.setAttribute(
                "aria-label",
                `Abrir inventário, ${itemCount} ${itemCount === 1 ? "item guardado" : "itens guardados"}`,
            );
        }
    },

    close: () => {
        InventoryView.modal?.remove();
        InventoryView.modal = null;
        InventoryView.profile = null;
        $("#player-inventory-trigger")?.focus();
    },

    open: async () => {
        const sessionId = SessionStore.get();
        if (!sessionId) return;

        const trigger = $("#player-inventory-trigger");
        if (trigger) trigger.disabled = true;
        try {
            const profile = await getJson(`/api/session/${sessionId}/profile`);
            InventoryView.profile = profile;
            InventoryView.sync(profile.inventory ?? [], profile.itemInventory ?? []);
            InventoryView.render(InventoryView.items[0]?.id ?? null, "", true);
        } catch {
            InventoryView.profile = { inventory: [], equipment: [] };
            InventoryView.render(null, "Não foi possível carregar a bolsa. Tente novamente em instantes.", true);
        } finally {
            if (trigger) trigger.disabled = false;
        }
    },

    render: (selectedItemId = null, feedback = "", focusClose = false) => {
        const profile = InventoryView.profile;
        if (!profile) return;

        const items = InventoryView.items;
        const itemCount = items.reduce((total, item) => total + Number(item.quantity ?? 1), 0);
        const selectedItem = items.find((item) => item.id === selectedItemId) ?? items[0] ?? null;
        const equippedBySlot = Object.fromEntries(
            (profile.equipment ?? []).map((entry) => [entry.slot, entry.item]),
        );
        const selectedCurrentItem = selectedItem?.equippable ? equippedBySlot[selectedItem.slot] : null;
        const currentLife = Number(profile.status?.life ?? 0);
        const maximumLife = Math.max(1, Number(profile.status?.maxLife ?? 1));
        const lifeIsFull = currentLife >= maximumLife;
        const itemList = items.map((item) => `
                <button type="button" class="inventory-item${item.id === selectedItem?.id ? " is-selected" : ""}" data-inventory-item="${escapeHtml(item.id)}" aria-pressed="${item.id === selectedItem?.id}">
                    <span class="inventory-item-art">${item.icon ? `<img src="${escapeHtml(item.icon)}" alt="">` : escapeHtml(slotLabel(item.slot).slice(0, 2))}</span>
                    <span class="inventory-item-copy">
                        <strong>${escapeHtml(item.name)}</strong>
                        <small>${escapeHtml(item.equippable ? slotLabel(item.slot) : item.category)} · ${escapeHtml(item.rarity)}</small>
                    </span>
                    ${Number(item.quantity ?? 1) > 1 ? `<span class="inventory-item-quantity" aria-label="Quantidade ${Number(item.quantity)}">×${Number(item.quantity)}</span>` : ""}
                </button>
            `).join("");
        const bonuses = selectedItem
            ? [
                Number(selectedItem.attackBonus) > 0 ? `+${selectedItem.attackBonus} Ataque` : "",
                Number(selectedItem.defenseBonus) > 0 ? `+${selectedItem.defenseBonus} Defesa` : "",
                Number(selectedItem.agilityBonus) > 0 ? `+${selectedItem.agilityBonus} Agilidade` : "",
                Number(selectedItem.goldValue) > 0 ? `${formatNumber(selectedItem.goldValue)} moedas de ouro` : "",
            ].filter(Boolean)
            : [];
        const detail = selectedItem
            ? `
                <div class="inventory-detail-art rarity-${escapeHtml(selectedItem.rarity).toLowerCase()}">
                    ${selectedItem.icon ? `<img src="${escapeHtml(selectedItem.icon)}" alt="${escapeHtml(selectedItem.name)}">` : `<span>${escapeHtml(slotLabel(selectedItem.slot).slice(0, 2))}</span>`}
                </div>
                <div class="inventory-detail-copy">
                    <span class="inventory-detail-meta">${escapeHtml(selectedItem.equippable ? slotLabel(selectedItem.slot) : selectedItem.category)}</span>
                    <h2 id="inventory-item-title">${escapeHtml(selectedItem.name)}</h2>
                    <small>${escapeHtml(selectedItem.rarity)}${Number(selectedItem.quantity ?? 1) > 1 ? ` · ${Number(selectedItem.quantity)} unidades` : ""}</small>
                    <p>${escapeHtml(selectedItem.description)}</p>
                    ${!selectedItem.equippable && Number(selectedItem.goldValue) > 0 ? `<span class="inventory-item-value">Valor: ${formatNumber(selectedItem.goldValue)} moedas de ouro</span>` : ""}
                    <div class="inventory-item-bonuses" aria-label="Bônus do item">
                        ${selectedItem.equippable
                            ? (bonuses.length ? bonuses.map((bonus) => `<span>${escapeHtml(bonus)}</span>`).join("") : "<span>Sem bônus de atributos</span>")
                            : selectedItem.consumable
                                ? `<span>Consumível</span><span>Recupera ${Number(selectedItem.minHealing)}–${Number(selectedItem.maxHealing)} HP</span>`
                                : "<span>Item não equipável</span>"}
                    </div>
                    ${selectedItem.equippable ? `
                        <div class="inventory-swap-context">
                            <span>Slot atual</span>
                            <strong>${selectedCurrentItem ? escapeHtml(selectedCurrentItem.name) : "Vazio"}</strong>
                        </div>
                        <button type="button" class="inventory-equip-button" data-equip-inventory-item="${escapeHtml(selectedItem.id)}">
                            ${selectedCurrentItem ? `Substituir ${escapeHtml(selectedCurrentItem.name)}` : "Equipar item"}
                        </button>
                    ` : selectedItem.consumable ? `
                        <div class="inventory-consumable-context">
                            <span>Vida atual</span>
                            <strong>${currentLife} / ${maximumLife} HP</strong>
                        </div>
                        <button
                            type="button"
                            class="inventory-consume-button"
                            data-consume-inventory-item="${escapeHtml(selectedItem.id)}"
                            ${lifeIsFull ? "disabled" : ""}
                        >${lifeIsFull ? "Vida completa" : "Consumir uma unidade"}</button>
                    ` : ""}
                </div>
            `
            : "";
        const inventoryContent = items.length === 0
            ? `
                <section class="inventory-empty-state" aria-labelledby="inventory-empty-title">
                    <span class="inventory-empty-mark" aria-hidden="true">◇</span>
                    <h2 id="inventory-empty-title">Sua bolsa está vazia</h2>
                    <p>Itens encontrados, comprados ou substituídos ficarão guardados aqui.</p>
                </section>
            `
            : `
                <div class="inventory-list" aria-label="Itens guardados">${itemList}</div>
                <section class="inventory-detail" aria-live="polite">${detail}</section>
            `;

        if (!InventoryView.modal) {
            InventoryView.modal = document.createElement("div");
            InventoryView.modal.className = "inventory-modal";
            InventoryView.modal.addEventListener("click", InventoryView.handleClick);
            document.body.appendChild(InventoryView.modal);
        }

        InventoryView.modal.innerHTML = `
            <section class="inventory-shell" role="dialog" aria-modal="true" aria-labelledby="inventory-title">
                <header class="inventory-header">
                    <div>
                        <span>Bolsa do viajante</span>
                        <h1 id="inventory-title">Inventário</h1>
                        <p>Itens, provisões e equipamentos permanecem seguros durante a jornada.</p>
                    </div>
                    <div class="inventory-header-actions">
                        <strong>${itemCount}<small>${itemCount === 1 ? " item" : " itens"}</small></strong>
                        <button type="button" class="inventory-close" aria-label="Fechar inventário">×</button>
                    </div>
                </header>
                <div class="inventory-body${items.length === 0 ? " is-empty" : ""}">${inventoryContent}</div>
                <p class="inventory-feedback${feedback ? "" : " is-empty"}" role="status" aria-live="polite">${escapeHtml(feedback)}</p>
            </section>
        `;
        if (focusClose) InventoryView.modal.querySelector(".inventory-close")?.focus();
    },

    handleClick: async (event) => {
        if (event.target === InventoryView.modal || event.target.closest(".inventory-close")) {
            InventoryView.close();
            return;
        }

        const itemButton = event.target.closest("[data-inventory-item]");
        if (itemButton) {
            InventoryView.render(itemButton.dataset.inventoryItem);
            return;
        }

        const consumeButton = event.target.closest("[data-consume-inventory-item]");
        if (consumeButton && !consumeButton.disabled) {
            const sessionId = SessionStore.get();
            const itemId = consumeButton.dataset.consumeInventoryItem;
            if (!sessionId || !itemId) return;

            consumeButton.disabled = true;
            consumeButton.textContent = "Consumindo...";
            try {
                const response = await ApiClient.consumeInventoryItem(sessionId, itemId);
                if (!response.success || !response.profile) {
                    InventoryView.render(itemId, response.message || "O item não pôde ser consumido.");
                    return;
                }

                InventoryView.profile = response.profile;
                InventoryView.sync(response.profile.inventory ?? [], response.profile.itemInventory ?? []);
                renderPlayerStatus(response.profile.status, response.profile.name, response.profile.progression);
                renderPlayerProgression(response.profile.progression, response.profile.goldCoins);
                const nextSelection = Number(response.remainingQuantity) > 0
                    ? itemId
                    : InventoryView.items[0]?.id ?? null;
                InventoryView.render(nextSelection, response.message);
            } catch {
                InventoryView.render(itemId, "O alimento não pôde ser consumido. Tente novamente.");
            }
            return;
        }

        const equipButton = event.target.closest("[data-equip-inventory-item]");
        if (!equipButton || equipButton.disabled) return;

        const itemId = equipButton.dataset.equipInventoryItem;
        const selectedItem = InventoryView.profile?.inventory?.find((item) => item.id === itemId);
        const displacedItem = InventoryView.profile?.equipment?.find((entry) => entry.slot === selectedItem?.slot)?.item;
        const sessionId = SessionStore.get();
        if (!sessionId) return;

        equipButton.disabled = true;
        equipButton.textContent = "Trocando...";
        try {
            InventoryView.profile = await ApiClient.equipInventoryItem(sessionId, itemId);
            InventoryView.sync(InventoryView.profile.inventory ?? [], InventoryView.profile.itemInventory ?? []);
            const npcId = $("#conversation")?.dataset.npcId;
            if (npcId) await loadEquipmentPanel(npcId);
            const nextSelection = displacedItem?.id
                && InventoryView.profile.inventory.some((item) => item.id === displacedItem.id)
                ? displacedItem.id
                : InventoryView.profile.inventory?.[0]?.id;
            InventoryView.render(nextSelection ?? null, `${selectedItem?.name ?? "Item"} foi equipado. A peça anterior está segura na bolsa.`);
        } catch {
            equipButton.disabled = false;
            equipButton.textContent = "Tentar novamente";
            const feedback = InventoryView.modal?.querySelector(".inventory-feedback");
            if (feedback) feedback.textContent = "A troca não pôde ser concluída. Seu equipamento permanece inalterado.";
        }
    },
};

const setupPlayerInventory = () => {
    const tabs = $(".sentry-tabs");
    if (!tabs || $("#player-inventory-trigger")) return;

    const trigger = document.createElement("button");
    trigger.id = "player-inventory-trigger";
    trigger.className = "inventory-nav-button";
    trigger.type = "button";
    trigger.innerHTML = `Inventário <span class="inventory-nav-count" aria-hidden="true">0</span>`;
    trigger.addEventListener("click", InventoryView.open);
    tabs.append(trigger);
};

document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && InventoryView.modal) InventoryView.close();
});

const postJson = async (url, payload) => {
    const response = await fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(payload),
    });
    if (!response.ok) throw new Error(`POST failed: ${url}`);
    return response.json();
};

const MessagesView = {
    container: () => $("#messages"),

    scrollToBottom: () => {
        const messages = MessagesView.container();
        if (messages) messages.scrollTop = messages.scrollHeight;
    },

    append: (role, content) => {
        const messages = MessagesView.container();
        if (!messages) return;

        const wrapper = document.createElement("div");
        wrapper.className = `message ${role}`;

        const markdown = document.createElement("div");
        markdown.className = "message-markdown";
        markdown.innerHTML = renderMarkdown(content);

        wrapper.appendChild(markdown);
        messages.appendChild(wrapper);
        MessagesView.scrollToBottom();
    },

    replaceWithHistory: (history) => {
        const messages = MessagesView.container();
        if (!messages || history.length === 0) return;

        messages.innerHTML = "";
        history.forEach((message) => MessagesView.append(message.role, message.content));
    },

    appendCombatSummary: (summary) => {
        const messages = MessagesView.container();
        if (!messages || !summary) return;

        const status = summary.playerDied
            ? "Derrota"
            : summary.npcDied
                ? "Vitoria"
                : "Troca de golpes";
        const experienceStat = summary.experienceGained > 0
            ? combatStat("Experiencia", `+${summary.experienceGained}`, "experience-gained")
            : "";
        const levelStat = summary.levelsGained > 0
            ? combatStat("Level", `+${summary.levelsGained}`, "level-gained")
            : "";

        MessagesView.appendCard("message sentinel combat-message", `
            <div class="combat-card">
                <div class="combat-card-header">
                    <span class="eyebrow">Resultado do combate</span>
                    <strong>${status}</strong>
                </div>
                <div class="combat-grid">
                    ${combatStat("Dano causado", summary.playerAttackDodged ? "Esquivado" : summary.damageDealt, "damage-dealt")}
                    ${combatStat("Dano sofrido", summary.npcCounterattackDodged ? "Esquivado" : summary.damageTaken, "damage-taken")}
                    ${combatStat("Vida inimiga", summary.npcLife)}
                    ${combatStat("Sua vida", summary.playerLife)}
                    ${experienceStat}
                    ${levelStat}
                </div>
            </div>
        `);
    },

    appendTheftSummary: (summary) => {
        const messages = MessagesView.container();
        if (!messages || !summary) return;

        const status = summary.playerDied
            ? "Derrota"
            : summary.success
                ? "Item saqueado"
                : "Saque frustrado";
        const slot = slotLabel(summary.slot);

        MessagesView.appendCard("message sentinel combat-message theft-result-message", `
            <div class="combat-card">
                <div class="combat-card-header">
                    <span class="eyebrow">Resultado do furto</span>
                    <strong>${status}</strong>
                </div>
                <div class="combat-grid">
                    ${combatStat("Resultado", summary.success ? "Sucesso" : "Falhou", "damage-dealt")}
                    ${combatStat("Slot", slot)}
                    ${combatStat("Dano sofrido", summary.damageTaken, "damage-taken")}
                    ${combatStat("Sua vida", summary.playerLife)}
                </div>
            </div>
        `);
    },

    appendTheftSuccessCard: (summary, narration) => {
        if (!summary?.stolenItem) return;

        const item = summary.stolenItem;
        MessagesView.appendCard("message sentinel loot-message", `
            <div class="loot-card rarity-${escapeHtml(item.rarity).toLowerCase()}">
                <span class="eyebrow">Item saqueado</span>
                <h2>${escapeHtml(item.name)}</h2>
                <p>${escapeHtml(item.description)}</p>
                <strong>${escapeHtml(item.rarity)} - ${escapeHtml(item.category)}</strong>
                <div class="loot-card-note">${renderMarkdown(narration ?? "*O NPC nao percebeu o saque.*")}</div>
            </div>
        `);
    },

    appendCard: (className, html) => {
        const messages = MessagesView.container();
        if (!messages) return;

        const wrapper = document.createElement("div");
        wrapper.className = className;
        wrapper.innerHTML = html;

        messages.appendChild(wrapper);
        MessagesView.scrollToBottom();
    },
};

const combatStat = (label, value, className = "") => `
    <div class="combat-stat ${className}">
        <span>${label}</span>
        <strong>${value}</strong>
    </div>
`;

const appendMessage = (role, content) => MessagesView.append(role, content);
const appendCombatSummary = (summary) => MessagesView.appendCombatSummary(summary);
const appendTheftSummary = (summary) => MessagesView.appendTheftSummary(summary);
const appendTheftSuccessCard = (summary, narration) => MessagesView.appendTheftSuccessCard(summary, narration);

const NpcDetailCard = {
    trigger: null,
    card: null,
    closeButton: null,

    init: () => {
        NpcDetailCard.trigger = $("#npc-detail-trigger");
        NpcDetailCard.card = $("#npc-detail-card");
        NpcDetailCard.closeButton = $("#npc-detail-close");
        const trigger = NpcDetailCard.trigger;
        const card = NpcDetailCard.card;
        const close = NpcDetailCard.closeButton;
        if (!trigger || !card || !close) return;

        trigger.addEventListener("click", () => {
            const open = trigger.getAttribute("aria-expanded") !== "true";
            NpcDetailCard.setOpen(open);
        });

        close.addEventListener("click", () => NpcDetailCard.setOpen(false, true));

        document.addEventListener("click", (event) => {
            if (trigger.contains(event.target) || card.contains(event.target)) return;
            if (NpcDetailCard.isOpen()) NpcDetailCard.setOpen(false);
        });

        document.addEventListener("keydown", (event) => {
            if (event.key === "Escape" && NpcDetailCard.isOpen()) {
                NpcDetailCard.setOpen(false, true);
            }
        });
    },

    isOpen: () =>
        NpcDetailCard.trigger?.getAttribute("aria-expanded") === "true",

    setOpen: (open, returnFocus = false) => {
        const trigger = NpcDetailCard.trigger;
        const card = NpcDetailCard.card;
        const close = NpcDetailCard.closeButton;
        if (!trigger || !card || !close) return;

        if (open) EquipmentView.clearSpotlight();

        card.classList.toggle("is-visible", open);
        card.setAttribute("aria-hidden", String(!open));
        trigger.setAttribute("aria-expanded", String(open));

        if (open) {
            window.setTimeout(() => close.focus(), 0);
        } else if (returnFocus) {
            trigger.focus();
        }
    },

    close: () => NpcDetailCard.setOpen(false),
};

const EquipmentView = {
    latest: null,
    spotlight: null,

    renderPanels: (equipment) => {
        if (!equipment) return;

        EquipmentView.latest = equipment;
        renderNpcStatus(equipment);
        renderEquipmentPanel("#npc-equipment", equipment.npc ?? [], "npc");
        renderEquipmentPanel("#player-equipment", equipment.player ?? [], "player");
        renderPlayerStatus(equipment.playerStatus, equipment.playerName, equipment.playerProgression);
        renderPlayerProgression(equipment.playerProgression, equipment.goldCoins);
        InventoryView.sync(equipment.inventory ?? [], equipment.itemInventory ?? []);
        MerchantTradeView.sync(equipment);
        $("#npc-equipment")?.classList.toggle("is-lootable", Boolean(equipment.npcDead));
        EquipmentView.refreshSpotlightSelection();
    },

    isSpotlightTarget: (card) =>
        Boolean(
            card
            && EquipmentView.spotlight
            && card.dataset.owner === EquipmentView.spotlight.owner
            && card.dataset.slot === EquipmentView.spotlight.slot,
        ),

    toggleSpotlight: (card) => {
        if (EquipmentView.isSpotlightTarget(card)) {
            EquipmentView.clearSpotlight();
            return false;
        }

        EquipmentView.showSpotlight(card);
        return true;
    },

    showSpotlight: (card) => {
        if (!card) return;

        const item = {
            owner: card.dataset.owner,
            slot: card.dataset.slot,
            name: card.dataset.itemName,
            rarity: card.dataset.rarity,
            description: card.dataset.description,
            icon: card.dataset.icon,
            attackBonus: Number(card.dataset.attackBonus ?? 0),
            defenseBonus: Number(card.dataset.defenseBonus ?? 0),
            agilityBonus: Number(card.dataset.agilityBonus ?? 0),
        };

        EquipmentView.showSpotlightItem(item);
    },

    showMerchantOfferSpotlight: (item) => {
        if (!item) return;

        EquipmentView.showSpotlightItem({
            owner: "merchant-offer",
            slot: item.slot,
            name: item.name,
            rarity: item.rarity,
            description: item.description,
            icon: item.icon,
            attackBonus: Number(item.attackBonus ?? 0),
            defenseBonus: Number(item.defenseBonus ?? 0),
            agilityBonus: Number(item.agilityBonus ?? 0),
        });
    },

    showSpotlightItem: (item) => {
        EquipmentView.spotlight = item;
        NpcDetailCard.close();
        EquipmentView.refreshSpotlightSelection();
        renderEquipmentSpotlight(item);
    },

    clearSpotlight: () => {
        EquipmentView.spotlight = null;
        EquipmentView.refreshSpotlightSelection();
        const spotlight = $("#equipment-spotlight");
        spotlight?.classList.remove("is-visible");
        spotlight?.setAttribute("aria-hidden", "true");
    },

    refreshSpotlightSelection: () => {
        document.querySelectorAll(".equipment-card-inspectable").forEach((card) => {
            const selected = EquipmentView.spotlight
                && card.dataset.owner === EquipmentView.spotlight.owner
                && card.dataset.slot === EquipmentView.spotlight.slot;

            card.classList.toggle("is-inspected", Boolean(selected));
        });
    },

    renderItem: (entry, owner) => {
        const slot = entry.slot;
        const item = entry.item;
        if (entry.broken) {
            const brokenItemName = item?.name ?? "Item destruído";
            return `
                <article class="equipment-card has-icon broken" aria-label="${escapeHtml(brokenItemName)} quebrado e indisponível para saque">
                    <figure class="equipment-icon-frame" aria-hidden="true">
                        <img src="/images/equipment/broken-item-scrap.png" alt="">
                    </figure>
                    <div class="equipment-card-body">
                        <strong>${escapeHtml(brokenItemName)}</strong>
                        <span>${slotLabel(slot)} · Quebrado</span>
                        <p>Destruído em combate. Não pode ser saqueado.</p>
                        <small>Inutilizável</small>
                    </div>
                </article>
            `;
        }

        if (!item) {
            return `
                <article class="equipment-card empty">
                    <span>${escapeHtml(slot)}</span>
                    <strong>Vazio</strong>
                    <p>Nenhum item equipado.</p>
                </article>
            `;
        }

        const bonuses = owner === "player" || owner === "merchant-stock"
            ? equipmentBonus(item)
            : "";
        const interactionLabel = owner === "npc"
            ? `Inspecionar e preparar saque de ${item.name}`
            : owner === "merchant-stock"
                ? `Consultar preço e atributos de ${item.name}`
                : `Inspecionar ${item.name}`;
        const itemAttributes = [
            `role="button"`,
            `tabindex="0"`,
            `aria-label="${escapeHtml(interactionLabel)}"`,
            `data-owner="${escapeHtml(owner)}"`,
            `data-slot="${escapeHtml(slot)}"`,
            `data-item-id="${escapeHtml(item.id)}"`,
            `data-item-name="${escapeHtml(item.name)}"`,
            `data-rarity="${escapeHtml(item.rarity)}"`,
            `data-description="${escapeHtml(item.description)}"`,
            `data-attack-bonus="${escapeHtml(item.attackBonus ?? 0)}"`,
            `data-defense-bonus="${escapeHtml(item.defenseBonus ?? 0)}"`,
            `data-agility-bonus="${escapeHtml(item.agilityBonus ?? 0)}"`,
            item.icon ? `data-icon="${escapeHtml(item.icon)}"` : "",
        ].filter(Boolean).join(" ");
        const selectionClass = owner === "npc"
            ? " equipment-card-selectable"
            : owner === "merchant-stock"
                ? " merchant-stock-item"
                : "";

        return `
            <article class="equipment-card has-icon equipment-card-inspectable${selectionClass} rarity-${escapeHtml(item.rarity).toLowerCase()}" ${itemAttributes}>
                ${equipmentIcon(item, slot)}
                <div class="equipment-card-body">
                    <strong>${escapeHtml(item.name)}</strong>
                    <span>${slotLabel(slot)}</span>
                    <p>${escapeHtml(item.description)}</p>
                    <small>${escapeHtml(item.rarity)}</small>
                    ${bonuses}
                </div>
            </article>
        `;
    },
};

const renderEquipmentItem = (entry, owner) => EquipmentView.renderItem(entry, owner);

const renderEquipmentPanel = (selector, entries, owner) => {
    const panel = $(selector);
    if (!panel) return;

    panel.innerHTML = entries.map((entry) => renderEquipmentItem(entry, owner)).join("");
};

const renderEquipmentSpotlight = (item) => {
    let spotlight = $("#equipment-spotlight");
    if (!spotlight) {
        spotlight = document.createElement("aside");
        spotlight.id = "equipment-spotlight";
        spotlight.setAttribute("aria-live", "polite");
        spotlight.setAttribute("role", "dialog");
        spotlight.setAttribute("aria-modal", "false");
        spotlight.setAttribute("aria-hidden", "true");
        spotlight.addEventListener("click", (event) => {
            if (event.target?.closest?.("#equipment-spotlight-close")) {
                EquipmentView.clearSpotlight();
            }
        });
        $("#conversation")?.appendChild(spotlight);
    }

    const ownerLabel = item.owner === "npc"
        ? "NPC"
        : item.owner === "merchant-offer"
            ? "Mercadoria de Perigous"
            : "Seu equipamento";
    const rarityClass = `rarity-${String(item.rarity ?? "").toLowerCase()}`;
    const icon = item.icon
        ? `<figure class="equipment-spotlight-art"><img src="${escapeHtml(item.icon)}" alt=""></figure>`
        : `<figure class="equipment-spotlight-art equipment-icon-fallback" aria-hidden="true">${slotLabel(item.slot).slice(0, 2).toUpperCase()}</figure>`;
    const bonusDetails = item.owner === "merchant-offer"
        ? `<div class="equipment-spotlight-stats" aria-label="Atributos do item">
                <span>+${Number(item.attackBonus ?? 0)} ATQ</span>
                <span>+${Number(item.defenseBonus ?? 0)} DEF</span>
                ${Number(item.agilityBonus ?? 0) > 0 ? `<span>+${Number(item.agilityBonus)} AGI</span>` : ""}
            </div>`
        : "";

    spotlight.setAttribute("aria-label", `Detalhes de ${item.name}`);
    spotlight.setAttribute("aria-hidden", "false");
    spotlight.innerHTML = `
        ${icon}
        <div class="equipment-spotlight-copy">
            <div class="equipment-spotlight-head">
                <div>
                    <span>${escapeHtml(ownerLabel)} - ${slotLabel(item.slot)}</span>
                    <strong>${escapeHtml(item.name)}</strong>
                </div>
                <button type="button" id="equipment-spotlight-close" class="equipment-spotlight-close" aria-label="Fechar detalhes do item">x</button>
            </div>
            <small>${escapeHtml(item.rarity)}</small>
            ${bonusDetails}
            <p>${escapeHtml(item.description)}</p>
        </div>
    `;
    spotlight.className = `equipment-spotlight is-visible ${escapeHtml(rarityClass)}`;
};

document.addEventListener("click", (event) => {
    const spotlight = $("#equipment-spotlight");
    if (!spotlight?.classList.contains("is-visible")) return;
    if (event.target?.closest?.("#equipment-spotlight, .equipment-card-inspectable, .merchant-offer-item")) return;

    EquipmentView.clearSpotlight();
});

document.addEventListener("keydown", (event) => {
    if (event.key === "Escape" && $("#equipment-spotlight")?.classList.contains("is-visible")) {
        EquipmentView.clearSpotlight();
    }
});

const renderNpcStatus = (equipment) => {
    const shell = $("#conversation");
    const status = $("#npc-status");
    const dead = Boolean(equipment?.npcDead);

    shell?.classList.toggle("is-npc-dead", dead);
    if (!status) return;

    status.classList.toggle("npc-status-dead", dead);
    status.classList.toggle("npc-status-hidden", !dead);
    status.querySelector(".npc-status-text").textContent = "Morto";
    status.setAttribute("aria-hidden", String(!dead));
    status.setAttribute("aria-label", dead ? "NPC morto" : "");
    if (dead) setConversationMode("steal");
};

const equipmentBonus = (item) => {
    const values = [
        Number(item.attackBonus ?? 0) > 0 ? `+${item.attackBonus} ATQ` : "",
        Number(item.defenseBonus ?? 0) > 0 ? `+${item.defenseBonus} DEF` : "",
        Number(item.agilityBonus ?? 0) > 0 ? `+${item.agilityBonus} AGI` : "",
    ].filter(Boolean);

    return values.length > 0
        ? `<p class="equipment-bonus">${values.join(" / ")}</p>`
        : "";
};

const equipmentIcon = (item, slot) => {
    if (item.icon) {
        return `
            <figure class="equipment-icon-frame">
                <img src="${escapeHtml(item.icon)}" alt="" loading="lazy">
            </figure>
        `;
    }

    return `
        <figure class="equipment-icon-frame equipment-icon-fallback" aria-hidden="true">
            ${escapeHtml(slotLabel(slot).slice(0, 2).toUpperCase())}
        </figure>
    `;
};

const slotLabel = (slot) => {
    const labels = {
        HAND_WEAPON: "Arma",
        SHIELD: "Escudo",
        ARMOR: "Armadura",
        HELMET: "Capacete",
        LEGS: "Pernas",
    };
    return escapeHtml(labels[slot] ?? slot ?? "Desconhecido");
};

const renderPlayerStatus = (status, playerName = "", progression = null) => {
    const panel = $("#player-status");
    if (!panel || !status) return;

    const maxLife = Math.max(1, Number(status.maxLife));
    const currentLife = Math.max(0, Math.min(status.life, maxLife));
    const lifePercent = (currentLife / maxLife) * 100;
    const displayName = String(playerName || "Viajante").trim() || "Viajante";
    const unspentPoints = Number(progression?.unspentAttributePoints ?? 0);
    const canUpgrade = unspentPoints > 0;
    const attributeRow = (label, value, attribute) => `
        <div class="attribute-upgrade-row">
            <span>${label}</span>
            <strong>${value}</strong>
            <button
                type="button"
                class="attribute-upgrade-button"
                data-upgrade-attribute="${attribute}"
                aria-label="Aumentar ${label}"
                ${canUpgrade ? "" : "disabled"}
            >+</button>
        </div>
    `;

    panel.innerHTML = `
        <div class="player-identity">
            <span class="eyebrow">Viajante</span>
            <strong>${escapeHtml(displayName)}</strong>
        </div>
        <div class="attribute-points ${canUpgrade ? "has-points" : ""}">
            <span>Pontos de atributo</span>
            <strong>${unspentPoints}</strong>
        </div>
        <span class="eyebrow">Seu estado</span>
        <div class="status-life">
            <div class="status-life-label">
                <span>Vida</span>
                <strong>${currentLife} / ${maxLife}</strong>
            </div>
            <div class="life-bar" aria-label="Vida ${currentLife} de ${maxLife}">
                <div class="life-bar-fill" style="--life-percent: ${lifePercent / 100}"></div>
            </div>
        </div>
        <div class="status-list">
            ${attributeRow("Ataque", status.attack, "ATTACK")}
            ${attributeRow("Defesa", status.defense, "DEFENSE")}
            ${attributeRow("Agilidade", status.agility, "AGILITY")}
            ${attributeRow("Sabedoria", status.wisdom, "WISDOM")}
        </div>
    `;
};

const renderPlayerProgression = (progression, goldCoins = null) => {
    const panel = $("#player-progression");
    if (!panel || !progression) return;

    const maxLevel = Number(progression.maxLevel ?? 30);
    const level = Number(progression.level ?? 1);
    const percent = Math.max(0, Math.min(Number(progression.progressPercent ?? 0), 100));
    const next = progression.nextLevelExperience;
    const experienceText = next == null
        ? `${formatNumber(progression.experience)} EXP`
        : `${formatNumber(progression.experience)} / ${formatNumber(next)} EXP`;
    const points = Number(progression.unspentAttributePoints ?? 0);
    const currentGold = goldCoins == null
        ? Number(panel.dataset.goldCoins ?? 0)
        : Math.max(0, Number(goldCoins));

    panel.classList.remove("player-progression-loading");
    panel.classList.toggle("has-points", points > 0);
    panel.dataset.goldCoins = String(currentGold);
    updateProfileAttributeAlert(points);
    panel.innerHTML = `
        <span class="eyebrow">Level</span>
        <strong>${level}</strong>
        <div class="experience-track" aria-label="Experiencia ${percent}%">
            <div class="experience-track-fill" style="--experience-percent: ${percent / 100}"></div>
        </div>
        <small>${level >= maxLevel ? `Maximo - ${experienceText}` : experienceText}</small>
        <span class="header-gold-balance" aria-label="Saldo: ${formatNumber(currentGold)} moedas de ouro">
            <span class="gold-coin-mark" aria-hidden="true">G</span>
            <strong>${formatNumber(currentGold)}</strong>
        </span>
        ${points > 0 ? `<span class="header-attribute-points" aria-label="${points} ponto${points === 1 ? "" : "s"} de atributo ${points === 1 ? "disponível" : "disponíveis"}">${points} ponto${points === 1 ? "" : "s"}</span>` : ""}
    `;
};

const loadHeaderProgression = async () => {
    const panel = $("#player-progression");
    const sessionId = SessionStore.get();
    if (!panel || !sessionId) return;

    try {
        const profile = await getJson("/api/session/" + sessionId + "/profile");
        renderPlayerProgression(profile.progression, profile.goldCoins);
    } catch {
        // The static fallback keeps the header stable while a stale session is resolved elsewhere.
    }
};

const formatNumber = (value) =>
    new Intl.NumberFormat("pt-BR").format(Number(value ?? 0));

const formatCompactNumber = (value) => {
    const numericValue = Math.max(0, Number(value ?? 0));
    if (numericValue < 1000) return formatNumber(numericValue);

    const thousands = numericValue / 1000;
    const decimals = Number.isInteger(thousands) ? 0 : 1;
    return `${thousands.toFixed(decimals).replace(/\.0$/, "")}k`;
};

const loadEquipmentPanel = async (npcId) => {
    const sessionId = SessionStore.get();
    if (!sessionId) return;

    try {
        const equipment = await ApiClient.loadEquipment(sessionId, npcId);
        EquipmentView.renderPanels(equipment);
        return equipment;
    } catch {
        renderEquipmentPanel("#npc-equipment", [], "npc");
        renderEquipmentPanel("#player-equipment", [], "player");
        return null;
    }
};

const confirmEquipmentReplacement = (confirmation) =>
    new Promise((resolve) => {
        if (!confirmation) {
            resolve(true);
            return;
        }

        const overlay = document.createElement("div");
        overlay.className = "equipment-confirm-overlay";
        overlay.innerHTML = `
            <section class="equipment-confirm-card" role="dialog" aria-modal="true" aria-labelledby="equipment-confirm-title">
                <span class="eyebrow">Confirmar troca</span>
                <h2 id="equipment-confirm-title">Substituir ${escapeHtml(slotLabel(confirmation.slot))}?</h2>
                <p>Você vai equipar <strong>${escapeHtml(confirmation.incomingItem.name)}</strong>. <strong>${escapeHtml(confirmation.currentItem.name)}</strong> será guardado no inventário.</p>
                <div class="equipment-confirm-actions">
                    <button type="button" data-confirm="false">Cancelar</button>
                    <button type="button" data-confirm="true">Confirmar troca</button>
                </div>
            </section>
        `;

        const finish = (confirmed) => {
            overlay.remove();
            resolve(confirmed);
        };

        overlay.addEventListener("click", (event) => {
            if (event.target === overlay) finish(false);
            const button = event.target?.closest?.("[data-confirm]");
            if (!button) return;

            finish(button.dataset.confirm === "true");
        });
        overlay.addEventListener("keydown", (event) => {
            if (event.key === "Escape") finish(false);
        });

        document.body.appendChild(overlay);
        overlay.querySelector("[data-confirm='true']")?.focus();
    });

const loadConversationHistory = async (npcId) => {
    const sessionId = SessionStore.get();
    if (!sessionId) return;

    try {
        const body = await ApiClient.loadHistory(sessionId, npcId);
        MessagesView.replaceWithHistory(body.messages ?? []);
        return body;
    } catch {
        // The greeting remains visible if history cannot be restored.
        return null;
    }
};

const beginMonsterEncounter = async (npcId, onResolved = () => {}) => {
    const sessionId = SessionStore.get();
    if (!sessionId) return;
    const encounter = await ApiClient.beginMonsterEncounter(sessionId, npcId);
    if (!encounter.triggered) {
        onResolved();
        return;
    }
    const body = encounter.conversation;
    if (!body) throw new Error("Monster encounter response is incomplete.");

    if (body.sessionEnded) {
        appendCombatSummary(body.combatSummary);
        appendMessage("sentinel", body.answer ?? "*Um rugido corta o ar.*");
        await loadEquipmentPanel(npcId);
        handleSessionEnd(body);
        return;
    }

    // The backend has completed the opening attack. Secondary UI work must not
    // keep the player locked if rendering or an equipment refresh later fails.
    onResolved();
    appendCombatSummary(body.combatSummary);
    appendMessage("sentinel", body.answer ?? "*Um rugido corta o ar.*");
    await loadEquipmentPanel(npcId);
    handleSessionEnd(body);
};

const showDeathPanel = () => {
    const messages = MessagesView.container();
    if (!messages) return;

    let panel = $("#death-panel");
    if (!panel) {
        panel = document.createElement("div");
        panel.id = "death-panel";
        panel.className = "death-panel hidden";
        panel.setAttribute("role", "status");
        panel.innerHTML = `
            <div class="death-card">
                <span class="eyebrow">Timeline ended</span>
                <h1>You are dead!</h1>
                <p>Sua linha do tempo terminou. Reinicie para criar um novo personagem e tentar outra jornada.</p>
                <button type="button" id="restart-session">Reiniciar</button>
            </div>
        `;
    }

    messages.appendChild(panel);
    panel.classList.remove("hidden");
    MessagesView.scrollToBottom();
    panel.scrollIntoView({ behavior: "smooth", block: "end" });
    const restartButton = $("#restart-session");
    if (restartButton) restartButton.onclick = restartSession;
    restartButton?.focus();
};

const TimelineEndView = {
    locked: false,

    lock: () => {
        if (TimelineEndView.locked) return;

        TimelineEndView.locked = true;
        const shell = $("#conversation");
        shell?.classList.add("is-timeline-ended");
        NpcDetailCard.close();
        EquipmentView.clearSpotlight();

        document.querySelectorAll("#chat-form button, #chat-form input").forEach((node) => {
            node.disabled = true;
        });
        ["#player-profile-trigger", "#player-inventory-trigger"].forEach((selector) => {
            const trigger = $(selector);
            if (trigger) trigger.disabled = true;
        });

    },
};

const JourneyRecapView = {
    summary: null,

    remember: (summary) => {
        if (summary) JourneyRecapView.summary = summary;
    },

    ensureContainer: () => {
        let recap = $("#journey-recap");
        if (recap) return recap;

        recap = document.createElement("div");
        recap.id = "journey-recap";
        recap.className = "journey-recap hidden";
        recap.setAttribute("aria-hidden", "true");
        document.body.appendChild(recap);
        return recap;
    },

    open: async () => {
        const sessionId = SessionStore.get();
        const restartButton = $("#restart-session");

        if (restartButton) {
            restartButton.disabled = true;
            restartButton.textContent = "Preparando resumo...";
        }
        try {
            const summary = JourneyRecapView.summary ?? await ApiClient.loadJourneySummary(sessionId);
            JourneyRecapView.summary = summary;
            JourneyRecapView.render(summary);
        } catch {
            if (restartButton) {
                restartButton.disabled = false;
                restartButton.textContent = "Tentar novamente";
            }
        }
    },

    render: (summary) => {
        const recap = JourneyRecapView.ensureContainer();

        const progression = summary.progression ?? {};
        const status = summary.status ?? {};
        const score = formatNumber(summary.score);
        const experience = formatNumber(progression.experience);
        const nextExperience = progression.nextLevelExperience == null
            ? "Máximo"
            : formatNumber(progression.nextLevelExperience);
        const progress = Number(progression.progressPercent ?? 0);
        const lifePercent = status.maxLife > 0
            ? Math.max(0, Math.min(100, (Number(status.life ?? 0) / Number(status.maxLife)) * 100))
            : 0;
        const equippedSet = Array.isArray(summary.equipment)
            ? summary.equipment.filter((slot) => slot?.item)
            : [];
        const stat = (label, value) => `
            <div class="journey-stat">
                <span>${label}</span>
                <strong>${formatNumber(value)}</strong>
            </div>
        `;
        const loadoutItem = ({ slot, item }) => {
            const bonuses = [
                Number(item.attackBonus ?? 0) > 0 ? `+${formatNumber(item.attackBonus)} ATQ` : "",
                Number(item.defenseBonus ?? 0) > 0 ? `+${formatNumber(item.defenseBonus)} DEF` : "",
                Number(item.agilityBonus ?? 0) > 0 ? `+${formatNumber(item.agilityBonus)} AGI` : "",
            ].filter(Boolean);
            const art = item.icon
                ? `<img src="${escapeHtml(item.icon)}" alt="" loading="lazy">`
                : `<span aria-hidden="true">${slotLabel(slot).slice(0, 2).toUpperCase()}</span>`;

            return `
                <li class="journey-loadout-item">
                    <span class="journey-loadout-art">${art}</span>
                    <span class="journey-loadout-copy">
                        <span class="journey-loadout-slot">${slotLabel(slot)}</span>
                        <strong title="${escapeHtml(item.name)}">${escapeHtml(item.name)}</strong>
                        <small>${bonuses.length > 0 ? bonuses.join(" · ") : "Sem bônus de atributo"}</small>
                    </span>
                </li>
            `;
        };
        const finalLoadout = equippedSet.length > 0
            ? `
                <section class="journey-loadout" aria-label="Último conjunto equipado">
                    <header class="journey-loadout-header">
                        <div>
                            <span>Legado de batalha</span>
                            <h2>Último conjunto equipado</h2>
                        </div>
                        <small>${equippedSet.length} ${equippedSet.length === 1 ? "peça" : "peças"}</small>
                    </header>
                    <ul class="journey-loadout-grid">
                        ${equippedSet.map(loadoutItem).join("")}
                    </ul>
                </section>
            `
            : "";

        recap.innerHTML = `
            <article class="journey-recap-card">
                <section class="journey-recap-hero">
                    <div class="journey-recap-portrait" aria-hidden="true">
                        <img src="${escapeHtml(summary.avatar)}" alt="">
                    </div>
                    <div class="journey-recap-identity">
                        <span class="eyebrow">Crônicas encerradas</span>
                        <h1 id="journey-recap-title">${escapeHtml(summary.name)}</h1>
                        <p>Esta foi a marca deixada pela sua jornada.</p>
                    </div>
                    <div class="journey-score" aria-label="Marca da jornada ${score}">
                        <span>Marca da jornada</span>
                        <strong>${score}</strong>
                    </div>
                </section>
                <section class="journey-recap-progress" aria-label="Progresso final">
                    <div class="journey-level-emblem">
                        <span>Nível</span>
                        <strong>${formatNumber(progression.level)}</strong>
                    </div>
                    <div class="journey-progress-copy">
                        <div class="journey-life-line">
                            <span>Vida final</span>
                            <strong>${formatNumber(status.life)} / ${formatNumber(status.maxLife)}</strong>
                        </div>
                        <div class="journey-life-track" aria-hidden="true"><span style="width: ${lifePercent}%"></span></div>
                        <div class="journey-experience-line">
                            <span>Experiência</span>
                            <strong>${experience} / ${nextExperience} EXP</strong>
                        </div>
                        <div class="journey-experience-track" aria-hidden="true"><span style="width: ${progress}%"></span></div>
                    </div>
                </section>
                <section class="journey-recap-content">
                    <div class="journey-stats" aria-label="Atributos finais">
                        ${stat("Ataque", status.attack)}
                        ${stat("Defesa", status.defense)}
                        ${stat("Agilidade", status.agility)}
                        ${stat("Sabedoria", status.wisdom)}
                    </div>
                    <div class="journey-milestones" aria-label="Registro da aventura">
                        <div><span>Vitórias</span><strong>${formatNumber(summary.defeatedNpcs)}</strong></div>
                        <div><span>Equipados</span><strong>${formatNumber(summary.equippedItems)}</strong></div>
                        <div><span>Na bolsa</span><strong>${formatNumber(summary.storedItems)}</strong></div>
                        <div><span>Ouro</span><strong>${formatNumber(summary.goldCoins)}</strong></div>
                        <div class="journey-citizenship"><span>Cidadania</span><strong>${escapeHtml(summary.citizenship || "Sem cidadania")}</strong></div>
                    </div>
                </section>
                ${finalLoadout}
                <footer class="journey-recap-footer">
                    <p>Uma nova linha do tempo começa do zero. Guarde esta marca e tente superá-la.</p>
                    <div class="journey-recap-actions">
                        <button type="button" class="journey-share-button" data-journey-share>Compartilhar resultado</button>
                        <button type="button" class="journey-finish-button" data-journey-finish>Encerrar jornada</button>
                    </div>
                    <span class="journey-share-status" aria-live="polite"></span>
                </footer>
            </article>
        `;

        recap.classList.remove("hidden");
        recap.setAttribute("role", "dialog");
        recap.setAttribute("aria-modal", "true");
        recap.setAttribute("aria-labelledby", "journey-recap-title");
        recap.setAttribute("aria-hidden", "false");
        document.body.classList.add("journey-recap-open");
        recap.querySelector("[data-journey-share]")?.addEventListener("click", JourneyRecapView.share);
        recap.querySelector("[data-journey-finish]")?.addEventListener("click", JourneyRecapView.finish);
        recap.querySelector("[data-journey-finish]")?.focus();
    },

    share: async (event) => {
        const button = event.currentTarget;
        const status = $("#journey-recap .journey-share-status");
        if (!JourneyRecapView.summary || !button) return;

        button.disabled = true;
        button.textContent = "Preparando imagem...";
        try {
            const blob = await JourneyRecapView.createShareImage(JourneyRecapView.summary);
            const file = new File([blob], "chat-rp-jornada.png", { type: "image/png" });
            const shareData = {
                title: "Marca da jornada — ChatRP",
                text: `${JourneyRecapView.summary.name} alcançou ${formatNumber(JourneyRecapView.summary.score)} pontos em ChatRP.`,
                files: [file],
            };

            if (navigator.share && (!navigator.canShare || navigator.canShare(shareData))) {
                await navigator.share(shareData);
                if (status) status.textContent = "Resumo compartilhado.";
            } else {
                const url = URL.createObjectURL(blob);
                const link = document.createElement("a");
                link.href = url;
                link.download = file.name;
                document.body.appendChild(link);
                link.click();
                link.remove();
                URL.revokeObjectURL(url);
                if (status) status.textContent = "Imagem da jornada baixada.";
            }
        } catch {
            if (status) status.textContent = "Não foi possível preparar a imagem agora.";
        } finally {
            button.disabled = false;
            button.textContent = "Compartilhar resultado";
        }
    },

    createShareImage: async (summary) => {
        const canvas = document.createElement("canvas");
        canvas.width = 1600;
        canvas.height = 900;
        const context = canvas.getContext("2d");
        if (!context) throw new Error("Canvas unavailable");

        await document.fonts?.ready;

        const roundedRect = (x, y, width, height, radius) => {
            const boundedRadius = Math.min(radius, width / 2, height / 2);
            context.beginPath();
            context.moveTo(x + boundedRadius, y);
            context.arcTo(x + width, y, x + width, y + height, boundedRadius);
            context.arcTo(x + width, y + height, x, y + height, boundedRadius);
            context.arcTo(x, y + height, x, y, boundedRadius);
            context.arcTo(x, y, x + width, y, boundedRadius);
            context.closePath();
        };
        const drawTrackedText = (text, x, y, tracking) => {
            let cursor = x;
            [...text].forEach((character) => {
                context.fillText(character, cursor, y);
                cursor += context.measureText(character).width + tracking;
            });
        };
        const drawFittedName = (name, x, y, maxWidth) => {
            let fontSize = 94;
            do {
                context.font = `600 ${fontSize}px "Sentry Garamond", Georgia, serif`;
                if (context.measureText(name).width <= maxWidth || fontSize <= 58) break;
                fontSize -= 2;
            } while (fontSize > 58);
            context.fillText(name, x, y);
        };

        const gradient = context.createLinearGradient(0, 0, canvas.width, canvas.height);
        gradient.addColorStop(0, "#0a0e0e");
        gradient.addColorStop(0.5, "#141411");
        gradient.addColorStop(1, "#25170f");
        context.fillStyle = gradient;
        context.fillRect(0, 0, canvas.width, canvas.height);

        const aura = context.createRadialGradient(1230, 260, 20, 1230, 260, 580);
        aura.addColorStop(0, "rgba(185, 133, 53, 0.13)");
        aura.addColorStop(1, "rgba(185, 133, 53, 0)");
        context.fillStyle = aura;
        context.fillRect(0, 0, canvas.width, canvas.height);

        context.strokeStyle = "rgba(214, 173, 98, 0.72)";
        context.lineWidth = 4;
        context.strokeRect(34, 34, canvas.width - 68, canvas.height - 68);
        context.strokeStyle = "rgba(214, 173, 98, 0.26)";
        context.lineWidth = 1;
        context.strokeRect(47, 47, canvas.width - 94, canvas.height - 94);

        const portrait = { x: 78, y: 78, width: 460, height: 744 };
        roundedRect(portrait.x, portrait.y, portrait.width, portrait.height, 10);
        context.fillStyle = "#080a09";
        context.fill();
        context.strokeStyle = "rgba(214, 173, 98, 0.42)";
        context.lineWidth = 2;
        context.stroke();

        try {
            const avatar = await new Promise((resolve, reject) => {
                const image = new Image();
                image.onload = () => resolve(image);
                image.onerror = reject;
                image.src = summary.avatar;
            });
            const sourceScale = Math.max(portrait.width / avatar.width, portrait.height / avatar.height);
            const drawnWidth = avatar.width * sourceScale;
            const drawnHeight = avatar.height * sourceScale;
            context.save();
            roundedRect(portrait.x, portrait.y, portrait.width, portrait.height, 10);
            context.clip();
            context.globalAlpha = 0.94;
            context.drawImage(
                avatar,
                portrait.x + (portrait.width - drawnWidth) / 2,
                portrait.y + (portrait.height - drawnHeight) / 2,
                drawnWidth,
                drawnHeight,
            );
            const portraitVignette = context.createLinearGradient(0, portrait.y, 0, portrait.y + portrait.height);
            portraitVignette.addColorStop(0, "rgba(7, 9, 8, 0.2)");
            portraitVignette.addColorStop(0.7, "rgba(7, 9, 8, 0)");
            portraitVignette.addColorStop(1, "rgba(7, 9, 8, 0.74)");
            context.globalAlpha = 1;
            context.fillStyle = portraitVignette;
            context.fillRect(portrait.x, portrait.y, portrait.width, portrait.height);
            context.restore();
        } catch {
            // The result remains useful even when the avatar cannot be loaded.
        }

        context.fillStyle = "#d6ad62";
        context.font = "600 21px \"Sentry Cinzel\", Georgia, serif";
        drawTrackedText("CRÔNICAS ENCERRADAS", 618, 136, 4);
        context.fillStyle = "#f0dfb8";
        drawFittedName(String(summary.name), 618, 244, 690);
        context.fillStyle = "rgba(234, 217, 180, 0.78)";
        context.font = "500 31px \"Sentry Garamond\", Georgia, serif";
        context.fillText("O registro de uma jornada que deixou suas marcas.", 620, 294);

        context.strokeStyle = "rgba(214, 173, 98, 0.3)";
        context.lineWidth = 1;
        context.beginPath();
        context.moveTo(618, 332);
        context.lineTo(1514, 332);
        context.stroke();

        roundedRect(618, 376, 898, 220, 8);
        context.fillStyle = "rgba(11, 13, 12, 0.72)";
        context.fill();
        context.strokeStyle = "rgba(214, 173, 98, 0.24)";
        context.stroke();
        context.fillStyle = "#b98535";
        context.font = "600 18px \"Sentry Cinzel\", Georgia, serif";
        drawTrackedText("MARCA DA JORNADA", 658, 425, 2.5);
        context.fillStyle = "#f0c978";
        context.font = "600 112px \"Sentry Garamond\", Georgia, serif";
        context.fillText(formatNumber(summary.score), 654, 522);
        context.fillStyle = "rgba(234, 217, 180, 0.76)";
        context.font = "500 26px \"Sentry Garamond\", Georgia, serif";
        context.fillText("pontos conquistados nesta linha do tempo", 658, 570);

        const ledger = [
            ["NÍVEL", String(summary.progression.level)],
            ["EXPERIÊNCIA", `${formatCompactNumber(summary.progression.experience)} EXP`],
            ["NPCS ABATIDOS", formatNumber(summary.defeatedNpcs)],
            ["OURO", formatNumber(summary.goldCoins)],
        ];
        const ledgerX = 618;
        const ledgerY = 632;
        const ledgerWidth = 898;
        const columnWidth = ledgerWidth / ledger.length;
        context.strokeStyle = "rgba(214, 173, 98, 0.3)";
        context.lineWidth = 1;
        context.beginPath();
        context.moveTo(ledgerX, ledgerY);
        context.lineTo(ledgerX + ledgerWidth, ledgerY);
        context.stroke();
        ledger.forEach(([label, value], index) => {
            const x = ledgerX + index * columnWidth;
            if (index > 0) {
                context.beginPath();
                context.moveTo(x, ledgerY + 25);
                context.lineTo(x, ledgerY + 130);
                context.stroke();
            }
            context.fillStyle = "#a88b55";
            context.font = "600 15px \"Sentry Cinzel\", Georgia, serif";
            drawTrackedText(label, x + 28, ledgerY + 48, 1.5);
            context.fillStyle = "#ead9b4";
            context.font = "600 42px \"Sentry Garamond\", Georgia, serif";
            context.fillText(value, x + 28, ledgerY + 102);
        });

        context.fillStyle = "rgba(234, 217, 180, 0.7)";
        context.font = "italic 500 27px \"Sentry Garamond\", Georgia, serif";
        context.fillText("Que a próxima jornada encontre sua lâmina mais preparada.", 620, 808);

        return new Promise((resolve, reject) => {
            canvas.toBlob((blob) => blob ? resolve(blob) : reject(new Error("Image generation failed")), "image/png");
        });
    },

    finish: () => {
        SessionStore.clear();
        window.location.href = "/";
    },
};

const restartSession = () => {
    JourneyRecapView.open();
};

const LoadingState = {
    set: (state) => {
        const loader = $("#loader");
        if (loader) loader.classList.toggle("hidden", !state);

        document.querySelectorAll("form button, form input").forEach((node) => {
            node.disabled = state || TimelineEndView.locked;
        });
        const inventoryTrigger = $("#player-inventory-trigger");
        if (inventoryTrigger) {
            inventoryTrigger.disabled = state
                || TimelineEndView.locked
                || Boolean($("#conversation")?.classList.contains("is-encounter-pending"));
        }
    },
};

const setLoading = (state) => LoadingState.set(state);

const handleSessionEnd = (body) => {
    if (!body.sessionEnded) return;

    if (body.combatSummary?.playerDied || body.theftSummary?.playerDied) {
        JourneyRecapView.remember(body.journeySummary);
        TimelineEndView.lock();
        SoundtrackController.raiseForTimelineEnd();
        showDeathPanel();
        return;
    }

    appendMessage("sentinel", "*A linha do tempo se desfaz. Um novo inicio aguarda.*");
};

const sendConversationAction = async (npcId, endpoint, payload) => {
    const sessionId = SessionStore.requireOrRedirect();
    if (!sessionId) return;

    if (EquipmentView.latest?.npcDead && endpoint !== "steal") {
        appendDeadNpcNotice();
        return;
    }

    setLoading(true);
    try {
        const body = await ApiClient.sendConversationAction(sessionId, npcId, endpoint, payload);
        renderPlayerProgression(body.playerProgression);
        appendCombatSummary(body.combatSummary);
        appendMessage("sentinel", body.answer ?? "*Silencio.*");
        await loadEquipmentPanel(npcId);
        handleSessionEnd(body);
        if (body.merchantTrade) {
            MerchantTradeView.applyState(body.merchantTrade);
        }
        if (body.merchantTrade && body.merchantTrade.status !== "OFFERED") {
            setConversationMode("talk");
        }
    } catch {
        appendMessage(
            "sentinel",
            EquipmentView.latest?.npcDead
                ? "*O corpo nao responde. Apenas os pertences ainda podem ser recolhidos.*"
                : "*A voz se perde por um instante.*",
        );
    } finally {
        setLoading(false);
        $("#message")?.focus();
    }
};

const sendStealAction = async (npcId, slot, message = "", confirmed = false) => {
    const sessionId = SessionStore.requireOrRedirect();
    if (!sessionId) return;

    setLoading(true);
    try {
        const body = await ApiClient.steal(sessionId, npcId, slot, message, confirmed);
        if (body.equipmentConfirmation) {
            setLoading(false);
            const accepted = await confirmEquipmentReplacement(body.equipmentConfirmation);
            if (accepted) {
                await sendStealAction(npcId, slot, message, true);
            }
            return;
        }

        appendTheftSummary(body.theftSummary);
        if (body.theftSummary?.success) {
            appendTheftSuccessCard(body.theftSummary, body.answer);
        } else {
            appendMessage("sentinel", body.answer ?? "*O saque falha.*");
        }

        if (body.equipment) {
            EquipmentView.renderPanels(body.equipment);
        } else {
            await loadEquipmentPanel(npcId);
        }

        handleSessionEnd(body);
    } catch {
        appendMessage("sentinel", "*Seus dedos hesitam antes do saque.*");
    } finally {
        setLoading(false);
        $("#message")?.focus();
    }
};

const claimLootAction = async (npcId, slot, itemName, confirmed = false) => {
    const sessionId = SessionStore.requireOrRedirect();
    if (!sessionId) return;

    setLoading(true);
    try {
        const body = await ApiClient.claimLoot(sessionId, npcId, slot, confirmed);
        if (body.equipmentConfirmation) {
            setLoading(false);
            const accepted = await confirmEquipmentReplacement(body.equipmentConfirmation);
            if (accepted) {
                await claimLootAction(npcId, slot, itemName, true);
            }
            return;
        }

        if (body.equipment) EquipmentView.renderPanels(body.equipment);
        if (body.claimedItem) {
            appendTheftSuccessCard(
                { stolenItem: body.claimedItem },
                `*Voce recolhe ${body.claimedItem.name} como loot do inimigo derrotado.*`,
            );
        }
    } catch {
        appendMessage("sentinel", "*Nao ha loot disponivel neste slot.*");
    } finally {
        setLoading(false);
        $("#message")?.focus();
    }
};

let setConversationMode = () => {};

const appendDeadNpcNotice = () => {
    appendMessage("sentinel", "*O NPC esta morto. Falar e atacar ja nao mudam esta cena; escolha um item na lateral para saquear.*");
    setConversationMode("steal");
};

const setupAdventurerRankings = () => {
    const trigger = $("#adventurer-rankings-trigger");
    const overlay = $("#adventurer-rankings-overlay");
    const close = $("#adventurer-rankings-close");
    const content = $("#adventurer-rankings-content");
    const tabs = [...document.querySelectorAll("[data-ranking-tab]")];
    if (!trigger || !overlay || !close || !content || tabs.length === 0) return;

    const cache = new Map();
    let activeTab = "best";
    let requestSequence = 0;

    const formatJourneyDate = (value) => {
        const date = new Date(value);
        if (Number.isNaN(date.getTime())) return "Data não informada";
        return `${date.toLocaleDateString("pt-BR")} às ${date.toLocaleTimeString("pt-BR", {
            hour: "2-digit",
            minute: "2-digit",
        })}`;
    };

    const renderLoading = () => {
        content.innerHTML = `
            <div class="adventurer-rankings-loading" aria-label="Carregando aventureiros">
                ${Array.from({ length: 4 }, () => `
                    <div class="adventurer-ranking-skeleton" aria-hidden="true">
                        <span></span><span></span><span></span>
                    </div>
                `).join("")}
            </div>
        `;
    };

    const renderEmpty = () => {
        content.innerHTML = `
            <div class="adventurer-rankings-state">
                <span class="adventurer-rankings-state-mark" aria-hidden="true">◇</span>
                <strong>Nenhuma crônica registrada</strong>
                <p>As jornadas aparecerão aqui depois que um aventureiro encontrar o fim de sua linha do tempo.</p>
            </div>
        `;
    };

    const renderError = () => {
        content.innerHTML = `
            <div class="adventurer-rankings-state is-error">
                <span class="adventurer-rankings-state-mark" aria-hidden="true">!</span>
                <strong>As crônicas não puderam ser abertas</strong>
                <p>Tente consultar os registros novamente.</p>
                <button type="button" class="adventurer-rankings-retry">Tentar novamente</button>
            </div>
        `;
        content.querySelector(".adventurer-rankings-retry")?.addEventListener("click", () => load(true));
    };

    const renderRecords = (records) => {
        if (!Array.isArray(records) || records.length === 0) {
            renderEmpty();
            return;
        }

        content.innerHTML = `
            <div class="adventurer-ranking-list" role="list">
                ${records.slice(0, 10).map((record, index) => {
                    const position = index + 1;
                    const bestRank = activeTab === "best";
                    const rankClass = bestRank && position <= 3 ? ` is-top-${position}` : "";
                    const positionMarkup = bestRank
                        ? `<span class="adventurer-ranking-position" aria-label="Posição ${position}">${position}</span>`
                        : `<span class="adventurer-ranking-record-mark" aria-hidden="true">✦</span>`;
                    return `
                        <article class="adventurer-ranking-row${rankClass}" role="listitem">
                            ${positionMarkup}
                            <img class="adventurer-ranking-avatar" src="${escapeHtml(record.avatar)}" alt="Avatar de ${escapeHtml(record.name)}" loading="lazy">
                            <div class="adventurer-ranking-identity">
                                <strong title="${escapeHtml(record.name)}">${escapeHtml(record.name)}</strong>
                                <time datetime="${escapeHtml(record.journeyEndedAt)}">${escapeHtml(formatJourneyDate(record.journeyEndedAt))}</time>
                            </div>
                            <dl class="adventurer-ranking-metrics">
                                <div><dt>Nível</dt><dd>${formatNumber(record.level)}</dd></div>
                                <div><dt>Experiência</dt><dd>${formatNumber(record.experience)}</dd></div>
                                <div class="is-score"><dt>Marca</dt><dd>${formatNumber(record.journeyScore)}</dd></div>
                                <div><dt>Ouro</dt><dd>${formatNumber(record.gold)}</dd></div>
                            </dl>
                        </article>
                    `;
                }).join("")}
            </div>
        `;
    };

    const load = async (force = false) => {
        const requestedTab = activeTab;
        const requestId = ++requestSequence;
        if (!force && cache.has(requestedTab)) {
            renderRecords(cache.get(requestedTab));
            return;
        }

        renderLoading();
        try {
            const records = requestedTab === "best"
                ? await ApiClient.bestAdventurers()
                : await ApiClient.recentAdventurers();
            if (requestId !== requestSequence || requestedTab !== activeTab) return;
            cache.set(requestedTab, records);
            renderRecords(records);
        } catch {
            if (requestId === requestSequence && requestedTab === activeTab) renderError();
        }
    };

    const selectTab = (tab) => {
        activeTab = tab;
        tabs.forEach((button) => {
            const selected = button.dataset.rankingTab === tab;
            button.classList.toggle("active", selected);
            button.setAttribute("aria-selected", String(selected));
        });
        load();
    };

    const open = () => {
        overlay.classList.remove("hidden");
        overlay.setAttribute("aria-hidden", "false");
        document.body.classList.add("has-open-adventurer-rankings");
        close.focus();
        load(true);
    };

    const dismiss = () => {
        requestSequence += 1;
        overlay.classList.add("hidden");
        overlay.setAttribute("aria-hidden", "true");
        document.body.classList.remove("has-open-adventurer-rankings");
        trigger.focus();
    };

    trigger.addEventListener("click", open);
    close.addEventListener("click", dismiss);
    overlay.addEventListener("click", (event) => {
        if (event.target === overlay) dismiss();
    });
    document.addEventListener("keydown", (event) => {
        if (overlay.classList.contains("hidden")) return;
        if (event.key === "Escape") dismiss();
    });
    tabs.forEach((button, index) => {
        button.addEventListener("click", () => selectTab(button.dataset.rankingTab));
        button.addEventListener("keydown", (event) => {
            if (!['ArrowLeft', 'ArrowRight'].includes(event.key)) return;
            event.preventDefault();
            const direction = event.key === 'ArrowRight' ? 1 : -1;
            const next = tabs[(index + direction + tabs.length) % tabs.length];
            next.focus();
            selectTab(next.dataset.rankingTab);
        });
    });
};

const setupCharacterCreation = () => {
    const form = $("#character-form");
    if (!form) return;

    const fields = ["attack", "defense", "agility", "wisdom"].map((id) => $(`#${id}`));
    const name = $("#character-name");
    const nameFeedback = $("#character-name-feedback");
    const avatar = $("#player-avatar");
    const avatarPreviewLayers = [
        $("#creation-avatar-preview-primary"),
        $("#creation-avatar-preview-secondary"),
    ];
    const avatarPreview = $(".creation-avatar-preview");
    const avatarChoice = $(".avatar-choice");
    let activeAvatarPreview = -1;
    const remaining = $("#remaining-points");
    const message = $("#creation-message");
    const button = $("#start-session");
    const clampAttribute = (field) => {
        const value = Number(field.value || 0);
        field.value = String(Math.min(Math.max(value, 0), 10));
    };

    const validateCharacterName = (rawName) => {
        const value = rawName.trim();
        if (!value) return { valid: false, message: "Dê um nome ao seu personagem." };
        if (!/^\p{Lu}/u.test(value)) return { valid: false, message: "O nome deve começar com letra maiúscula." };
        if (![...value].every((character) => /\p{L}/u.test(character) || character === " " || character === "-")) {
            return { valid: false, message: "Use apenas letras, hífen e no máximo um espaço." };
        }
        if ((value.match(/ /g) || []).length > 1) {
            return { valid: false, message: "O nome pode ter apenas um espaço." };
        }
        if (/(.)\1{2,}/u.test(value.toLocaleLowerCase("pt-BR"))) {
            return { valid: false, message: "Evite repetir o mesmo caractere três ou mais vezes." };
        }
        return { valid: true, message: "Nome pronto para a jornada." };
    };

    const update = () => {
        fields.forEach(clampAttribute);
        const total = fields.reduce((sum, field) => sum + Number(field.value || 0), 0);
        const left = Math.max(10 - total, 0);
        const attributesReady = total === 10;
        const avatarReady = Boolean(avatar.value);
        const nameValidation = validateCharacterName(name.value);
        const nameReady = nameValidation.valid;
        const showNameError = Boolean(name.value.trim()) && !nameReady;
        remaining.textContent = String(left);
        button.disabled = !attributesReady || !avatarReady || !nameReady;
        name.classList.toggle("is-invalid", showNameError);
        name.setAttribute("aria-invalid", String(showNameError));
        nameFeedback.textContent = nameValidation.message;
        nameFeedback.classList.toggle("is-error", showNameError);
        nameFeedback.classList.toggle("is-valid", nameReady);
        message.textContent = !attributesReady
            ? "Distribua exatamente 10 pontos."
            : !avatarReady
                ? "Escolha um avatar para sua jornada."
                : !nameReady
                    ? "Dê um nome ao seu personagem."
                    : "A jornada pode comecar.";
        message.classList.toggle("ready", !button.disabled);
    };

    const showAvatarPreview = (source) => {
        if (!source) return;

        avatarPreview?.classList.add("is-visible");
        const currentLayer = activeAvatarPreview >= 0 ? avatarPreviewLayers[activeAvatarPreview] : null;
        const nextLayerIndex = activeAvatarPreview < 0 ? 0 : activeAvatarPreview === 0 ? 1 : 0;
        const nextLayer = avatarPreviewLayers[nextLayerIndex];
        if (!nextLayer || currentLayer?.getAttribute("src") === source) return;

        nextLayer.setAttribute("src", source);
        nextLayer.classList.add("is-active");
        currentLayer?.classList.remove("is-active");
        activeAvatarPreview = nextLayerIndex;
    };

    const hideAvatarPreviewOutsideChoice = (event) => {
        if (!avatarChoice?.contains(event.target)) {
            avatarPreview?.classList.remove("is-visible");
        }
    };

    document.querySelectorAll("[data-avatar]").forEach((option) => option.addEventListener("click", () => {
        avatar.value = option.dataset.avatar;
        showAvatarPreview(option.querySelector("img")?.getAttribute("src"));
        document.querySelectorAll("[data-avatar]").forEach((node) => {
            const selected = node === option;
            node.classList.toggle("active", selected);
            node.setAttribute("aria-pressed", String(selected));
        });
        update();
    }));

    document.addEventListener("pointerdown", hideAvatarPreviewOutsideChoice);
    document.addEventListener("focusin", hideAvatarPreviewOutsideChoice);

    [...fields, name].forEach((field) => field.addEventListener("input", update));
    document.querySelectorAll("[data-attribute-step]").forEach((control) => {
        control.addEventListener("click", () => {
            const field = $(`#${control.dataset.target}`);
            if (!field) return;

            const step = Number(control.dataset.attributeStep || 0);
            field.value = String(Math.min(Math.max(Number(field.value || 0) + step, 0), 10));
            field.dispatchEvent(new Event("input", { bubbles: true }));
        });
    });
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
            avatar: avatar.value,
        };

        try {
            const created = await ApiClient.createSession(payload);
            SessionStore.set(created.sessionId);
            window.location.href = "/npcs";
        } catch {
            message.textContent = "A linha do tempo nao se firmou. Revise seus atributos.";
            button.disabled = false;
        }
    });
};

const setupSmallScreenNotice = () => {
    const notice = $("#mobile-screen-notice");
    const close = $("#mobile-screen-notice-close");
    const smallScreenNoticeSeenKey = "chatrp-small-screen-notice-seen";
    const smallScreenQuery = window.matchMedia("(max-width: 640px)");
    if (!notice || !close || !smallScreenQuery.matches) return;

    const hasSeenNotice = () => {
        try {
            return localStorage.getItem(smallScreenNoticeSeenKey) === "true";
        } catch {
            return false;
        }
    };
    const rememberNotice = () => {
        try {
            localStorage.setItem(smallScreenNoticeSeenKey, "true");
        } catch {
            // The notice remains non-blocking even when browser storage is unavailable.
        }
    };
    const dismiss = () => {
        notice.classList.remove("is-visible");
        notice.setAttribute("aria-hidden", "true");
        rememberNotice();
    };
    const reveal = () => {
        if (!smallScreenQuery.matches || hasSeenNotice()) return;

        notice.classList.add("is-visible");
        notice.setAttribute("aria-hidden", "false");
        rememberNotice();
    };

    if (hasSeenNotice()) return;

    document.addEventListener("pointerdown", reveal, { once: true, capture: true });
    document.addEventListener("keydown", reveal, { once: true, capture: true });
    close.addEventListener("click", dismiss);
};

const setupNpcSelection = () => {
    const cards = document.querySelectorAll(".npc-card");
    if (cards.length === 0) return;

    cards.forEach((card) => {
        card.addEventListener("click", async (event) => {
            if (window.__mapDragSuppressClick) {
                event.preventDefault();
                return;
            }

            const sessionId = SessionStore.requireOrRedirect();
            if (!sessionId) {
                event.preventDefault();
                return;
            }

            event.preventDefault();
            await ApiClient.selectNpc(sessionId, card.dataset.npcId);
            window.location.href = card.href;
        });
    });
};

const RegionTravelTransition = {
    show: ({ destination, detail }) => {
        const overlay = document.createElement("div");
        overlay.className = "region-travel-overlay";
        overlay.innerHTML = `
            <div class="region-travel-card">
                <span class="eyebrow">Viajando para</span>
                <strong>${escapeHtml(destination)}</strong>
                <p>${escapeHtml(detail)}</p>
            </div>
        `;
        document.body.appendChild(overlay);
        window.requestAnimationFrame(() => overlay.classList.add("is-visible"));
        window.setTimeout(() => overlay.classList.add("is-leaving"), 1600);
    },
};

const setupRegionTravel = () => {
    const cards = document.querySelectorAll(".region-card, .map-route-back, .house-return-button");
    if (cards.length === 0) return;

    cards.forEach((card) => {
        card.addEventListener("click", (event) => {
            if (window.__mapDragSuppressClick) {
                event.preventDefault();
                return;
            }

            event.preventDefault();
            const destination = card.href;
            const regionName = card.dataset.regionTravelName || card.querySelector("h2")?.textContent?.trim() || "regiao";
            RegionTravelTransition.show({
                destination: regionName,
                detail: "A rota se abre adiante.",
            });
            SoundtrackController.fadeOut(900);
            window.setTimeout(() => {
                window.location.href = destination;
            }, 2000);
        });
    });
};

const RandomEncounterController = {
    regionSlug: null,
    overlay: null,
    active: false,
    closing: false,
    sceneStrikeDirection: 1,
    requestInFlight: false,
    latestEncounter: null,
    idleTimers: [],
    idleDelays: [3000, 6000, 9000],

    init: async () => {
        const screen = document.querySelector(".npc-screen[data-region-slug]");
        if (!screen) return;

        RandomEncounterController.regionSlug = screen.dataset.regionSlug;
        RandomEncounterController.bindNavigationGuard();
        RandomEncounterController.scheduleIdleAttempts();

        ["pointerdown", "keydown", "wheel"].forEach((eventName) => {
            screen.addEventListener(eventName, RandomEncounterController.noteActivity, { passive: true });
        });

        const sessionId = SessionStore.get();
        if (!sessionId) return;
        try {
            const response = await ApiClient.loadActiveRandomEncounter(sessionId);
            if (response.journeySummary) {
                RandomEncounterController.clearIdleAttempts();
                JourneyRecapView.remember(response.journeySummary);
                SoundtrackController.raiseForTimelineEnd();
                JourneyRecapView.open();
                return;
            }
            if (response.triggered && response.encounter) {
                RandomEncounterController.open(response.encounter);
            }
        } catch {
            // Exploration remains available if encounter recovery is temporarily unavailable.
        }
    },

    noteActivity: () => {
        if (RandomEncounterController.active) return;
        RandomEncounterController.scheduleIdleAttempts();
    },

    scheduleIdleAttempts: () => {
        RandomEncounterController.clearIdleAttempts();
        if (RandomEncounterController.active) return;
        RandomEncounterController.idleTimers = RandomEncounterController.idleDelays.map((delay) =>
            window.setTimeout(() => RandomEncounterController.attempt("IDLE"), delay),
        );
    },

    clearIdleAttempts: () => {
        RandomEncounterController.idleTimers.forEach(window.clearTimeout);
        RandomEncounterController.idleTimers = [];
    },

    canAttempt: () => {
        if (RandomEncounterController.active || RandomEncounterController.requestInFlight) return false;
        if (document.visibilityState !== "visible") return false;
        return !document.querySelector(
            ".house-purchase-modal, .player-profile-modal, .inventory-modal, .region-travel-overlay",
        );
    },

    attempt: async (source) => {
        if (!RandomEncounterController.canAttempt()) return;
        const sessionId = SessionStore.get();
        if (!sessionId || !RandomEncounterController.regionSlug) return;

        RandomEncounterController.requestInFlight = true;
        try {
            const response = await ApiClient.attemptRandomEncounter(
                sessionId,
                RandomEncounterController.regionSlug,
                source,
            );
            if (response.triggered && response.encounter) {
                RandomEncounterController.open(response.encounter);
            }
        } catch {
            // A failed ambient roll must never interrupt map exploration.
        } finally {
            RandomEncounterController.requestInFlight = false;
        }
    },

    onMapMovement: () => {
        RandomEncounterController.noteActivity();
        RandomEncounterController.attempt("MOVEMENT");
    },

    bindNavigationGuard: () => {
        document.addEventListener("click", (event) => {
            if (!RandomEncounterController.active) return;
            const navigation = event.target?.closest?.(
                ".sentry-topbar a, .npc-card, .house-map-card, #player-profile-trigger, #player-inventory-trigger",
            );
            if (!navigation) return;
            event.preventDefault();
            event.stopImmediatePropagation();
        }, true);
    },

    open: (encounter) => {
        RandomEncounterController.active = encounter.outcome === "ACTIVE";
        RandomEncounterController.closing = false;
        RandomEncounterController.clearIdleAttempts();
        document.body.classList.add("wild-encounter-open");
        document.querySelector(".npc-screen")?.classList.add("has-wild-encounter");
        SoundtrackController.fadeTo?.(0.09, 420);

        if (!RandomEncounterController.overlay) {
            const overlay = document.createElement("div");
            overlay.className = "wild-encounter-overlay";
            overlay.addEventListener("click", RandomEncounterController.handleAction);
            document.body.appendChild(overlay);
            RandomEncounterController.overlay = overlay;
        }
        RandomEncounterController.render(encounter, true);
    },

    outcomeCopy: (encounter) => ({
        VICTORY: {
            eyebrow: "Vitória na mata",
            title: `${encounter.monsterName} derrotado`,
            detail: `A trilha volta a respirar. Você recebeu ${encounter.experienceGained} EXP.`,
            action: "Examinar cadáver",
        },
        FLED: {
            eyebrow: "Fuga bem-sucedida",
            title: "Você rompeu o cerco",
            detail: "As presas desaparecem na mata, mas os olhos ainda o acompanham.",
            action: "Seguir adiante",
        },
        DEFEAT: {
            eyebrow: "Derrota",
            title: "Sua jornada chegou ao fim",
            detail: "",
            action: "Ver fim da jornada",
        },
    })[encounter.outcome],

    actionMarkup: (encounter) => `
        <div class="wild-encounter-actions" aria-label="Ações de combate">
            <button type="button" data-encounter-action="ATTACK">
                <span aria-hidden="true">&#9876;</span><strong>Atacar</strong><small>Desferir um golpe direto</small>
            </button>
            <button type="button" data-encounter-action="DEFEND">
                <span aria-hidden="true">&#9670;</span><strong>Defender</strong><small>Reduzir o próximo dano em 50%</small>
            </button>
            <button type="button" data-encounter-action="FLEE">
                <span aria-hidden="true">&#8599;</span><strong>Tentar fugir</strong><small>${encounter.fleeChancePercent}% de chance</small>
            </button>
        </div>
    `,

    resolutionMarkup: (encounter) => {
        const outcomeCopy = RandomEncounterController.outcomeCopy(encounter);
        const actions = encounter.outcome === "VICTORY"
            ? `
                <div class="wild-encounter-resolution-actions">
                    <button type="button" class="wild-encounter-skip-loot" data-encounter-leave>Seguir adiante</button>
                    <button type="button" class="wild-encounter-open-loot" data-encounter-loot>Examinar cadáver</button>
                </div>
            `
            : `<button type="button" data-encounter-resolve="${escapeHtml(encounter.outcome)}">${escapeHtml(outcomeCopy.action)}</button>`;
        return `
            <div class="wild-encounter-resolution">
                <div>
                    <span>${escapeHtml(outcomeCopy.eyebrow)}</span>
                    <h2>${escapeHtml(outcomeCopy.title)}</h2>
                    ${outcomeCopy.detail ? `<p>${escapeHtml(outcomeCopy.detail)}</p>` : ""}
                </div>
                ${actions}
            </div>
        `;
    },

    lootMarkup: (encounter) => {
        const loot = encounter.loot ?? [];
        const itemCount = loot.reduce((total, item) => total + Number(item.quantity ?? 1), 0);
        const items = loot.map((item) => `
            <article class="wild-loot-item rarity-${escapeHtml(item.rarity).toLowerCase()}">
                <figure>${item.icon ? `<img src="${escapeHtml(item.icon)}" alt="">` : `<span aria-hidden="true">◇</span>`}</figure>
                <div>
                    <span>${escapeHtml(item.rarity)} · ${escapeHtml(item.category)}</span>
                    <strong>${escapeHtml(item.name)}</strong>
                    ${Number(item.goldValue) > 0 ? `<small class="wild-loot-value">${formatNumber(item.goldValue)} ouro</small>` : ""}
                </div>
                ${Number(item.quantity ?? 1) > 1 ? `<b aria-label="Quantidade ${Number(item.quantity)}">×${Number(item.quantity)}</b>` : ""}
            </article>
        `).join("");
        const hasLoot = itemCount > 0;
        const actions = hasLoot
            ? `
                <div class="wild-loot-actions">
                    <button type="button" class="wild-loot-leave" data-encounter-loot-choice="LEAVE">Deixar para trás</button>
                    <button type="button" class="wild-loot-collect" data-encounter-loot-choice="COLLECT">Recolher espólios</button>
                </div>
            `
            : `<button type="button" class="wild-loot-continue" data-encounter-loot-choice="LEAVE">Seguir adiante</button>`;
        return `
            <section class="wild-encounter-loot" aria-labelledby="wild-loot-title">
                <div class="wild-loot-heading">
                    <span>Espólios encontrados</span>
                    <strong id="wild-loot-title">${itemCount > 0 ? `${itemCount} ${itemCount === 1 ? "item" : "itens"}` : "Nada encontrado"}</strong>
                </div>
                <div class="wild-loot-items${loot.length === 0 ? " is-empty" : ""}">
                    ${items || `<p><span aria-hidden="true">◇</span> Desta vez, a criatura não carregava nada de valor.</p>`}
                </div>
                ${actions}
            </section>
        `;
    },

    mount: (encounter) => {
        const overlay = RandomEncounterController.overlay;
        if (!overlay) return;
        const terminal = encounter.outcome !== "ACTIVE";
        const outcomeCopy = RandomEncounterController.outcomeCopy(encounter);
        const heading = terminal
            ? outcomeCopy.eyebrow
            : `Um ${encounter.monsterName.toLowerCase()} aparece`;

        overlay.innerHTML = `
            <section
                class="wild-encounter-dialog${terminal ? " is-resolved" : ""}"
                role="dialog"
                aria-modal="true"
                aria-labelledby="wild-encounter-title"
                aria-describedby="wild-encounter-description"
                data-encounter-monster="${escapeHtml(encounter.monsterId)}"
                data-player-life="${encounter.playerLife}"
                data-monster-life="${encounter.monsterLife}"
            >
                <header class="wild-encounter-header">
                    <div class="wild-encounter-brand">
                        <span class="wild-encounter-mark" aria-hidden="true">&#9876;</span>
                        <div>
                            <span>Combate selvagem</span>
                            <strong id="wild-encounter-title" data-encounter-heading>${escapeHtml(heading)}</strong>
                        </div>
                    </div>
                </header>
                <div class="wild-encounter-status">
                    <article class="combatant-card player-combatant">
                        <img src="${escapeHtml(encounter.playerAvatar)}" alt="Avatar de ${escapeHtml(encounter.playerName)}">
                        <div>
                            <span>Viajante</span>
                            <strong>${escapeHtml(encounter.playerName)}</strong>
                            <div class="wild-life-line">
                                <i><b data-player-life-bar></b></i>
                                <small data-player-life></small>
                            </div>
                        </div>
                    </article>
                    <span class="wild-encounter-versus" aria-hidden="true">VS</span>
                    <article class="combatant-card monster-combatant">
                        <div>
                            <span>Predador de Triplex Pharum</span>
                            <strong>${escapeHtml(encounter.monsterName)}</strong>
                            <div class="wild-life-line">
                                <i><b data-monster-life-bar></b></i>
                                <small data-monster-life></small>
                            </div>
                        </div>
                        <img src="${escapeHtml(encounter.avatar)}" alt="Avatar de ${escapeHtml(encounter.monsterName)}">
                    </article>
                </div>
                <figure class="wild-encounter-scene">
                    <img src="${escapeHtml(encounter.combatImage)}" alt="Um viajante enfrenta ${escapeHtml(encounter.monsterName)} nas matas">
                    <span class="wild-encounter-defeat-wash" aria-hidden="true"></span>
                    <figcaption>
                        <span>${escapeHtml(encounter.region)}</span>
                        <p id="wild-encounter-description">${escapeHtml(encounter.description)}</p>
                    </figcaption>
                </figure>
                <section class="wild-encounter-console">
                    <div class="wild-encounter-log">
                        <div><span>Registro do confronto</span><small>Turnos recentes</small></div>
                        <ol aria-live="polite"></ol>
                    </div>
                    <div class="wild-encounter-decision" data-outcome="${escapeHtml(encounter.outcome)}">
                        ${terminal
                            ? RandomEncounterController.resolutionMarkup(encounter)
                            : RandomEncounterController.actionMarkup(encounter)}
                    </div>
                </section>
                <p class="wild-encounter-awaiting" data-encounter-awaiting>
                    ${terminal ? "O encontro foi resolvido." : "Seu jogo aguarda sua decisão."}
                </p>
            </section>
        `;
        RandomEncounterController.appendLogEntries(encounter.log ?? [], false);
    },

    appendLogEntries: (entries, animate = true) => {
        const list = RandomEncounterController.overlay?.querySelector(".wild-encounter-log ol");
        if (!list) return;

        const entryKey = (entry) => `${entry.tone}:${entry.message}`;
        const renderedKeys = [...list.children].map((item) => item.dataset.logKey);
        const nextKeys = entries.map(entryKey);
        const preservesPrefix = renderedKeys.every((key, index) => key === nextKeys[index]);
        if (!preservesPrefix || renderedKeys.length > nextKeys.length) list.replaceChildren();

        entries.slice(list.children.length).forEach((entry) => {
            const item = document.createElement("li");
            item.className = `tone-${entry.tone.toLowerCase()}${animate ? " is-new" : ""}`;
            item.dataset.logKey = entryKey(entry);
            item.innerHTML = `<span aria-hidden="true"></span><p>${escapeHtml(entry.message)}</p>`;
            list.appendChild(item);
        });
        list.scrollTop = list.scrollHeight;
    },

    pulseDamage: (card) => {
        if (!card) return;
        card.classList.remove("took-damage");
        void card.offsetWidth;
        card.classList.add("took-damage");
        window.setTimeout(() => card.classList.remove("took-damage"), 320);
    },

    pulseScene: () => {
        if (window.matchMedia?.("(prefers-reduced-motion: reduce)").matches) return;
        const image = RandomEncounterController.overlay?.querySelector(".wild-encounter-scene img");
        if (!image?.animate) return;

        image.getAnimations?.()
            .find((animation) => animation.id === "wild-encounter-strike")
            ?.cancel();
        const horizontalShift = RandomEncounterController.sceneStrikeDirection * 1.45;
        RandomEncounterController.sceneStrikeDirection *= -1;
        const animation = image.animate(
            [
                {
                    transform: "scale(1.015) translate3d(0, 0, 0)",
                    filter: "saturate(.88) contrast(1.04) brightness(.94)",
                },
                {
                    transform: `scale(1.052) translate3d(${horizontalShift}%, -.8%, 0)`,
                    filter: "saturate(.96) contrast(1.06) brightness(1)",
                    offset: .42,
                },
                {
                    transform: "scale(1.015) translate3d(0, 0, 0)",
                    filter: "saturate(.88) contrast(1.04) brightness(.94)",
                },
            ],
            {
                duration: 420,
                easing: "cubic-bezier(.22, 1, .36, 1)",
            },
        );
        animation.id = "wild-encounter-strike";
    },

    render: (encounter, focusAction = false) => {
        const overlay = RandomEncounterController.overlay;
        if (!overlay) return;

        let dialog = overlay.querySelector(".wild-encounter-dialog");
        if (!dialog || dialog.dataset.encounterMonster !== encounter.monsterId) {
            RandomEncounterController.mount(encounter);
            dialog = overlay.querySelector(".wild-encounter-dialog");
        }
        if (!dialog) return;
        RandomEncounterController.latestEncounter = encounter;

        const previousPlayerLife = Number(dialog.dataset.playerLife);
        const previousMonsterLife = Number(dialog.dataset.monsterLife);
        const playerPercent = Math.max(0, Math.min(100, (encounter.playerLife / Math.max(1, encounter.playerMaxLife)) * 100));
        const monsterPercent = Math.max(0, Math.min(100, (encounter.monsterLife / Math.max(1, encounter.monsterMaxLife)) * 100));
        const terminal = encounter.outcome !== "ACTIVE";
        const outcomeCopy = RandomEncounterController.outcomeCopy(encounter);
        const heading = terminal
            ? outcomeCopy.eyebrow
            : `Um ${encounter.monsterName.toLowerCase()} aparece`;

        dialog.dataset.playerLife = String(encounter.playerLife);
        dialog.dataset.monsterLife = String(encounter.monsterLife);
        dialog.classList.toggle("is-resolved", terminal);
        dialog.querySelector(".wild-encounter-scene")?.classList.toggle(
            "is-monster-defeated",
            encounter.outcome === "VICTORY",
        );
        dialog.querySelector("[data-encounter-heading]").textContent = heading;
        dialog.querySelector("[data-player-life]").textContent = `${encounter.playerLife} / ${encounter.playerMaxLife}`;
        dialog.querySelector("[data-monster-life]").textContent = `${encounter.monsterLife} / ${encounter.monsterMaxLife}`;
        dialog.querySelector("[data-player-life-bar]").style.width = `${playerPercent}%`;
        dialog.querySelector("[data-monster-life-bar]").style.width = `${monsterPercent}%`;
        dialog.querySelector("[data-encounter-awaiting]").textContent =
            terminal ? "O encontro foi resolvido." : "Seu jogo aguarda sua decisão.";

        if (encounter.playerLife < previousPlayerLife) {
            RandomEncounterController.pulseDamage(dialog.querySelector(".player-combatant"));
        }
        if (encounter.monsterLife < previousMonsterLife) {
            RandomEncounterController.pulseDamage(dialog.querySelector(".monster-combatant"));
        }
        RandomEncounterController.appendLogEntries(encounter.log ?? []);

        const decision = dialog.querySelector(".wild-encounter-decision");
        if (decision.dataset.outcome !== encounter.outcome) {
            decision.dataset.outcome = encounter.outcome;
            decision.innerHTML = terminal
                ? RandomEncounterController.resolutionMarkup(encounter)
                : RandomEncounterController.actionMarkup(encounter);
        }
        decision.querySelectorAll("button").forEach((button) => {
            button.disabled = false;
            button.classList.remove("is-resolving");
        });

        window.requestAnimationFrame(() => {
            if (terminal) {
                decision.querySelector("[data-encounter-loot], [data-encounter-leave], [data-encounter-resolve]")?.focus();
            } else if (focusAction) {
                decision.querySelector("[data-encounter-action]")?.focus();
            }
        });
    },

    handleAction: async (event) => {
        const actionButton = event.target.closest("[data-encounter-action]");
        if (actionButton && !actionButton.disabled) {
            const sessionId = SessionStore.get();
            if (!sessionId) return;
            if (actionButton.dataset.encounterAction === "ATTACK") {
                RandomEncounterController.pulseScene();
            }
            actionButton.classList.add("is-resolving");
            RandomEncounterController.overlay.querySelectorAll("button").forEach((button) => { button.disabled = true; });
            try {
                const response = await ApiClient.actInRandomEncounter(sessionId, actionButton.dataset.encounterAction);
                if (response.playerProgression) {
                    renderPlayerProgression(response.playerProgression);
                }
                InventoryView.sync(response.inventory ?? [], response.itemInventory ?? []);
                if (response.journeySummary) {
                    JourneyRecapView.remember(response.journeySummary);
                    SoundtrackController.raiseForTimelineEnd();
                }
                if (response.encounter) {
                    RandomEncounterController.active = response.encounter.outcome === "ACTIVE";
                    RandomEncounterController.render(response.encounter);
                }
            } catch {
                RandomEncounterController.overlay?.querySelectorAll("button").forEach((button) => { button.disabled = false; });
                actionButton.classList.remove("is-resolving");
            }
            return;
        }

        const lootButton = event.target.closest("[data-encounter-loot]");
        if (lootButton && !lootButton.disabled) {
            const encounter = RandomEncounterController.latestEncounter;
            const decision = lootButton.closest(".wild-encounter-decision");
            if (!encounter || !decision) return;
            lootButton.disabled = true;
            decision.innerHTML = RandomEncounterController.lootMarkup(encounter);
            const itemCount = (encounter.loot ?? []).reduce(
                (total, item) => total + Number(item.quantity ?? 1),
                0,
            );
            const awaiting = RandomEncounterController.overlay?.querySelector("[data-encounter-awaiting]");
            if (awaiting) {
                awaiting.textContent = itemCount > 0
                    ? "Examine o que a criatura deixou antes de decidir."
                    : "Nenhum espólio foi encontrado.";
            }
            window.requestAnimationFrame(() => decision.querySelector("[data-encounter-loot-choice], [data-encounter-resolve]")?.focus());
            return;
        }

        const lootChoiceButton = event.target.closest("[data-encounter-loot-choice], [data-encounter-leave]");
        if (lootChoiceButton && !lootChoiceButton.disabled) {
            const sessionId = SessionStore.get();
            const encounter = RandomEncounterController.latestEncounter;
            const decision = lootChoiceButton.closest(".wild-encounter-decision");
            const choice = lootChoiceButton.dataset.encounterLootChoice ?? "LEAVE";
            if (!sessionId || !encounter || !decision) return;

            lootChoiceButton.classList.add("is-resolving");
            decision.querySelectorAll("button").forEach((button) => { button.disabled = true; });
            try {
                const response = await ApiClient.resolveRandomEncounterLoot(sessionId, choice);
                if (!response.success) throw new Error(response.message || "Loot indisponível.");
                InventoryView.sync(response.inventory ?? [], response.itemInventory ?? []);
                await RandomEncounterController.close();
            } catch {
                decision.querySelectorAll("button").forEach((button) => { button.disabled = false; });
                lootChoiceButton.classList.remove("is-resolving");
            }
            return;
        }

        const resolution = event.target.closest("[data-encounter-resolve]");
        if (!resolution) return;
        if (resolution.dataset.encounterResolve === "DEFEAT") {
            await RandomEncounterController.close({ resumeExploration: false, restoreSoundtrack: false });
            JourneyRecapView.open();
            return;
        }
        await RandomEncounterController.close();
    },

    close: async ({ resumeExploration = true, restoreSoundtrack = true } = {}) => {
        if (RandomEncounterController.closing) return;
        RandomEncounterController.closing = true;
        const overlay = RandomEncounterController.overlay;
        if (overlay) {
            overlay.classList.add("is-closing");
            const reducedMotion = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
            await new Promise((resolve) => window.setTimeout(resolve, reducedMotion ? 0 : 210));
            overlay.remove();
        }
        RandomEncounterController.overlay = null;
        RandomEncounterController.active = false;
        RandomEncounterController.closing = false;
        document.body.classList.remove("wild-encounter-open");
        document.querySelector(".npc-screen")?.classList.remove("has-wild-encounter");
        if (restoreSoundtrack && !SoundtrackController.muted) {
            SoundtrackController.fadeTo?.(SoundtrackController.targetVolume, 520);
        }
        if (resumeExploration) RandomEncounterController.scheduleIdleAttempts();
    },
};

const setupMapNavigation = () => {
    const viewport = $("#map-viewport");
    const canvas = $("#map-canvas");
    if (!viewport || !canvas) return;

    const isMapControlTarget = (target) => Boolean(
        target?.closest?.(".npc-card, .region-card, .house-map-card, .chest-map-marker"),
    );

    const mapSize = { width: 1536, height: 1024 };
    const state = {
        x: 0,
        y: 0,
        startX: 0,
        startY: 0,
        pointerX: 0,
        pointerY: 0,
        dragging: false,
        moved: false,
    };

    const clamp = (value, min, max) => Math.min(Math.max(value, min), max);

    const bounds = () => {
        const viewportRect = viewport.getBoundingClientRect();
        const canvasRect = canvas.getBoundingClientRect();
        return {
            minX: Math.min(viewportRect.width - canvasRect.width, 0),
            minY: Math.min(viewportRect.height - canvasRect.height, 0),
            maxX: 0,
            maxY: 0,
        };
    };

    const applyPosition = () => {
        const limit = bounds();
        state.x = clamp(state.x, limit.minX, limit.maxX);
        state.y = clamp(state.y, limit.minY, limit.maxY);
        canvas.style.transform = `translate3d(${state.x}px, ${state.y}px, 0)`;
    };

    const sizeCanvas = () => {
        const rect = viewport.getBoundingClientRect();
        if (rect.width === 0 || rect.height === 0) return;

        const coverScale = Math.max(rect.width / mapSize.width, rect.height / mapSize.height);
        const explorationScale = rect.width < 840 ? 1.54 : 1.32;
        const scale = coverScale * explorationScale;
        const width = Math.max(rect.width, Math.round(mapSize.width * scale));
        const height = Math.max(rect.height, Math.round(mapSize.height * scale));

        canvas.style.width = `${width}px`;
        canvas.style.height = `${height}px`;
        state.x = Math.round((rect.width - width) / 2);
        state.y = Math.round((rect.height - height) / 2);
        applyPosition();
    };

    viewport.addEventListener("pointerdown", (event) => {
        if (event.button != null && event.button !== 0) return;
        if (isMapControlTarget(event.target)) return;

        state.dragging = true;
        state.moved = false;
        state.startX = state.x;
        state.startY = state.y;
        state.pointerX = event.clientX;
        state.pointerY = event.clientY;
        viewport.classList.add("is-dragging");
        viewport.setPointerCapture?.(event.pointerId);
    });

    viewport.addEventListener("pointermove", (event) => {
        if (!state.dragging) return;

        const dragWeight = 0.62;
        const dx = (event.clientX - state.pointerX) * dragWeight;
        const dy = (event.clientY - state.pointerY) * dragWeight;
        if (Math.abs(dx) + Math.abs(dy) > 6) {
            state.moved = true;
        }

        state.x = state.startX + dx;
        state.y = state.startY + dy;
        applyPosition();
    });

    const endDrag = (event) => {
        if (!state.dragging) return;

        state.dragging = false;
        viewport.classList.remove("is-dragging");
        viewport.releasePointerCapture?.(event.pointerId);

        if (state.moved) {
            window.__mapDragSuppressClick = true;
            RandomEncounterController.onMapMovement();
            window.setTimeout(() => {
                window.__mapDragSuppressClick = false;
            }, 180);
        }
    };

    viewport.addEventListener("pointerup", endDrag);
    viewport.addEventListener("pointercancel", endDrag);
    window.addEventListener("resize", sizeCanvas);
    sizeCanvas();
};

const MerchantTradeView = {
    npcId: null,
    pendingOffer: null,
    direction: "BUY",
    latestEquipment: null,
    goldCoins: 0,
    busy: false,

    init: (npcId) => {
        MerchantTradeView.npcId = npcId;
        const selector = $("#trade-selector");
        selector?.addEventListener("click", (event) => {
            const direction = event.target?.closest?.("[data-trade-direction]");
            if (direction) {
                MerchantTradeView.setDirection(direction.dataset.tradeDirection);
                return;
            }
            const option = event.target?.closest?.("[data-trade-item]");
            if (option) MerchantTradeView.offerSale(option.dataset.tradeItem, option.dataset.tradeSource);
        });
        $("#trade-selector-close")?.addEventListener("click", () => setConversationMode("talk"));
        MessagesView.container()?.addEventListener("click", (event) => {
            const decision = event.target?.closest?.("[data-trade-decision]");
            if (!decision || decision.disabled) return;
            MerchantTradeView.decide(decision.dataset.tradeDecision);
        });
    },

    sync: (equipment) => {
        if (!equipment?.merchant) return;
        MerchantTradeView.latestEquipment = equipment;
        MerchantTradeView.goldCoins = Number(equipment.goldCoins ?? 0);
        MerchantTradeView.pendingOffer = equipment.pendingTradeOffer ?? null;
        if (MerchantTradeView.pendingOffer) {
            MerchantTradeView.direction = MerchantTradeView.pendingOffer.direction === "BUY_FROM_MERCHANT" ? "BUY" : "SELL";
        }
        MerchantTradeView.renderSelector();
        MerchantTradeView.refreshMerchantPanel();
        if (MerchantTradeView.pendingOffer) {
            MerchantTradeView.showOffer(MerchantTradeView.pendingOffer);
        } else {
            MerchantTradeView.removeOffer();
        }
    },

    isBuying: () => MerchantTradeView.direction === "BUY",

    setDirection: (direction) => {
        if (MerchantTradeView.pendingOffer || MerchantTradeView.busy) return;
        MerchantTradeView.direction = direction === "SELL" ? "SELL" : "BUY";
        MerchantTradeView.renderSelector();
        setConversationMode("trade");
        MerchantTradeView.refreshMerchantPanel();
    },

    renderSelector: () => {
        const equipment = MerchantTradeView.latestEquipment;
        const list = $("#trade-items");
        if (!list || !equipment) return;
        const buying = MerchantTradeView.isBuying();
        document.querySelectorAll("[data-trade-direction]").forEach((button) => {
            const active = button.dataset.tradeDirection === MerchantTradeView.direction;
            button.classList.toggle("active", active);
            button.setAttribute("aria-selected", String(active));
        });
        const eyebrow = $("#trade-selector .trade-selector-copy .eyebrow");
        const title = $("#trade-selector-title");
        const helper = $("#trade-selector-helper");
        if (eyebrow) eyebrow.textContent = buying ? "Banca de Perigous" : "Sua oferta";
        if (title) title.textContent = buying ? "Escolha uma mercadoria" : "Escolha um item para oferecer";
        if (helper) {
            helper.textContent = buying
                ? "Escolha uma arma na banca de Perigous. O preço será revelado antes da confirmação."
                : "Peças equipadas estão marcadas e deixam seu personagem ao concluir a venda.";
        }

        if (buying) {
            const count = equipment.merchantInventory?.length ?? 0;
            list.innerHTML = count > 0
                ? `<div class="trade-stock-guide"><strong>${count} ${count === 1 ? "mercadoria disponível" : "mercadorias disponíveis"}</strong><span>Selecione uma peça na banca à esquerda para consultar atributos e preço.</span></div>`
                : `<p class="trade-selector-empty">A banca de Perigous não possui mercadorias disponíveis.</p>`;
            return;
        }

        const equipped = (equipment.player ?? [])
            .filter((entry) => entry.item)
            .map((entry) => ({ ...entry.item, sourceLabel: "Equipado", sourceClass: "is-equipped-source", tradeSource: "EQUIPPED" }));
        const stored = (equipment.inventory ?? [])
            .map((item) => ({ ...item, sourceLabel: "Na bolsa", sourceClass: "is-inventory-source", tradeSource: "INVENTORY" }));
        const items = [...equipped, ...stored];
        list.innerHTML = items.length
            ? items.map((item) => `
                <button type="button" class="trade-item-option ${escapeHtml(item.sourceClass)}" data-trade-item="${escapeHtml(item.id)}" data-trade-source="${escapeHtml(item.tradeSource)}">
                    <span class="trade-item-art">${item.icon ? `<img src="${escapeHtml(item.icon)}" alt="">` : escapeHtml(slotLabel(item.slot).slice(0, 2))}</span>
                    <span><strong>${escapeHtml(item.name)}</strong><small class="trade-item-meta"><span class="trade-item-origin">${escapeHtml(item.sourceLabel)}</span><span>${escapeHtml(slotLabel(item.slot))}</span></small></span>
                </button>
            `).join("")
            : `<p class="trade-selector-empty">Voce nao possui itens para oferecer.</p>`;
    },

    refreshMerchantPanel: () => {
        const equipment = MerchantTradeView.latestEquipment;
        const panel = $("#npc-equipment");
        const panelShell = panel?.closest?.(".npc-equipment-panel");
        const label = $("#npc-equipment-label");
        if (!equipment || !panel) return;

        const showStock = Boolean($("#conversation")?.classList.contains("is-trade-mode"))
            && MerchantTradeView.isBuying();
        panelShell?.classList.toggle("is-merchant-stock", showStock);
        if (label) label.textContent = showStock ? "Mercadorias" : "Equipamentos";

        if (!showStock) {
            renderEquipmentPanel("#npc-equipment", equipment.npc ?? [], "npc");
            return;
        }

        const stock = equipment.merchantInventory ?? [];
        if (stock.length === 0) {
            panel.innerHTML = `<p class="merchant-stock-empty">A banca está vazia por enquanto.</p>`;
            return;
        }
        renderEquipmentPanel(
            "#npc-equipment",
            stock.map((item) => ({ slot: item.slot, item })),
            "merchant-stock",
        );
        MerchantTradeView.refreshPurchaseSelection();
    },

    refreshPurchaseSelection: () => {
        document.querySelectorAll(".merchant-stock-item").forEach((card) => {
            const selected = MerchantTradeView.pendingOffer?.item?.id === card.dataset.itemId;
            card.classList.toggle("is-purchase-target", Boolean(selected));
            card.setAttribute("aria-pressed", String(Boolean(selected)));
        });
    },

    showOffer: (offer) => {
        if (!offer?.item) return;
        MerchantTradeView.removeOffer();
        const buying = offer.direction === "BUY_FROM_MERCHANT";
        const sourceLabel = buying
            ? "Em estoque"
            : offer.source === "EQUIPPED" ? "Equipado" : "Na bolsa";
        const availableGold = MerchantTradeView.goldCoins;
        const missingGold = Math.max(0, Number(offer.goldValue) - availableGold);
        const acceptDisabled = buying && offer.canAfford === false;
        const actionLabel = buying
            ? acceptDisabled
                ? `Faltam ${formatNumber(missingGold)} moedas`
                : `Comprar por ${formatNumber(offer.goldValue)} moedas`
            : `Vender por ${formatNumber(offer.goldValue)} moedas`;
        const transferCopy = buying
            ? "A arma será guardada em sua bolsa depois da confirmação."
            : "O item só será transferido depois da confirmação.";
        const wrapper = document.createElement("div");
        wrapper.id = "merchant-trade-offer";
        wrapper.className = "message sentinel merchant-offer-message";
        wrapper.innerHTML = `
            <article class="merchant-offer-card${buying ? " is-purchase-offer" : ""}" aria-labelledby="merchant-offer-title">
                <button type="button" class="merchant-offer-item rarity-${escapeHtml(String(offer.item.rarity).toLowerCase())}" aria-label="Ver detalhes de ${escapeHtml(offer.item.name)}">
                    <span class="merchant-offer-art">${offer.item.icon ? `<img src="${escapeHtml(offer.item.icon)}" alt="">` : escapeHtml(slotLabel(offer.item.slot).slice(0, 2))}</span>
                    <div class="merchant-offer-identity">
                        <small>${sourceLabel}</small>
                        <strong>${escapeHtml(offer.item.name)}</strong>
                        <div class="merchant-offer-stats" aria-label="Atributos do item">
                            <span>+${Number(offer.item.attackBonus ?? 0)} ATQ</span>
                            <span>+${Number(offer.item.defenseBonus ?? 0)} DEF</span>
                            ${Number(offer.item.agilityBonus ?? 0) > 0 ? `<span>+${Number(offer.item.agilityBonus)} AGI</span>` : ""}
                        </div>
                    </div>
                </button>
                <div class="merchant-offer-copy">
                    <span class="eyebrow">${buying ? "Preço de" : "Proposta de"} ${escapeHtml(offer.merchantName)}</span>
                    <h2 id="merchant-offer-title">${formatNumber(offer.goldValue)} moedas de ouro</h2>
                    <p>${transferCopy}</p>
                    <div class="merchant-offer-actions">
                        <button type="button" class="merchant-offer-accept" data-trade-decision="accept"${acceptDisabled ? " disabled" : ""}>${actionLabel}</button>
                        <button type="button" class="merchant-offer-decline" data-trade-decision="decline">Recusar proposta</button>
                    </div>
                </div>
            </article>
        `;
        wrapper.querySelector(".merchant-offer-item")?.addEventListener("click", (event) => {
            event.stopPropagation();
            EquipmentView.showMerchantOfferSpotlight(offer.item);
        });
        MessagesView.container()?.appendChild(wrapper);
        MessagesView.scrollToBottom();
    },

    removeOffer: () => $("#merchant-trade-offer")?.remove(),

    applyState: (trade) => {
        if (trade?.goldCoins != null) MerchantTradeView.goldCoins = Number(trade.goldCoins);
        MerchantTradeView.pendingOffer = trade?.status === "OFFERED" ? trade.offer : null;
        if (trade?.status === "OFFERED" && trade.offer) {
            MerchantTradeView.direction = trade.offer.direction === "BUY_FROM_MERCHANT" ? "BUY" : "SELL";
            MerchantTradeView.renderSelector();
            MerchantTradeView.refreshMerchantPanel();
            MerchantTradeView.showOffer(trade.offer);
            return;
        }
        MerchantTradeView.removeOffer();
        MerchantTradeView.refreshPurchaseSelection();
    },

    offerSale: async (itemId, source = "EQUIPPED") => {
        MerchantTradeView.requestOffer(itemId, "SELL", source);
    },

    offerPurchase: async (itemId) => {
        MerchantTradeView.requestOffer(itemId, "BUY", "MERCHANT_INVENTORY");
    },

    requestOffer: async (itemId, direction, source) => {
        const sessionId = SessionStore.requireOrRedirect();
        if (!sessionId || !MerchantTradeView.npcId || MerchantTradeView.busy) return;
        const buying = direction === "BUY";
        const item = buying
            ? MerchantTradeView.latestEquipment?.merchantInventory?.find((entry) => entry.id === itemId)
            : [...(EquipmentView.latest?.player ?? []), ...(EquipmentView.latest?.inventory ?? []).map((entry) => ({ item: entry }))]
                .map((entry) => entry.item)
                .find((entry) => entry?.id === itemId);
        if (item) appendMessage("user", buying ? `**Interesse:** ${item.name}` : `**Oferta:** ${item.name}`);
        MerchantTradeView.busy = true;
        setLoading(true);
        try {
            const body = buying
                ? await ApiClient.offerPurchase(sessionId, MerchantTradeView.npcId, itemId)
                : await ApiClient.offerTrade(sessionId, MerchantTradeView.npcId, itemId, source);
            appendMessage("sentinel", body.trade.message);
            MerchantTradeView.applyState(body.trade);
            EquipmentView.renderPanels(body.equipment);
            $("#trade-selector")?.setAttribute("hidden", "hidden");
            $("#message")?.removeAttribute("disabled");
            $("#message")?.focus();
        } catch {
            appendMessage("sentinel", buying
                ? "*Essa mercadoria não está disponível para negociação agora.*"
                : "*Perigous não consegue avaliar essa peça agora.*");
        } finally {
            MerchantTradeView.busy = false;
            setLoading(false);
            setConversationMode("trade");
        }
    },

    decide: async (decision) => {
        const sessionId = SessionStore.requireOrRedirect();
        if (!sessionId || !MerchantTradeView.npcId) return;
        const buying = MerchantTradeView.pendingOffer?.direction === "BUY_FROM_MERCHANT";
        document.querySelectorAll("[data-trade-decision]").forEach((button) => { button.disabled = true; });
        appendMessage("user", decision === "accept"
            ? buying ? "Sim, vou comprar." : "Sim, negócio fechado."
            : "Recusar proposta.");
        try {
            const body = decision === "accept"
                ? await ApiClient.acceptTrade(sessionId, MerchantTradeView.npcId)
                : await ApiClient.declineTrade(sessionId, MerchantTradeView.npcId);
            appendMessage("sentinel", body.trade.message);
            MerchantTradeView.applyState(body.trade);
            EquipmentView.renderPanels(body.equipment);
            setConversationMode(decision === "decline" ? "trade" : "talk");
        } catch {
            appendMessage("sentinel", "*A proposta se perdeu. Escolha o item novamente.*");
            document.querySelectorAll("[data-trade-decision]").forEach((button) => { button.disabled = false; });
        }
    },
};

const ConversationScreen = {
    setup: () => {
        const shell = $("#conversation");
        if (!shell) return;

        const npcId = shell.dataset.npcId;
        const isMonster = shell.dataset.npcKind === "MONSTER";
        const isMerchant = shell.dataset.npcKind === "MERCHANT";
        const chatForm = $("#chat-form");
        const input = $("#message");
        const talkMode = $("#talk-mode");
        const attackMode = $("#attack-mode");
        const stealMode = $("#steal-mode");
        const tradeMode = $("#trade-mode");
        const tradeSelector = $("#trade-selector");
        const stealTargetLabel = $("#steal-target");
        const stealTargetTitle = $("#steal-target-title");
        const stealTargetCopy = $("#steal-target-copy");
        const stealTargetClose = $("#steal-target-close");
        const attackHint = $("#attack-hint");
        const attackHintClose = $("#attack-hint-close");
        const encounterLock = $("#encounter-lock");
        const loaderLabel = $("#loader span");
        const defaultLoaderLabel = loaderLabel?.textContent;
        if (!chatForm || !input) return;

        const setEncounterPending = (pending) => {
            shell.classList.toggle("is-encounter-pending", pending);
            chatForm.setAttribute("aria-busy", String(pending));
            const inventoryTrigger = $("#player-inventory-trigger");
            if (inventoryTrigger) inventoryTrigger.disabled = pending;
        };

        if (isMonster) {
            setEncounterPending(true);
            if (loaderLabel) loaderLabel.textContent = "O inimigo toma a iniciativa...";
            setLoading(true);
        }

        NpcDetailCard.init();
        if (isMerchant) MerchantTradeView.init(npcId);

        const talkPlaceholder = isMonster ? "Digite sua acao..." : input.placeholder;
        let mode = "talk";
        let selectedStealTarget = null;

        const clearStealTarget = () => {
            selectedStealTarget = null;
            refreshStealSelection();
        };

        const refreshStealSelection = () => {
            document.querySelectorAll(".equipment-card-selectable").forEach((card) => {
                card.classList.toggle(
                    "selected-steal-target",
                    selectedStealTarget?.slot === card.dataset.slot,
                );
                card.setAttribute(
                    "aria-pressed",
                    String(selectedStealTarget?.slot === card.dataset.slot),
                );
            });

            if (!stealTargetLabel) return;

            const isLoot = Boolean(EquipmentView.latest?.npcDead);
            const hasSelection = Boolean(selectedStealTarget);
            stealTargetLabel.hidden = mode !== "steal";
            stealTargetLabel.classList.toggle("has-selection", hasSelection);
            stealTargetLabel.classList.toggle("is-loot-context", isLoot);
            if (stealTargetClose) stealTargetClose.hidden = isLoot;

            if (stealTargetTitle) {
                stealTargetTitle.textContent = hasSelection
                    ? `Item marcado: ${selectedStealTarget.itemName}`
                    : isLoot
                        ? "Escolha o espólio a recolher"
                        : "Escolha um item do NPC";
            }
            if (stealTargetCopy) {
                stealTargetCopy.textContent = hasSelection
                    ? isLoot
                        ? "O item está pronto para ser recolhido. Clique em Enviar para confirmar."
                        : "Alvo definido. Descreva sua abordagem ou clique em Enviar para tentar o saque."
                    : isLoot
                        ? "Selecione uma peça disponível no corpo. Itens quebrados não podem ser recolhidos."
                        : "Selecione uma peça no equipamento do NPC para marcá-la como alvo.";
            }
        };

        const setStealTarget = (slot, itemName) => {
            if (EquipmentView.latest?.npcDead) {
                appendMessage("user", `**Loot:** Pegar ${itemName}`);
                claimLootAction(npcId, slot, itemName);
                return;
            }

            selectedStealTarget = { slot, itemName };
            refreshStealSelection();
            input.focus();
        };

        const setMode = (nextMode) => {
            if (EquipmentView.latest?.npcDead && nextMode !== "steal") {
                appendDeadNpcNotice();
                nextMode = "steal";
            }

            mode = nextMode;
            input.placeholder = mode === "attack"
                ? "Ataque: golpe de espada, fogo, punho..."
                : mode === "steal"
                    ? EquipmentView.latest?.npcDead
                        ? "escolha um item do corpo na lateral..."
                        : "selecione um item para saquear..."
                    : mode === "trade"
                        ? MerchantTradeView.pendingOffer
                            ? "Responda sim, ok ou use os botoes da proposta..."
                            : MerchantTradeView.isBuying()
                                ? "Escolha uma mercadoria na banca..."
                                : "Escolha um item para oferecer..."
                    : talkPlaceholder;
            talkMode?.classList.toggle("active", mode === "talk");
            attackMode?.classList.toggle("active", mode === "attack");
            stealMode?.classList.toggle("active", mode === "steal");
            tradeMode?.classList.toggle("active", mode === "trade");
            shell.classList.toggle("is-attack-mode", mode === "attack");
            shell.classList.toggle("is-steal-mode", mode === "steal");
            shell.classList.toggle("is-trade-mode", mode === "trade");
            if (isMerchant) MerchantTradeView.refreshMerchantPanel();
            if (attackHint) attackHint.hidden = mode !== "attack";
            refreshStealSelection();
            if (mode === "steal") EquipmentView.clearSpotlight();
            if (tradeSelector) tradeSelector.hidden = mode !== "trade" || Boolean(MerchantTradeView.pendingOffer);
            input.disabled = mode === "trade" && !MerchantTradeView.pendingOffer;
        };
        setConversationMode = setMode;

        talkMode?.addEventListener("click", () => {
            clearStealTarget();
            setMode("talk");
        });
        attackMode?.addEventListener("click", () => {
            clearStealTarget();
            setMode("attack");
        });
        stealMode?.addEventListener("click", () => setMode("steal"));
        attackHintClose?.addEventListener("click", () => setMode("talk"));
        stealTargetClose?.addEventListener("click", () => {
            clearStealTarget();
            setMode("talk");
        });
        tradeMode?.addEventListener("click", () => {
            clearStealTarget();
            EquipmentView.clearSpotlight();
            MerchantTradeView.setDirection("BUY");
        });

        const interactWithNpcEquipment = (card) => {
            if (mode === "trade" && MerchantTradeView.isBuying() && card.classList.contains("merchant-stock-item")) {
                MerchantTradeView.offerPurchase(card.dataset.itemId);
                return;
            }
            if (mode === "steal") {
                if (selectedStealTarget?.slot === card.dataset.slot) {
                    clearStealTarget();
                } else {
                    setStealTarget(card.dataset.slot, card.dataset.itemName);
                }
                return;
            }

            EquipmentView.toggleSpotlight(card);
        };

        $("#npc-equipment")?.addEventListener("click", (event) => {
            const card = event.target?.closest?.(".equipment-card-selectable, .merchant-stock-item");
            if (!card) return;
            interactWithNpcEquipment(card);
        });
        $("#npc-equipment")?.addEventListener("keydown", (event) => {
            if (event.key !== "Enter" && event.key !== " ") return;

            const card = event.target?.closest?.(".equipment-card-selectable, .merchant-stock-item");
            if (!card) return;

            event.preventDefault();
            interactWithNpcEquipment(card);
        });
        $("#player-equipment")?.addEventListener("click", (event) => {
            const card = event.target?.closest?.(".equipment-card-inspectable");
            if (!card) return;

            if (mode === "trade" && !MerchantTradeView.isBuying()) {
                MerchantTradeView.offerSale(card.dataset.itemId, "EQUIPPED");
                return;
            }

            EquipmentView.toggleSpotlight(card);
        });
        $("#player-equipment")?.addEventListener("keydown", (event) => {
            if (event.key !== "Enter" && event.key !== " ") return;

            const card = event.target?.closest?.(".equipment-card-inspectable");
            if (!card) return;

            event.preventDefault();
            if (mode === "trade" && !MerchantTradeView.isBuying()) {
                MerchantTradeView.offerSale(card.dataset.itemId, "EQUIPPED");
                return;
            }
            EquipmentView.toggleSpotlight(card);
        });
        $("#player-status")?.addEventListener("click", async (event) => {
            const button = event.target?.closest?.("[data-upgrade-attribute]");
            if (!button || button.disabled) return;

            const sessionId = SessionStore.requireOrRedirect();
            if (!sessionId) return;

            button.disabled = true;
            try {
                const equipment = await ApiClient.increaseAttribute(sessionId, npcId, button.dataset.upgradeAttribute);
                EquipmentView.renderPanels(equipment);
            } catch {
                appendMessage("sentinel", "*O vigor ainda nao encontra forma em seus atributos.*");
            }
        });

        chatForm.addEventListener("submit", async (event) => {
            event.preventDefault();
            if (shell.classList.contains("is-encounter-pending")) return;

            const message = input.value.trim();
            if (!message && mode !== "steal") return;

            const isAttack = mode === "attack";
            const isSteal = mode === "steal";
            const isTrade = mode === "trade";
            if (EquipmentView.latest?.npcDead && !isSteal) {
                appendDeadNpcNotice();
                return;
            }

            shell.classList.toggle("is-attack-impact", isAttack);
            if (isAttack) {
                window.setTimeout(() => shell.classList.remove("is-attack-impact"), 520);
            }

            if (isSteal) {
                if (!selectedStealTarget) {
                    appendMessage(
                        "sentinel",
                        EquipmentView.latest?.npcDead
                            ? "*Escolha um item no corpo do NPC antes de recolher o loot.*"
                            : "*Escolha um item do NPC antes de tentar saquear.*",
                    );
                    return;
                }

                const stealPrompt = message;
                appendMessage("user", `**Saque:** Saquear item ${selectedStealTarget.itemName}${stealPrompt ? `: ${stealPrompt}` : ""}`);
                input.value = "";
                await sendStealAction(npcId, selectedStealTarget.slot, stealPrompt);
                selectedStealTarget = null;
                refreshStealSelection();
                setMode("talk");
                return;
            }

            if (isTrade && !MerchantTradeView.pendingOffer) {
                appendMessage("sentinel", "*Escolha um item equipado ou guardado antes de pedir uma oferta.*");
                return;
            }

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
        let encounterResolved = !isMonster;
        const unlockMonsterEncounter = () => {
            if (!isMonster || encounterResolved) return;

            encounterResolved = true;
            encounterLock?.setAttribute("hidden", "hidden");
            encounterLock?.classList.remove("is-error");
            setEncounterPending(false);
            input.placeholder = talkPlaceholder;
            if (loaderLabel && defaultLoaderLabel) loaderLabel.textContent = defaultLoaderLabel;
            setLoading(false);
            input.focus();
        };

        (async () => {
            try {
                const history = await loadConversationHistory(npcId);
                if (isMonster && history?.messages?.length > 0) {
                    unlockMonsterEncounter();
                }
                const equipment = await loadEquipmentPanel(npcId);
                if (equipment?.playerStatus?.life <= 0) {
                    TimelineEndView.lock();
                    showDeathPanel();
                    return;
                }
                if (!encounterResolved) {
                    await beginMonsterEncounter(npcId, unlockMonsterEncounter);
                }
            } catch {
                if (!encounterResolved && encounterLock) {
                    encounterLock.textContent = "O encontro não pôde começar. Recarregue a página para tentar novamente.";
                    encounterLock.classList.add("is-error");
                }
            }
        })();

        const restartButton = $("#restart-session");
        if (restartButton) restartButton.onclick = restartSession;
    },
};

const setupConversation = () => ConversationScreen.setup();

const houseResourceMarkup = (upgrade, balances = []) => {
    if (!upgrade) return `<p class="house-upgrade-complete">Estágio máximo alcançado.</p>`;
    const byType = Object.fromEntries(balances.map((resource) => [resource.resourceType, resource.quantity]));
    return upgrade.requirements.map((requirement) => {
        const current = Number(byType[requirement.resourceType] ?? 0);
        const enough = current >= Number(requirement.quantity);
        return `<span class="house-resource ${enough ? "is-ready" : "is-missing"}"><strong>${escapeHtml(requirement.name)}</strong><small>${formatNumber(current)} / ${formatNumber(requirement.quantity)}</small></span>`;
    }).join("");
};

const HousePurchaseModal = {
    open: (state, card) => {
        document.querySelector(".house-purchase-modal")?.remove();

        const opener = document.activeElement;
        const modal = document.createElement("div");
        let dismissOnEscape;
        const canPurchase = Boolean(state.canPurchase);
        const purchaseHint = canPurchase
            ? "A escritura será registrada em seu nome ao confirmar."
            : state.purchaseBlockReason || "Esta residência não está disponível para aquisição.";
        const close = () => {
            document.body.classList.remove("house-purchase-open");
            if (dismissOnEscape) document.removeEventListener("keydown", dismissOnEscape);
            modal.remove();
            opener?.focus?.();
        };

        modal.className = "house-purchase-modal";
        modal.innerHTML = `
            <section class="house-purchase-dialog" role="dialog" aria-modal="true" aria-labelledby="house-purchase-title">
                <button type="button" class="house-purchase-close" data-house-modal-close aria-label="Fechar apresentação da residência">×</button>
                <div class="house-purchase-art">
                    <img src="${escapeHtml(state.stageImage)}" alt="Vista da ${escapeHtml(state.name)}">
                    <span class="house-purchase-sale-seal">À venda</span>
                    <p>Capital Omnis · Distrito das Colinas</p>
                </div>
                <div class="house-purchase-copy">
                    <span class="house-purchase-kicker">Uma porta para chamar de sua</span>
                    <h2 id="house-purchase-title">${escapeHtml(state.name)}</h2>
                    <p class="house-purchase-location">${escapeHtml(state.location)}</p>
                    <p class="house-purchase-description">Atrás destas paredes de pedra, a noite perde o peso da estrada. A lareira, a mesa de mapas e o quarto silencioso aguardam o viajante que decide fincar raízes em Capital Omnis.</p>
                    <ul class="house-purchase-details" aria-label="Detalhes da residência">
                        <li><strong>Refúgio das colinas</strong><span>Uma vista protegida sobre as luzes da capital.</span></li>
                        <li><strong>Interior evolutivo</strong><span>A residência cresce em quatro estágios, com novos ambientes visuais.</span></li>
                        <li><strong>Cidadania reconhecida</strong><span>Seu nome passa a pertencer oficialmente a Capital Omnis.</span></li>
                    </ul>
                    <div class="house-purchase-decision">
                        <div>
                            <span>Valor da escritura</span>
                            <strong>${formatNumber(state.purchasePrice)} moedas de ouro</strong>
                        </div>
                        <button type="button" class="house-purchase-confirm" data-house-modal-purchase ${canPurchase ? "" : "disabled"}>Adquirir residência</button>
                    </div>
                    <p class="house-purchase-feedback ${canPurchase ? "" : "is-error"}" data-house-modal-feedback>${escapeHtml(purchaseHint)}</p>
                </div>
            </section>`;

        modal.querySelector("[data-house-modal-close]")?.addEventListener("click", close);
        modal.addEventListener("click", (event) => { if (event.target === modal) close(); });
        dismissOnEscape = (event) => {
            if (event.key === "Escape") {
                close();
            }
        };
        document.addEventListener("keydown", dismissOnEscape);

        modal.querySelector("[data-house-modal-purchase]")?.addEventListener("click", async (event) => {
            const button = event.currentTarget;
            const feedback = modal.querySelector("[data-house-modal-feedback]");
            const sessionId = SessionStore.get();
            if (!sessionId || !button) return;

            button.disabled = true;
            button.textContent = "Registrando escritura...";
            try {
                const result = await ApiClient.purchaseHouse(sessionId, state.id);
                HouseCards.render(card, result.house, result.message);
                close();
            } catch (error) {
                const updatedState = error.payload?.house || state;
                HouseCards.render(card, updatedState, error.message);
                button.textContent = "Adquirir residência";
                button.disabled = !updatedState.canPurchase;
                if (feedback) {
                    feedback.textContent = error.message;
                    feedback.classList.add("is-error");
                }
            }
        });

        document.body.classList.add("house-purchase-open");
        document.body.appendChild(modal);
        modal.querySelector("[data-house-modal-close]")?.focus();
    },
};

const HouseCards = {
    render: (card, state, feedback = "") => {
        const status = card.querySelector("[data-house-status]");
        const price = card.querySelector("[data-house-price]");
        const action = card.querySelector("[data-house-action]");
        const upgrade = card.querySelector("[data-house-upgrade]");
        const feedbackNode = card.querySelector("[data-house-feedback]");
        const image = card.querySelector("[data-house-image]");
        const imageStage = card.querySelector("[data-house-image-stage]");
        const saleSeal = card.querySelector("[data-house-sale-seal]");
        if (!status || !price || !action || !upgrade || !feedbackNode) return;

        if (image && state.stageImage) {
            if (image.getAttribute("src") !== state.stageImage) {
                image.classList.add("is-changing");
                image.addEventListener("load", () => image.classList.remove("is-changing"), { once: true });
                image.src = state.stageImage;
            }
            image.alt = `Vista do estágio ${state.currentStage} de ${state.name}`;
        }
        if (imageStage) imageStage.textContent = `Estágio ${state.currentStage}`;
        card.classList.toggle("is-owned", state.ownedByPlayer);
        card.classList.toggle("is-for-sale", !state.ownedByPlayer);
        if (saleSeal) saleSeal.hidden = state.ownedByPlayer;

        price.textContent = state.ownedByPlayer
            ? `Estágio ${state.currentStage} de 4`
            : "";
        price.hidden = !state.ownedByPlayer;
        status.textContent = state.ownedByPlayer
            ? `Sua residência · Cidadania: ${state.citizenship}`
            : "Residência à venda";
        feedbackNode.textContent = state.ownedByPlayer ? feedback : "";
        feedbackNode.classList.toggle("is-error", Boolean(state.ownedByPlayer && feedback));

        if (state.ownedByPlayer) {
            action.textContent = "Acessar casa";
            action.disabled = false;
            action.dataset.houseAction = "access";
            action.removeAttribute("aria-haspopup");
            upgrade.classList.remove("hidden");
            const next = state.nextUpgrade;
            upgrade.innerHTML = `
                <span class="house-map-upgrade-title">${next ? `Melhoria para o Estágio ${next.targetStage}` : "Residência concluída"}</span>
                <div class="house-resource-list">${houseResourceMarkup(next, state.resources)}</div>
                ${next ? `<button type="button" class="house-upgrade-button" ${next.canAfford ? "" : "disabled"}>Aprimorar casa</button>` : ""}
            `;
            upgrade.querySelector(".house-upgrade-button")?.addEventListener("click", () => HouseCards.upgrade(card, state));
        } else {
            action.textContent = "Conhecer residência";
            action.dataset.houseAction = "preview";
            action.disabled = false;
            action.setAttribute("aria-haspopup", "dialog");
            upgrade.classList.add("hidden");
            upgrade.innerHTML = "";
        }

        action.onclick = () => {
            if (action.dataset.houseAction === "access") {
                window.location.href = `/houses/${encodeURIComponent(state.id)}`;
                return;
            }
            HousePurchaseModal.open(state, card);
        };
    },

    upgrade: async (card, state) => {
        const sessionId = SessionStore.get();
        const targetStage = state.nextUpgrade?.targetStage;
        const button = card.querySelector(".house-upgrade-button");
        if (!sessionId || !targetStage || !button) return;
        button.disabled = true;
        button.textContent = "Aprimorando...";
        try {
            const result = await ApiClient.upgradeHouse(sessionId, state.id, targetStage);
            HouseCards.render(card, result.house, result.message);
        } catch (error) {
            HouseCards.render(card, error.payload?.house || state, error.message);
            card.querySelector("[data-house-feedback]")?.classList.add("is-error");
        }
    },
};

const setupHouseCards = () => {
    const cards = [...document.querySelectorAll("[data-house-card]")];
    if (cards.length === 0) return;
    const sessionId = SessionStore.requireOrRedirect();
    if (!sessionId) return;
    cards.forEach(async (card) => {
        try {
            const state = await ApiClient.loadHouse(sessionId, card.dataset.houseId);
            HouseCards.render(card, state);
        } catch {
            const feedback = card.querySelector("[data-house-feedback]");
            if (feedback) feedback.textContent = "Não foi possível consultar esta propriedade.";
        }
    });
};

const setupHouseInterior = async () => {
    const screen = $("#house-screen");
    if (!screen) return;
    const sessionId = SessionStore.requireOrRedirect();
    if (!sessionId) return;
    const feedback = $("#house-feedback");
    try {
        const result = await ApiClient.loadHouseInterior(sessionId, screen.dataset.houseId);
        const state = result.house;
        const art = $("#house-interior-art");
        art.style.backgroundImage = `linear-gradient(180deg, rgba(4, 4, 3, 0.02), rgba(4, 4, 3, 0.28)), url("${state.stageImage}")`;
        art.classList.remove("is-loading");
        art.querySelector(".house-loading-copy")?.remove();
        $("#house-current-stage").textContent = `Estágio ${state.currentStage} de 4`;
        document.querySelectorAll("#house-stage-track [data-stage]").forEach((node) => {
            node.classList.toggle("is-complete", Number(node.dataset.stage) <= state.currentStage);
            node.classList.toggle("is-current", Number(node.dataset.stage) === state.currentStage);
        });
        $("#house-upgrade-requirements").innerHTML = houseResourceMarkup(state.nextUpgrade, state.resources);
        feedback.textContent = `Cidadania reconhecida: ${state.citizenship}.`;
    } catch (error) {
        feedback.textContent = error.message;
        feedback.classList.add("is-error");
        setTimeout(() => { window.location.href = "/regions/capital-omnis"; }, 1800);
    }
};

const ChestRewardModal = {
    open: (result) => {
        document.querySelector(".chest-reward-modal")?.remove();
        const item = result.item;
        if (!item) return;

        const opener = document.activeElement;
        const modal = document.createElement("div");
        const rarity = String(item.rarity || "RARE").toLowerCase();
        const rarityLabels = {
            common: "Comum",
            uncommon: "Incomum",
            rare: "Raro",
            epic: "Épico",
            legendary: "Lendário",
        };
        const bonuses = [
            Number(item.attackBonus) > 0 ? `<span><small>Ataque</small><strong>+${Number(item.attackBonus)}</strong></span>` : "",
            Number(item.defenseBonus) > 0 ? `<span><small>Defesa</small><strong>+${Number(item.defenseBonus)}</strong></span>` : "",
            Number(item.agilityBonus) > 0 ? `<span><small>Agilidade</small><strong>+${Number(item.agilityBonus)}</strong></span>` : "",
        ].filter(Boolean).join("");
        let dismissOnEscape;
        let closing = false;
        const close = () => {
            if (closing) return;
            closing = true;
            document.body.classList.remove("chest-reward-open");
            if (dismissOnEscape) document.removeEventListener("keydown", dismissOnEscape);
            modal.classList.add("is-closing");
            const delay = window.matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 180;
            window.setTimeout(() => {
                modal.remove();
                opener?.focus?.();
            }, delay);
        };

        modal.className = "chest-reward-modal";
        modal.innerHTML = `
            <section class="chest-reward-dialog rarity-${escapeHtml(rarity)}" role="dialog" aria-modal="true" aria-labelledby="chest-reward-title" aria-describedby="chest-reward-description">
                <button type="button" class="chest-reward-close" data-chest-reward-close aria-label="Fechar recompensa">×</button>
                <div class="chest-reward-art">
                    <span class="chest-reward-aura" aria-hidden="true"></span>
                    ${item.icon ? `<img src="${escapeHtml(item.icon)}" alt="${escapeHtml(item.name)}">` : ""}
                    <span class="chest-reward-rarity">${escapeHtml(rarityLabels[rarity] || item.rarity)}</span>
                </div>
                <div class="chest-reward-copy">
                    <span class="chest-reward-kicker">${result.changed ? "Tesouro único encontrado" : "Tesouro já recolhido"}</span>
                    <h2 id="chest-reward-title">${escapeHtml(item.name)}</h2>
                    <p id="chest-reward-description">${escapeHtml(item.description)}</p>
                    <div class="chest-reward-bonuses" aria-label="Atributos do item">${bonuses}</div>
                    <div class="chest-reward-destination">
                        <span>Destino</span>
                        <strong>Inventário do viajante</strong>
                    </div>
                    <button type="button" class="chest-reward-confirm" data-chest-reward-close>Guardar e seguir</button>
                    <small class="chest-reward-note">Relíquia de obtenção única nesta jornada.</small>
                </div>
            </section>`;

        modal.querySelectorAll("[data-chest-reward-close]").forEach((button) => {
            button.addEventListener("click", close);
        });
        modal.addEventListener("click", (event) => {
            if (event.target === modal) close();
        });
        dismissOnEscape = (event) => {
            if (event.key === "Escape") close();
        };
        document.addEventListener("keydown", dismissOnEscape);
        document.body.classList.add("chest-reward-open");
        document.body.appendChild(modal);
        modal.querySelector(".chest-reward-confirm")?.focus();
    },
};

const ChestCards = {
    render: (card, state) => {
        const opened = Boolean(state.opened);
        card.dataset.chestOpened = String(opened);
        card.classList.toggle("is-opened", opened);
        card.disabled = opened;
        card.setAttribute(
            "aria-label",
            opened ? `${state.name}, baú já aberto nesta jornada` : `Abrir ${state.name}`,
        );
        const kicker = card.querySelector("[data-chest-kicker]");
        const action = card.querySelector("[data-chest-action-copy]");
        if (kicker) kicker.textContent = opened ? "Tesouro recolhido" : "Tesouro selado";
        if (action) action.textContent = opened ? "Baú já aberto" : "Abrir baú";
    },

    open: async (card) => {
        if (window.__mapDragSuppressClick || card.dataset.chestOpened === "true") return;
        const sessionId = SessionStore.requireOrRedirect();
        if (!sessionId) return;

        const kicker = card.querySelector("[data-chest-kicker]");
        card.disabled = true;
        card.classList.add("is-opening");
        if (kicker) kicker.textContent = "Rompendo o selo...";
        try {
            const result = await ApiClient.openChest(sessionId, card.dataset.chestId);
            ChestCards.render(card, result.chest);
            const profile = await getJson(`/api/session/${sessionId}/profile`).catch(() => null);
            if (profile) InventoryView.sync(profile.inventory ?? [], profile.itemInventory ?? []);
            ChestRewardModal.open(result);
        } catch (error) {
            card.disabled = false;
            if (kicker) kicker.textContent = error.message || "O selo resistiu";
            window.setTimeout(() => {
                if (kicker && card.dataset.chestOpened !== "true") kicker.textContent = "Tesouro selado";
            }, 2200);
        } finally {
            card.classList.remove("is-opening");
        }
    },
};

const setupChestCards = () => {
    const cards = [...document.querySelectorAll("[data-chest-card]")];
    if (cards.length === 0) return;
    const sessionId = SessionStore.requireOrRedirect();
    if (!sessionId) return;

    cards.forEach((card) => {
        card.addEventListener("click", () => ChestCards.open(card));
        ApiClient.loadChest(sessionId, card.dataset.chestId)
            .then((state) => ChestCards.render(card, state))
            .catch(() => {
                const kicker = card.querySelector("[data-chest-kicker]");
                if (kicker) kicker.textContent = "Tesouro indisponível";
            });
    });
};

const setupTimelineNavigationGuard = () => {
    document.addEventListener("click", (event) => {
        if (!TimelineEndView.locked) return;

        const destination = event.target?.closest?.(".conversation-map-return, #player-profile-trigger, #player-inventory-trigger");
        if (!destination) return;

        event.preventDefault();
        event.stopImmediatePropagation();
    }, true);
};

setupAdventurerRankings();
setupCharacterCreation();
setupSmallScreenNotice();
setupPlayerProfile();
setupPlayerInventory();
loadHeaderProgression();
SoundtrackController.init();
setupTimelineNavigationGuard();
RandomEncounterController.init();
setupMapNavigation();
setupRegionTravel();
setupNpcSelection();
setupHouseCards();
setupHouseInterior();
setupChestCards();
setupConversation();
