package br.com.sentinel.web

import br.com.sentinel.npc.NpcDefinition
import kotlinx.html.a
import kotlinx.html.body
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.h1
import kotlinx.html.h2
import kotlinx.html.head
import kotlinx.html.html
import kotlinx.html.lang
import kotlinx.html.link
import kotlinx.html.main
import kotlinx.html.meta
import kotlinx.html.p
import kotlinx.html.script
import kotlinx.html.span
import kotlinx.html.stream.createHTML
import kotlinx.html.title

object NpcSelectionPage {
    fun render(npcs: List<NpcDefinition>): String =
        "<!doctype html>\n" + createHTML().html {
            lang = "pt-BR"
            head {
                meta { charset = "UTF-8" }
                meta {
                    name = "viewport"
                    content = "width=device-width, initial-scale=1.0"
                }
                title("The Sentry - Caminhos")
                link(rel = "stylesheet", href = "/styles/sentinel.css")
            }
            body {
                main {
                    classes = setOf("app-shell", "npc-screen")
                    div { classes = setOf("map-backdrop") }
                    div {
                        classes = setOf("journal-panel", "hub-content")
                        span {
                            classes = setOf("eyebrow")
                            +"Mapa do vale"
                        }
                        h1 { +"Escolha uma voz no caminho" }
                        p {
                            classes = setOf("screen-copy")
                            +"Em cada caminho, um propósito. Em cada escolha, um destino oculto."
                        }
                        div {
                            classes = setOf("npc-grid")
                            npcs.forEach { npc ->
                                a(href = "/conversation/${npc.id.value}") {
                                    classes = setOf("npc-card")
                                    attributes["data-npc-id"] = npc.id.value
                                    div {
                                        classes = setOf("portrait-mark")
                                        +npc.name.take(1)
                                    }
                                    div {
                                        h2 { +npc.name }
                                        span { +npc.location }
                                        p {
                                            classes = setOf("npc-card-copy")
                                            +"Abrir conversa"
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                script(src = "/scripts/chat.js") {}
            }
        }
}
