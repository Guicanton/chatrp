package br.com.sentinel.web

import br.com.sentinel.chat.ChatMessage
import br.com.sentinel.chat.ChatRole
import br.com.sentinel.lore.LoreIndexSnapshot
import kotlinx.html.ButtonType
import kotlinx.html.FlowContent
import kotlinx.html.FormMethod
import kotlinx.html.InputType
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
import kotlinx.html.role
import kotlinx.html.script
import kotlinx.html.span
import kotlinx.html.stream.createHTML
import kotlinx.html.title

object ChatPage {
    fun render(messages: List<ChatMessage>, snapshot: LoreIndexSnapshot): String =
        "<!doctype html>\n" + createHTML().html {
            lang = "pt-BR"
            head {
                meta { charset = "UTF-8" }
                meta {
                    name = "viewport"
                    content = "width=device-width, initial-scale=1.0"
                }
                title("The Sentry")
                link(rel = "stylesheet", href = "/styles/sentinel.css")
            }
            body {
                main {
                    classes = setOf("chat-shell")
                    div {
                        classes = setOf("chat-header")
                        div {
                            classes = setOf("title-block")
                            span {
                                classes = setOf("sigil")
                                +"</>"
                            }
                            h1 { +"The Sentry" }
                        }
                        div {
                            classes = setOf("index-panel")
                            span { +"lore:${snapshot.sources}" }
                            span { +"chunks:${snapshot.chunks}" }
                            button(classes = "reindex-button", type = ButtonType.button) {
                                id = "reindex"
                                +"reindex"
                            }
                        }
                    }

                    div {
                        id = "messages"
                        classes = setOf("messages")
                        if (messages.isEmpty()) {
                            welcomeMessage()
                        } else {
                            messages.forEach { message ->
                                messageBubble(message)
                            }
                        }
                    }

                    div {
                        id = "loader"
                        classes = setOf("loader", "hidden")
                        div {
                            classes = setOf("sword")
                            +"<|===>"
                        }
                        span { +"consultando os arquivos da sentry..." }
                    }

                    form(method = FormMethod.post) {
                        id = "chat-form"
                        classes = setOf("chat-form")
                        input(type = InputType.text, name = "message") {
                            id = "message"
                            placeholder = "pergunte sobre a lore..."
                            autoComplete = "off"
                        }
                        button(type = ButtonType.submit) { +"enviar" }
                    }
                }
                script(src = "/scripts/chat.js") {}
            }
        }

    private fun FlowContent.welcomeMessage() {
        div {
            classes = setOf("message", "sentinel")
            div {
                classes = setOf("message-markdown")
                +"""
                ## A vigilia comeca
                
                Pergunte sobre o portao, o juramento da sentry ou qualquer fragmento de lore guardado em `lore/`.
                """.trimIndent()
            }
        }
    }

    private fun FlowContent.messageBubble(message: ChatMessage) {
        div {
            classes = setOf("message", if (message.role == ChatRole.USER) "user" else "sentinel")
            div {
                classes = setOf("message-markdown")
                +message.content
            }
        }
    }
}
