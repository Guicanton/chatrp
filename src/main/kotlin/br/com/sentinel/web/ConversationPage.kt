package br.com.sentinel.web

import br.com.sentinel.npc.NpcDefinition
import br.com.sentinel.npc.NpcKind
import kotlinx.html.ButtonType
import kotlinx.html.FormMethod
import kotlinx.html.FlowContent
import kotlinx.html.InputType
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.button
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h1
import kotlinx.html.head
import kotlinx.html.html
import kotlinx.html.id
import kotlinx.html.img
import kotlinx.html.input
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.html.small
import kotlinx.html.span
import kotlinx.html.stream.createHTML
import kotlinx.html.strong
import kotlinx.html.title

object ConversationPage {
    fun render(npc: NpcDefinition): String =
        "<!doctype html>\n" + createHTML().html {
            lang = "pt-BR"
            head {
                meta { charset = "UTF-8" }
                meta {
                    name = "viewport"
                    content = "width=device-width, initial-scale=1.0, viewport-fit=cover"
                }
                title("ChatRP - ${npc.name}")
                link(rel = "stylesheet", href = StaticAssets.STYLES)
            }
            body {
                main {
                    id = "conversation"
                    classes = setOf("app-shell", "sentry-frame", "journal-panel", "conversation-screen")
                    attributes["data-npc-id"] = npc.id.value
                    attributes["data-npc-kind"] = npc.kind.name
                    val soundtrack = npc.region.soundtrack
                    soundtrack?.let { source ->
                        attributes["data-soundtrack-src"] = source
                        attributes["data-soundtrack-title"] = npc.region.title
                    }
                    div {
                        classes = setOf("sentry-topbar")
                        div {
                            classes = setOf("sentry-brand")
                            span { +"ChatRP" }
                        }
                        playerProgressionHeader()
                        div {
                            classes = setOf("sentry-tabs")
                            span { +"Jornada" }
                            span { +"Diario" }
                        }
                        if (soundtrack != null) {
                            button(type = ButtonType.button) {
                                id = "soundtrack-toggle"
                                classes = setOf("soundtrack-toggle")
                                attributes["aria-label"] = "Silenciar trilha sonora"
                                attributes["aria-pressed"] = "false"
                                attributes["title"] = "Silenciar trilha sonora"
                                +"Som"
                            }
                        }
                    }
                    div {
                        classes = setOf("conversation-header")
                        div {
                            classes = setOf("conversation-header-content")
                            div {
                                classes = setOf("conversation-identity")
                                button(type = ButtonType.button) {
                                    id = "npc-detail-trigger"
                                    classes = setOf("conversation-avatar-frame", "conversation-avatar-button")
                                    attributes["aria-label"] = "Ver detalhes de ${npc.name}"
                                    attributes["aria-expanded"] = "false"
                                    attributes["aria-controls"] = "npc-detail-card"
                                    if (npc.avatar != null) {
                                        val avatar = npc.avatar
                                        img(src = avatar, alt = "Avatar de ${npc.name}") {
                                            classes = setOf("npc-avatar-image")
                                        }
                                    } else {
                                        span {
                                            classes = setOf("conversation-avatar-fallback")
                                            +npc.name.take(1)
                                        }
                                    }
                                }
                                div {
                                    id = "npc-detail-card"
                                    classes = setOf("npc-detail-card")
                                    attributes["role"] = "dialog"
                                    attributes["aria-hidden"] = "true"
                                    attributes["aria-labelledby"] = "npc-detail-title"
                                    div {
                                        classes = setOf("npc-detail-portrait")
                                        if (npc.avatar != null) {
                                            val avatar = npc.avatar
                                            img(src = avatar, alt = "Retrato ampliado de ${npc.name}") {}
                                        } else {
                                            span {
                                                classes = setOf("conversation-avatar-fallback")
                                                +npc.name.take(1)
                                            }
                                        }
                                    }
                                    div {
                                        classes = setOf("npc-detail-content")
                                        div {
                                            classes = setOf("npc-detail-head")
                                            div {
                                                span {
                                                    classes = setOf("eyebrow")
                                                    +"Dossie do NPC"
                                                }
                                                h1 {
                                                    id = "npc-detail-title"
                                                    +npc.name
                                                }
                                            }
                                            button(type = ButtonType.button) {
                                                id = "npc-detail-close"
                                                classes = setOf("npc-detail-close")
                                                attributes["aria-label"] = "Fechar detalhes do NPC"
                                                +"x"
                                            }
                                        }
                                        p {
                                            classes = setOf("npc-detail-summary")
                                            +npc.summary
                                        }
                                        div {
                                            classes = setOf("npc-detail-grid")
                                            npcDetail("Vida", npc.life.toString())
                                            npcDetail("Regiao", npc.region.title)
                                            npcDetail("Vinculo", npc.initialTrust.toString())
                                            npcDetail("Presenca", npc.attention.toString())
                                        }
                                        div {
                                            classes = setOf("npc-detail-stats")
                                            npcDetail("Ataque", npc.attributes.attack.toString())
                                            npcDetail("Defesa", npc.attributes.defense.toString())
                                            npcDetail("Agilidade", npc.attributes.agility.toString())
                                            npcDetail("Sabedoria", npc.attributes.wisdom.toString())
                                        }
                                    }
                                }
                            }
                            div {
                                span {
                                    classes = setOf("eyebrow")
                                    +"Conversa com ${npc.name}"
                                }
                                h1 { +npc.name }
                            }
                        }
                        if (npc.kind != NpcKind.MONSTER) {
                            a(href = "/regions/${npc.region.slug}") {
                                classes = setOf("map-route-back", "conversation-map-return")
                                attributes["data-region-travel-name"] = npc.region.title
                                attributes["aria-label"] = "Voltar para ${npc.region.title}"
                                +"← Voltar para ${npc.region.title}"
                            }
                        }
                    }
                    div {
                        classes = setOf("equipment-panel", "npc-equipment-panel", "npc-hud")
                        span {
                            classes = setOf("eyebrow")
                            +npc.name
                        }
                        div {
                            id = "npc-status"
                            classes = setOf("npc-status", "npc-status-hidden")
                            attributes["role"] = "status"
                            attributes["aria-hidden"] = "true"
                            span {
                                classes = setOf("npc-status-dot")
                            }
                            span {
                                classes = setOf("npc-status-text")
                                +"Morto"
                            }
                        }
                        p {
                            classes = setOf("hud-subtitle")
                            +npc.location
                        }
                        span {
                            id = "npc-equipment-label"
                            classes = setOf("eyebrow", "panel-label")
                            +"Equipamentos"
                        }
                        div {
                            id = "npc-equipment"
                            classes = setOf("equipment-list")
                        }
                    }
                    div {
                        id = "messages"
                        classes = setOf("messages", "narrative-messages", "encounter-panel")
                        div {
                            classes = setOf("message", "sentinel")
                            div {
                                classes = setOf("message-markdown")
                                +"*${npc.name} observa sua chegada em silencio.*"
                            }
                        }
                        div {
                            id = "death-panel"
                            classes = setOf("death-panel", "hidden")
                            attributes["role"] = "status"
                            div {
                                classes = setOf("death-card")
                                span {
                                    classes = setOf("eyebrow")
                                    +"Timeline ended"
                                }
                                h1 { +"You are dead!" }
                                p {
                                    +"Sua linha do tempo terminou. Reinicie para criar um novo personagem e tentar outra jornada."
                                }
                                button(type = ButtonType.button) {
                                    id = "restart-session"
                                    +"Reiniciar"
                                }
                            }
                        }
                    }
                    div {
                        id = "journey-recap"
                        classes = setOf("journey-recap", "hidden")
                        attributes["aria-hidden"] = "true"
                    }
                    div {
                        classes = setOf("equipment-panel", "player-equipment-panel", "player-hud")
                        div {
                            id = "player-status"
                            classes = setOf("player-status")
                        }
                        span {
                            classes = setOf("eyebrow", "panel-label")
                            +"Seus equipamentos"
                        }
                        div {
                            id = "player-equipment"
                            classes = setOf("equipment-list")
                        }
                    }
                    div {
                        id = "loader"
                        classes = setOf("loader", "hidden")
                        span { +"As palavras tomam forma..." }
                    }
                    form(method = FormMethod.post) {
                        id = "chat-form"
                        classes = setOf("chat-form")
                        if (npc.kind == NpcKind.MONSTER) {
                            p {
                                id = "encounter-lock"
                                classes = setOf("encounter-lock")
                                attributes["role"] = "status"
                                attributes["aria-live"] = "polite"
                                +"${npc.name} avança. Aguarde o primeiro golpe antes de agir."
                            }
                        }
                        div {
                            id = "steal-target"
                            classes = setOf("steal-target", "action-mode-panel", "steal-mode-panel")
                            attributes["role"] = "region"
                            attributes["aria-live"] = "polite"
                            attributes["aria-labelledby"] = "steal-target-title"
                            attributes["hidden"] = "hidden"
                            div {
                                classes = setOf("action-mode-heading")
                                div {
                                    classes = setOf("action-mode-identity")
                                    span {
                                        classes = setOf("action-mode-mark")
                                        attributes["aria-hidden"] = "true"
                                        +"SAQ"
                                    }
                                    div {
                                        span {
                                            classes = setOf("eyebrow")
                                            +"Intenção de saque"
                                        }
                                        strong {
                                            id = "steal-target-title"
                                            +"Escolha um item do NPC"
                                        }
                                    }
                                }
                                button(type = ButtonType.button) {
                                    id = "steal-target-close"
                                    classes = setOf("action-mode-close")
                                    attributes["aria-label"] = "Fechar modo de saque"
                                    +"x"
                                }
                            }
                            p {
                                id = "steal-target-copy"
                                +"Selecione uma peça no equipamento do NPC para marcá-la como alvo."
                            }
                        }
                        div {
                            id = "attack-hint"
                            classes = setOf("attack-hint", "action-mode-panel", "attack-mode-panel")
                            attributes["role"] = "region"
                            attributes["aria-labelledby"] = "attack-mode-title"
                            attributes["hidden"] = "hidden"
                            div {
                                classes = setOf("action-mode-heading")
                                div {
                                    classes = setOf("action-mode-identity")
                                    span {
                                        classes = setOf("action-mode-mark")
                                        attributes["aria-hidden"] = "true"
                                        +"ATQ"
                                    }
                                    div {
                                        span {
                                            classes = setOf("eyebrow")
                                            +"Intenção de combate"
                                        }
                                        strong {
                                            id = "attack-mode-title"
                                            +"Descreva seu golpe"
                                        }
                                    }
                                }
                                button(type = ButtonType.button) {
                                    id = "attack-hint-close"
                                    classes = setOf("action-mode-close")
                                    attributes["aria-label"] = "Fechar modo de ataque"
                                    +"x"
                                }
                            }
                            p {
                                +"Conte como pretende atacar. Se o alvo resistir, ele poderá revidar."
                            }
                        }
                        if (npc.kind == NpcKind.MERCHANT) {
                            div {
                                id = "trade-selector"
                                classes = setOf("trade-selector")
                                attributes["hidden"] = "hidden"
                                attributes["role"] = "region"
                                attributes["aria-labelledby"] = "trade-selector-title"
                                div {
                                    classes = setOf("trade-selector-heading")
                                    div {
                                        classes = setOf("trade-selector-identity")
                                        span {
                                            classes = setOf("action-mode-mark", "trade-mode-mark")
                                            attributes["aria-hidden"] = "true"
                                            +"NGC"
                                        }
                                        div {
                                            classes = setOf("trade-selector-copy")
                                            span {
                                                classes = setOf("eyebrow")
                                                +"Banca de Perigous"
                                            }
                                            strong {
                                                id = "trade-selector-title"
                                                +"Escolha uma mercadoria"
                                            }
                                        }
                                    }
                                    button(type = ButtonType.button) {
                                        id = "trade-selector-close"
                                        attributes["aria-label"] = "Fechar selecao de itens"
                                        +"x"
                                    }
                                    }
                                div {
                                    classes = setOf("trade-direction-toggle")
                                    attributes["role"] = "tablist"
                                    attributes["aria-label"] = "Tipo de negociação"
                                    button(type = ButtonType.button) {
                                        id = "trade-buy-direction"
                                        classes = setOf("trade-direction-button", "active")
                                        attributes["data-trade-direction"] = "BUY"
                                        attributes["role"] = "tab"
                                        attributes["aria-selected"] = "true"
                                        +"Comprar"
                                    }
                                    button(type = ButtonType.button) {
                                        id = "trade-sell-direction"
                                        classes = setOf("trade-direction-button")
                                        attributes["data-trade-direction"] = "SELL"
                                        attributes["role"] = "tab"
                                        attributes["aria-selected"] = "false"
                                        +"Oferecer"
                                    }
                                }
                                p {
                                    id = "trade-selector-helper"
                                    +"Escolha uma arma na banca de Perigous. O preço será revelado antes da confirmação."
                                }
                                div {
                                    id = "trade-items"
                                    classes = setOf("trade-items")
                                }
                            }
                        }
                        input(type = InputType.text, name = "message") {
                            id = "message"
                            placeholder = if (npc.kind == NpcKind.MONSTER) "O inimigo prepara o primeiro golpe..." else "Digite sua acao..."
                            autoComplete = "off"
                            disabled = npc.kind == NpcKind.MONSTER
                        }
                        div {
                            classes = setOf("mode-toggle")
                            attributes["aria-label"] = "Modo da mensagem"
                            if (npc.kind == NpcKind.MERCHANT) {
                                button(type = ButtonType.button) {
                                    id = "trade-mode"
                                    classes = setOf("mode-button", "trade-mode-button")
                                    attributes["data-mode"] = "trade"
                                    +"Negociar"
                                }
                            }
                            button(type = ButtonType.button) {
                                id = "talk-mode"
                                classes = setOf("mode-button", "active")
                                attributes["data-mode"] = "talk"
                                disabled = npc.kind == NpcKind.MONSTER
                                +"Falar"
                            }
                            button(type = ButtonType.button) {
                                id = "attack-mode"
                                classes = setOf("mode-button")
                                attributes["data-mode"] = "attack"
                                disabled = npc.kind == NpcKind.MONSTER
                                +"Atacar"
                            }
                            button(type = ButtonType.button) {
                                id = "steal-mode"
                                classes = setOf("mode-button")
                                attributes["data-mode"] = "steal"
                                disabled = npc.kind == NpcKind.MONSTER
                                +"Saquear"
                            }
                        }
                        button(type = ButtonType.submit) {
                            disabled = npc.kind == NpcKind.MONSTER
                            +"Enviar"
                        }
                    }
                }
                script(src = StaticAssets.CHAT_SCRIPT) {}
            }
        }

    private fun FlowContent.npcDetail(label: String, value: String) {
        div {
            span { +label }
            strong { +value }
        }
    }
}
