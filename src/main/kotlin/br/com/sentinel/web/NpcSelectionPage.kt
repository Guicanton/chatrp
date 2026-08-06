package br.com.sentinel.web

import br.com.sentinel.npc.NpcDefinition
import br.com.sentinel.game.chest.ChestDefinition
import br.com.sentinel.game.house.HouseDefinition
import br.com.sentinel.game.house.HouseStage
import br.com.sentinel.world.RegionDefinition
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
import kotlinx.html.small
import kotlinx.html.span
import kotlinx.html.strong
import kotlinx.html.stream.createHTML
import kotlinx.html.title

object NpcSelectionPage {
    fun render(
        region: RegionDefinition,
        npcs: List<NpcDefinition>,
        houses: List<HouseDefinition> = emptyList(),
        chests: List<ChestDefinition> = emptyList(),
        parentRegion: RegionDefinition? = null,
        subregions: List<RegionDefinition> = emptyList(),
    ): String =
        "<!doctype html>\n" + createHTML().html {
            lang = "pt-BR"
            head {
                meta { charset = "UTF-8" }
                meta {
                    name = "viewport"
                    content = "width=device-width, initial-scale=1.0, viewport-fit=cover"
                }
                title("ChatRP - ${region.name}")
                link(rel = "stylesheet", href = StaticAssets.STYLES)
            }
            body {
                main {
                    classes = setOf("app-shell", "sentry-frame", "npc-screen")
                    attributes["data-region-slug"] = region.id.slug
                    region.soundtrack?.let { soundtrack ->
                        attributes["data-soundtrack-src"] = soundtrack
                        attributes["data-soundtrack-title"] = region.name
                    }
                    sentryTopbar(showSoundtrack = region.soundtrack != null)
                    div { classes = setOf("map-backdrop") }
                    div {
                        classes = setOf("journal-panel", "hub-content", "map-stage")
                        div {
                            classes = setOf("map-copy")
                            div {
                                classes = setOf("map-copy-text")
                                span {
                                    classes = setOf("eyebrow")
                                    +"Regiao"
                                }
                                h1 { +region.name }
                                p {
                                    classes = setOf("screen-copy")
                                    +region.description
                                }
                            }
                            div {
                                classes = setOf("map-copy-hint")
                                parentRegion?.let { parent ->
                                    a(href = "/regions/${parent.id.slug}") {
                                        classes = setOf("map-route-back")
                                        attributes["data-region-travel-name"] = parent.name
                                        +"← Voltar para ${parent.name}"
                                    }
                                } ?: run {
                                    a(href = "/npcs") {
                                        classes = setOf("map-route-back")
                                        attributes["data-region-travel-name"] = "Mapa principal"
                                        +"← Voltar ao mapa principal"
                                    }
                                }
                                span {
                                    classes = setOf("eyebrow")
                                    +"Exploracao"
                                }
                                p {
                                    +if (subregions.isEmpty()) {
                                        "Arraste o mapa para encontrar personagens sem cobrir os pontos clicaveis."
                                    } else {
                                        "Arraste o mapa para encontrar uma rota para a proxima area."
                                    }
                                }
                            }
                        }
                        div {
                            id = "map-viewport"
                            classes = setOf("map-viewport")
                            div {
                                id = "map-canvas"
                                classes = setOf("map-canvas")
                                attributes["style"] = "--map-image: url('${region.image}')"
                                div {
                                    classes = setOf("npc-grid")
                                    npcs.forEachIndexed { index, npc ->
                                        a(href = "/conversation/${npc.id.value}") {
                                            classes = setOf("npc-card", "npc-marker-${index + 1}")
                                            attributes["data-npc-id"] = npc.id.value
                                            attributes["style"] = "left: ${npc.mapPosition.left}%; top: ${npc.mapPosition.top}%"
                                            div {
                                                classes = setOf("portrait-mark")
                                                if (npc.avatar != null) {
                                                    val avatar = npc.avatar
                                                    img(src = avatar, alt = "Avatar de ${npc.name}") {
                                                        classes = setOf("npc-avatar-image")
                                                    }
                                                } else {
                                                    +npc.name.take(1)
                                                }
                                            }
                                            div {
                                                classes = setOf("npc-card-body")
                                                h2 { +npc.name }
                                                div {
                                                    classes = setOf("npc-card-meta")
                                                    span { +npc.location }
                                                    if (npc.kind == br.com.sentinel.npc.NpcKind.MONSTER) {
                                                        span {
                                                            classes = setOf("npc-aggression-flag")
                                                            attributes["aria-label"] = "Criatura hostil"
                                                            +"Hostil"
                                                        }
                                                    } else if (npc.kind == br.com.sentinel.npc.NpcKind.MERCHANT) {
                                                        span {
                                                            classes = setOf("npc-merchant-flag")
                                                            attributes["aria-label"] = "Mercador disponivel"
                                                            +"Mercador"
                                                        }
                                                    }
                                                }
                                                p {
                                                    classes = setOf("npc-card-copy")
                                                    +"Abrir conversa"
                                                }
                                            }
                                            span {
                                                classes = setOf("npc-card-signal")
                                                attributes["aria-hidden"] = "true"
                                            }
                                        }
                                    }
                                    subregions.forEach { subregion ->
                                        val position = requireNotNull(subregion.mapPosition) {
                                            "Nested region ${subregion.id.slug} must define a map position."
                                        }
                                        a(href = "/regions/${subregion.id.slug}") {
                                            classes = setOf("region-card", "region-subregion-card")
                                            attributes["data-region-travel-name"] = subregion.name
                                            attributes["style"] = "left: ${position.left}%; top: ${position.top}%"
                                            div {
                                                classes = setOf("region-card-media")
                                                img(src = subregion.image, alt = "Mapa de ${subregion.name}") {
                                                    classes = setOf("region-card-image")
                                                }
                                            }
                                            div {
                                                classes = setOf("region-card-body")
                                                h2 { +subregion.name }
                                                span { +subregion.teaser }
                                                p {
                                                    classes = setOf("npc-card-copy")
                                                    +"Viajar para esta area"
                                                }
                                            }
                                            span {
                                                classes = setOf("region-card-signal")
                                                attributes["aria-hidden"] = "true"
                                            }
                                        }
                                    }
                                    houses.forEach { house ->
                                        div {
                                            classes = setOf("house-map-card")
                                            attributes["data-house-card"] = house.id.value
                                            attributes["data-house-id"] = house.id.value
                                            attributes["data-house-region"] = house.subregion.slug
                                            div {
                                                classes = setOf("house-map-card-heading")
                                                div {
                                                    classes = setOf("house-map-preview")
                                                    img(
                                                        src = house.stageImages.getValue(HouseStage.STAGE_1),
                                                        alt = "Vista do estágio 1 de ${house.name}",
                                                    ) {
                                                        classes = setOf("house-map-preview-image")
                                                        attributes["data-house-image"] = ""
                                                    }
                                                    span {
                                                        classes = setOf("house-map-preview-stage")
                                                        attributes["data-house-image-stage"] = ""
                                                        +"Estágio 1"
                                                    }
                                                    span {
                                                        classes = setOf("house-sale-seal")
                                                        attributes["data-house-sale-seal"] = ""
                                                        +"À venda"
                                                    }
                                                }
                                                div {
                                                    classes = setOf("house-map-card-copy")
                                                    h2 { +house.name }
                                                    p { +house.location }
                                                }
                                            }
                                            div {
                                                classes = setOf("house-map-state")
                                                span { attributes["data-house-status"] = ""; +"Residência à venda" }
                                                strong {
                                                    attributes["data-house-price"] = ""
                                                    attributes["hidden"] = ""
                                                }
                                            }
                                            div {
                                                attributes["data-house-upgrade"] = ""
                                                classes = setOf("house-map-upgrade", "hidden")
                                            }
                                            button(type = ButtonType.button) {
                                                classes = setOf("house-map-action")
                                                attributes["data-house-action"] = "preview"
                                                attributes["aria-haspopup"] = "dialog"
                                                +"Conhecer residência"
                                            }
                                            p {
                                                classes = setOf("house-map-feedback")
                                                attributes["data-house-feedback"] = ""
                                                attributes["role"] = "status"
                                                attributes["aria-live"] = "polite"
                                            }
                                        }
                                    }
                                    chests.forEach { chest ->
                                        button(type = ButtonType.button) {
                                            classes = setOf("chest-map-marker")
                                            attributes["data-chest-card"] = chest.id.value
                                            attributes["data-chest-id"] = chest.id.value
                                            attributes["style"] =
                                                "left: ${chest.mapPosition.left}%; top: ${chest.mapPosition.top}%"
                                            attributes["aria-haspopup"] = "dialog"
                                            attributes["aria-label"] = "Abrir ${chest.name}"
                                            div {
                                                classes = setOf("chest-map-art")
                                                attributes["aria-hidden"] = "true"
                                                span { classes = setOf("chest-map-lid") }
                                                span { classes = setOf("chest-map-body") }
                                                span { classes = setOf("chest-map-lock") }
                                            }
                                            div {
                                                classes = setOf("chest-map-copy")
                                                span {
                                                    classes = setOf("chest-map-kicker")
                                                    attributes["data-chest-kicker"] = ""
                                                    +"Tesouro selado"
                                                }
                                                strong { +chest.name }
                                                small {
                                                    attributes["data-chest-action-copy"] = ""
                                                    +"Abrir baú"
                                                }
                                            }
                                            span {
                                                classes = setOf("chest-map-pulse")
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
                                p { +"Voce entrou em ${region.name}. O lugar observa antes de responder." }
                            }
                            div {
                                span {
                                    classes = setOf("eyebrow")
                                    +"Proximo"
                                }
                                p {
                                    +if (subregions.isEmpty()) {
                                        "Escolha um personagem para iniciar uma conversa nesta regiao."
                                    } else {
                                        "Siga um dos caminhos para descobrir a proxima area."
                                    }
                                }
                            }
                        }
                    }
                }
                script(src = StaticAssets.CHAT_SCRIPT) {}
            }
        }
}

private fun kotlinx.html.FlowContent.sentryTopbar(showSoundtrack: Boolean) {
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
        if (showSoundtrack) {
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
}
