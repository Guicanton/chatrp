package br.com.sentinel.web

import br.com.sentinel.npc.NpcDefinition
import kotlinx.html.ButtonType
import kotlinx.html.FormMethod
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
import kotlinx.html.input
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.html.span
import kotlinx.html.stream.createHTML
import kotlinx.html.title

object ConversationPage {
    fun render(npc: NpcDefinition): String =
        "<!doctype html>\n" + createHTML().html {
            lang = "pt-BR"
            head {
                meta { charset = "UTF-8" }
                meta {
                    name = "viewport"
                    content = "width=device-width, initial-scale=1.0"
                }
                title("The Sentry - ${npc.name}")
                link(rel = "stylesheet", href = "/styles/sentinel.css")
            }
            body {
                main {
                    id = "conversation"
                    classes = setOf("app-shell", "journal-panel", "conversation-screen")
                    attributes["data-npc-id"] = npc.id.value
                    a(href = "/npcs") {
                        classes = setOf("floating-nav")
                        +"Mapa"
                    }
                    div {
                        classes = setOf("conversation-header")
                        div {
                            span {
                                classes = setOf("eyebrow")
                                +npc.location
                            }
                            h1 { +npc.name }
                            p {
                                classes = setOf("screen-copy")
                                +"A conversa pertence somente a este encontro."
                            }
                        }
                    }
                    div {
                        classes = setOf("equipment-panel", "npc-equipment-panel")
                        span {
                            classes = setOf("eyebrow")
                            +"Equipamentos do NPC"
                        }
                        div {
                            id = "npc-equipment"
                            classes = setOf("equipment-list")
                        }
                    }
                    div {
                        id = "messages"
                        classes = setOf("messages", "narrative-messages")
                        div {
                            classes = setOf("message", "sentinel")
                            div {
                                classes = setOf("message-markdown")
                                +"*${npc.name} observa sua chegada em silêncio.*"
                            }
                        }
                    }
                    div {
                        classes = setOf("equipment-panel", "player-equipment-panel")
                        div {
                            id = "player-status"
                            classes = setOf("player-status")
                        }
                        span {
                            classes = setOf("eyebrow")
                            +"Seus equipamentos"
                        }
                        div {
                            id = "player-equipment"
                            classes = setOf("equipment-list")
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
                    div {
                        id = "loader"
                        classes = setOf("loader", "hidden")
                        span { +"As palavras tomam forma..." }
                    }
                    form(method = FormMethod.post) {
                        id = "chat-form"
                        classes = setOf("chat-form")
                        input(type = InputType.text, name = "message") {
                            id = "message"
                            placeholder = "Fale com ${npc.name}..."
                            autoComplete = "off"
                        }
                        div {
                            classes = setOf("mode-toggle")
                            attributes["aria-label"] = "Modo da mensagem"
                            button(type = ButtonType.button) {
                                id = "talk-mode"
                                classes = setOf("mode-button", "active")
                                attributes["data-mode"] = "talk"
                                +"Falar"
                            }
                            button(type = ButtonType.button) {
                                id = "attack-mode"
                                classes = setOf("mode-button")
                                attributes["data-mode"] = "attack"
                                +"Atacar"
                            }
                        }
                        button(type = ButtonType.submit) { +"Enviar" }
                    }
                }
                script(src = "/scripts/chat.js") {}
            }
        }
}
