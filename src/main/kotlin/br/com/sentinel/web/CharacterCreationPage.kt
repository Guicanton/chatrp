package br.com.sentinel.web

import br.com.sentinel.game.session.PLAYER_NAME_MAX_LENGTH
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
import kotlinx.html.img
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.html.span
import kotlinx.html.strong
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
                    content = "width=device-width, initial-scale=1.0, viewport-fit=cover"
                }
                title("ChatRP")
                link(rel = "stylesheet", href = StaticAssets.STYLES)
            }
            body {
                main {
                    classes = setOf("app-shell", "sentry-frame", "creation-screen")
                    div {
                        classes = setOf("creation-home-brand")
                        span {
                            classes = setOf("brand-kicker")
                            +"Chat roleplay"
                        }
                        span {
                            classes = setOf("brand-title")
                            +"ChatRP"
                        }
                    }
                    div {
                        classes = setOf("creation-stage")
                        div {
                            classes = setOf("journal-panel", "creation-panel")
                            span {
                                classes = setOf("eyebrow")
                                +"Jornada"
                            }
                            div {
                                classes = setOf("journey-steps")
                                span {
                                    classes = setOf("active")
                                    +"1 Criacao"
                                }
                                span { +"2 Mapa" }
                                span { +"3 Conversa" }
                            }
                            h1 { +"Crie seu personagem" }
                            p {
                                classes = setOf("screen-copy")
                                +"Escolhas moldam historias. Atribua seus pontos antes de cruzar o vale."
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
                                        attributes["maxlength"] = PLAYER_NAME_MAX_LENGTH.toString()
                                        attributes["aria-describedby"] = "character-name-feedback"
                                        attributes["aria-invalid"] = "false"
                                        attributes["aria-label"] = "Nome do personagem, máximo de $PLAYER_NAME_MAX_LENGTH caracteres"
                                    }
                                    p {
                                        id = "character-name-feedback"
                                        classes = setOf("name-feedback")
                                        attributes["aria-live"] = "polite"
                                        +"Comece com maiúscula; use letras, hífen e no máximo um espaço."
                                    }
                                }
                                div {
                                    classes = setOf("avatar-choice")
                                    div {
                                        classes = setOf("avatar-choice-heading")
                                        span { +"Escolha seu avatar" }
                                    }
                                    div {
                                        classes = setOf("avatar-option-list")
                                        button(type = ButtonType.button) {
                                            classes = setOf("avatar-option")
                                            attributes["data-avatar"] = "MALE"
                                            attributes["aria-pressed"] = "false"
                                            attributes["aria-label"] = "Selecionar primeiro avatar"
                                            img(src = "/images/players/male-default-character.png", alt = "") {}
                                        }
                                        button(type = ButtonType.button) {
                                            classes = setOf("avatar-option")
                                            attributes["data-avatar"] = "FEMALE"
                                            attributes["aria-pressed"] = "false"
                                            attributes["aria-label"] = "Selecionar segundo avatar"
                                            img(src = "/images/players/female-default-character.png", alt = "") {}
                                        }
                                        button(type = ButtonType.button) {
                                            classes = setOf("avatar-option")
                                            attributes["data-avatar"] = "MALE_2"
                                            attributes["aria-pressed"] = "false"
                                            attributes["aria-label"] = "Selecionar terceiro avatar"
                                            img(src = "/images/players/male-default-character-2.png", alt = "") {}
                                        }
                                        button(type = ButtonType.button) {
                                            classes = setOf("avatar-option")
                                            attributes["data-avatar"] = "FEMALE_2"
                                            attributes["aria-pressed"] = "false"
                                            attributes["aria-label"] = "Selecionar quarto avatar"
                                            img(src = "/images/players/female-default-character-2.png", alt = "") {}
                                        }
                                    }
                                    input(type = InputType.hidden, name = "avatar") { id = "player-avatar"; value = "" }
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
                                    div {
                                        classes = setOf("points-orb")
                                        span {
                                            id = "remaining-points"
                                            +"10"
                                        }
                                    }
                                    div {
                                        h2 { +"Pontos restantes" }
                                        p {
                                            id = "creation-message"
                                            +"Distribua exatamente 10 pontos."
                                        }
                                    }
                                }
                                button(type = ButtonType.submit) {
                                    id = "start-session"
                                    disabled = true
                                    +"Iniciar jornada"
                                }
                            }
                        }
                        div {
                            classes = setOf("creation-companion")
                            div {
                                classes = setOf("map-vignette")
                            }
                            div {
                                classes = setOf("creation-avatar-preview")
                                attributes["aria-hidden"] = "true"
                                img(src = "/images/players/male-default-character.png", alt = "") {
                                    id = "creation-avatar-preview-primary"
                                }
                                img(src = "/images/players/male-default-character.png", alt = "") {
                                    id = "creation-avatar-preview-secondary"
                                }
                            }
                            div {
                                classes = setOf("creation-companion-copy")
                                span {
                                    classes = setOf("creation-companion-step")
                                    attributes["aria-hidden"] = "true"
                                    +"02"
                                }
                                div {
                                    classes = setOf("creation-companion-text")
                                    span {
                                        classes = setOf("creation-companion-label")
                                        +"Próxima etapa"
                                    }
                                    h2 { +"Explore o mapa" }
                                    p { +"Encontre viajantes, descubra segredos e escolha seu caminho." }
                                }
                            }
                        }
                    }
                div {
                    classes = setOf("creation-ranking-access")
                        button(type = ButtonType.button) {
                            id = "adventurer-rankings-trigger"
                            classes = setOf("adventurer-rankings-trigger")
                            attributes["aria-haspopup"] = "dialog"
                            attributes["aria-controls"] = "adventurer-rankings-overlay"
                            +"Melhores aventureiros"
                        }
                    }
                }
                div {
                    id = "mobile-screen-notice"
                    classes = setOf("mobile-screen-notice")
                    attributes["role"] = "status"
                    attributes["aria-live"] = "polite"
                    attributes["aria-atomic"] = "true"
                    attributes["aria-hidden"] = "true"
                    div {
                        classes = setOf("mobile-screen-notice-card")
                        span {
                            classes = setOf("mobile-screen-notice-mark")
                            attributes["aria-hidden"] = "true"
                            +"◇"
                        }
                        div {
                            classes = setOf("mobile-screen-notice-copy")
                            strong { +"Uma nota antes da jornada" }
                            p { +"ChatRP ainda está sendo refinado para telas pequenas. Você pode seguir normalmente; mapas e combates ficam mais confortáveis em uma tela maior." }
                        }
                        button(type = ButtonType.button) {
                            id = "mobile-screen-notice-close"
                            classes = setOf("mobile-screen-notice-close")
                            attributes["aria-label"] = "Fechar aviso sobre telas pequenas"
                            +"Continuar"
                        }
                    }
                }
                div {
                    id = "adventurer-rankings-overlay"
                    classes = setOf("adventurer-rankings-overlay", "hidden")
                    attributes["aria-hidden"] = "true"
                    div {
                        classes = setOf("adventurer-rankings-dialog")
                        attributes["role"] = "dialog"
                        attributes["aria-modal"] = "true"
                        attributes["aria-labelledby"] = "adventurer-rankings-title"
                        div {
                            classes = setOf("adventurer-rankings-header")
                            div {
                                span {
                                    classes = setOf("eyebrow")
                                    +"Salão das crônicas"
                                }
                                h2 {
                                    id = "adventurer-rankings-title"
                                    +"Melhores aventureiros"
                                }
                                p { +"Jornadas encerradas, preservadas para inspirar a próxima travessia." }
                            }
                            button(type = ButtonType.button) {
                                id = "adventurer-rankings-close"
                                classes = setOf("adventurer-rankings-close")
                                attributes["aria-label"] = "Fechar melhores aventureiros"
                                +"×"
                            }
                        }
                        div {
                            classes = setOf("adventurer-rankings-tabs")
                            attributes["role"] = "tablist"
                            attributes["aria-label"] = "Listas de aventureiros"
                            button(type = ButtonType.button) {
                                classes = setOf("active")
                                attributes["role"] = "tab"
                                attributes["data-ranking-tab"] = "best"
                                attributes["aria-selected"] = "true"
                                +"Melhores aventureiros"
                            }
                            button(type = ButtonType.button) {
                                attributes["role"] = "tab"
                                attributes["data-ranking-tab"] = "recent"
                                attributes["aria-selected"] = "false"
                                +"Aventureiros recentes"
                            }
                        }
                        div {
                            id = "adventurer-rankings-content"
                            classes = setOf("adventurer-rankings-content")
                            attributes["aria-live"] = "polite"
                        }
                    }
                }
                script(src = StaticAssets.CHAT_SCRIPT) {}
            }
        }
}

private fun kotlinx.html.FlowContent.attributeInput(id: String, label: String) {
    div {
        classes = setOf("field-block", "attribute-field", "attribute-$id")
        span { +label }
        div {
            classes = setOf("attribute-stepper")
            button(type = ButtonType.button) {
                classes = setOf("attribute-stepper-button")
                attributes["data-attribute-step"] = "-1"
                attributes["data-target"] = id
                attributes["aria-label"] = "Diminuir $label"
                +"−"
            }
            input(type = InputType.number, name = id) {
                this.id = id
                min = "0"
                max = "10"
                step = "1"
                value = "0"
                attributes["inputmode"] = "numeric"
            }
            button(type = ButtonType.button) {
                classes = setOf("attribute-stepper-button")
                attributes["data-attribute-step"] = "1"
                attributes["data-target"] = id
                attributes["aria-label"] = "Aumentar $label"
                +"+"
            }
        }
    }
}
