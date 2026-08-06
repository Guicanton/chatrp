package br.com.sentinel.web

import br.com.sentinel.game.house.HouseDefinition
import kotlinx.html.ButtonType
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.button
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.head
import kotlinx.html.html
import kotlinx.html.id
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.html.section
import kotlinx.html.span
import kotlinx.html.strong
import kotlinx.html.stream.createHTML
import kotlinx.html.title

object HousePage {
    fun render(house: HouseDefinition): String =
        "<!doctype html>\n" + createHTML().html {
            lang = "pt-BR"
            head {
                meta { charset = "UTF-8" }
                meta {
                    name = "viewport"
                    content = "width=device-width, initial-scale=1.0, viewport-fit=cover"
                }
                title("ChatRP - ${house.name}")
                link(rel = "stylesheet", href = StaticAssets.STYLES)
            }
            body {
                main {
                    id = "house-screen"
                    classes = setOf("app-shell", "sentry-frame", "house-screen")
                    attributes["data-house-id"] = house.id.value
                    house.subregion.soundtrack?.let { soundtrack ->
                        attributes["data-soundtrack-src"] = soundtrack
                        attributes["data-soundtrack-title"] = house.subregion.title
                    }
                    houseTopbar(house)
                    section {
                        classes = setOf("house-interior")
                        div {
                            id = "house-interior-art"
                            classes = setOf("house-interior-art", "is-loading")
                            attributes["role"] = "img"
                            attributes["aria-label"] = "Interior de ${house.name}"
                            div {
                                classes = setOf("house-loading-copy")
                                span { classes = setOf("eyebrow"); +"Abrindo as portas" }
                                p { +"Preparando sua residência..." }
                            }
                        }
                        div {
                            classes = setOf("house-deed-panel")
                            div {
                                classes = setOf("house-deed-identity")
                                span { classes = setOf("house-seal"); attributes["aria-hidden"] = "true"; +"⌂" }
                                div {
                                    span { classes = setOf("eyebrow"); +"Sua residência" }
                                    h1 { +house.name }
                                    p { id = "house-location"; +house.location }
                                }
                            }
                            div {
                                classes = setOf("house-stage-summary")
                                span { +"Estágio atual" }
                                strong { id = "house-current-stage"; +"—" }
                                div {
                                    id = "house-stage-track"
                                    classes = setOf("house-stage-track")
                                    (1..4).forEach { stage -> span { attributes["data-stage"] = stage.toString(); +stage.toString() } }
                                }
                            }
                            div {
                                classes = setOf("house-next-upgrade")
                                span { classes = setOf("eyebrow"); +"Próxima melhoria" }
                                div { id = "house-upgrade-requirements"; classes = setOf("house-resource-list") }
                            }
                            a(href = "/regions/${house.subregion.slug}") {
                                classes = setOf("house-return-button")
                                attributes["data-region-travel-name"] = house.subregion.title
                                +"Voltar para ${house.subregion.title}"
                            }
                        }
                        p {
                            id = "house-feedback"
                            classes = setOf("house-feedback")
                            attributes["role"] = "status"
                            attributes["aria-live"] = "polite"
                        }
                    }
                }
                script(src = StaticAssets.CHAT_SCRIPT) {}
            }
        }
}

private fun kotlinx.html.FlowContent.houseTopbar(house: HouseDefinition) {
    div {
        classes = setOf("sentry-topbar")
        div { classes = setOf("sentry-brand"); span { +"ChatRP" } }
        playerProgressionHeader()
        div {
            classes = setOf("sentry-tabs")
            span { classes = setOf("active"); +"Casa" }
        }
        if (house.subregion.soundtrack != null) {
            button(type = ButtonType.button) {
                id = "soundtrack-toggle"
                classes = setOf("soundtrack-toggle")
                attributes["aria-label"] = "Silenciar trilha sonora"
                attributes["aria-pressed"] = "false"
                +"Som"
            }
        }
    }
}
