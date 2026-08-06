package br.com.sentinel.web

import br.com.sentinel.world.RegionDefinition
import br.com.sentinel.world.WorldSoundtracks
import kotlinx.html.ButtonType
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.button
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.head
import kotlinx.html.html
import kotlinx.html.id
import kotlinx.html.img
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.html.span
import kotlinx.html.stream.createHTML
import kotlinx.html.title

object MainMapPage {
    fun render(regions: List<RegionDefinition>): String =
        "<!doctype html>\n" + createHTML().html {
            lang = "pt-BR"
            head {
                meta { charset = "UTF-8" }
                meta {
                    name = "viewport"
                    content = "width=device-width, initial-scale=1.0, viewport-fit=cover"
                }
                title("ChatRP - Mapa")
                link(rel = "stylesheet", href = StaticAssets.STYLES)
            }
            body {
                main {
                    classes = setOf("app-shell", "sentry-frame", "npc-screen")
                    attributes["data-soundtrack-src"] = WorldSoundtracks.MAIN_MAP
                    attributes["data-soundtrack-title"] = "Mapa principal"
                    sentryTopbar()
                    div { classes = setOf("map-backdrop") }
                    div {
                        classes = setOf("journal-panel", "hub-content", "map-stage")
                        div {
                            classes = setOf("map-copy")
                            div {
                                classes = setOf("map-copy-text")
                                span {
                                    classes = setOf("eyebrow")
                                    +"Mapa do mundo"
                                }
                                h1 { +"Escolha uma regiao" }
                                p {
                                    classes = setOf("screen-copy")
                                    +"Entre em uma regiao para encontrar personagens, caminhos e segredos locais."
                                }
                            }
                            div {
                                classes = setOf("map-copy-hint")
                                span {
                                    classes = setOf("eyebrow")
                                    +"Interacao"
                                }
                                p { +"Arraste o mapa e escolha um ponto de viagem." }
                            }
                        }
                        div {
                            id = "map-viewport"
                            classes = setOf("map-viewport")
                            div {
                                id = "map-canvas"
                                classes = setOf("map-canvas")
                                div {
                                    classes = setOf("region-grid")
                                    regions.forEachIndexed { index, region ->
                                        a(href = "/regions/${region.id.slug}") {
                                            classes = setOf("region-card", "region-marker-${index + 1}")
                                            div {
                                                classes = setOf("region-card-media")
                                                img(src = region.image, alt = "Mapa de ${region.name}") {
                                                    classes = setOf("region-card-image")
                                                }
                                            }
                                            div {
                                                classes = setOf("region-card-body")
                                                h2 { +region.name }
                                                span { +region.teaser }
                                                p {
                                                    classes = setOf("npc-card-copy")
                                                    +"Abrir regiao"
                                                }
                                            }
                                            span {
                                                classes = setOf("region-card-signal")
                                                attributes["aria-hidden"] = "true"
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        div {
                            classes = setOf("diary-panel")
                            div {
                                span {
                                    classes = setOf("eyebrow")
                                    +"Diario"
                                }
                                p { +"O mundo se abre em regioes. Cada uma guarda seus proprios encontros." }
                            }
                            div {
                                span {
                                    classes = setOf("eyebrow")
                                    +"Proximo"
                                }
                                p { +"Escolha uma regiao para revelar os NPCs daquele lugar." }
                            }
                        }
                    }
                }
                script(src = StaticAssets.CHAT_SCRIPT) {}
            }
        }
}

private fun kotlinx.html.FlowContent.sentryTopbar() {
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
