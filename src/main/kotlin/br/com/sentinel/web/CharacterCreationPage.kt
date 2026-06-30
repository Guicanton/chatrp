package br.com.sentinel.web

import kotlinx.html.ButtonType
import kotlinx.html.InputType
import kotlinx.html.body
import kotlinx.html.button
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h1
import kotlinx.html.h2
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

object CharacterCreationPage {
    fun render(): String =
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
                    classes = setOf("app-shell", "creation-screen")
                    div {
                        classes = setOf("journal-panel", "creation-panel")
                        span {
                            classes = setOf("eyebrow")
                            +"Linha do tempo inicial"
                        }
                        h1 { +"The Sentry" }
                        p {
                            classes = setOf("screen-copy")
                            +"Antes do primeiro passo, o mundo exige um nome e uma medida de coragem."
                        }
                        form {
                            id = "character-form"
                            classes = setOf("character-form")
                            div {
                                classes = setOf("field-block", "name-field")
                                span { +"Nome" }
                                input(type = InputType.text, name = "name") {
                                    id = "character-name"
                                    placeholder = "Ayla"
                                    autoComplete = "off"
                                }
                            }
                            div {
                                classes = setOf("attribute-grid")
                                attributeInput("attack", "Ataque")
                                attributeInput("defense", "Defesa")
                                attributeInput("agility", "Agilidade")
                                attributeInput("wisdom", "Sabedoria")
                            }
                            div {
                                classes = setOf("points-row")
                                h2 {
                                    span { +"Pontos restantes" }
                                    span {
                                        id = "remaining-points"
                                        +"10"
                                    }
                                }
                                p {
                                    id = "creation-message"
                                    +"Distribua exatamente 10 pontos."
                                }
                            }
                            button(type = ButtonType.submit) {
                                id = "start-session"
                                disabled = true
                                +"Iniciar jornada"
                            }
                        }
                    }
                }
                script(src = "/scripts/chat.js") {}
            }
        }
}

private fun kotlinx.html.FlowContent.attributeInput(id: String, label: String) {
    div {
        classes = setOf("field-block")
        span { +label }
        input(type = InputType.number, name = id) {
            this.id = id
            min = "0"
            max = "20"
            value = "0"
        }
    }
}
