package br.com.sentinel.web

import kotlinx.html.FlowContent
import kotlinx.html.classes
import kotlinx.html.div
import kotlinx.html.id
import kotlinx.html.small
import kotlinx.html.span
import kotlinx.html.strong

fun FlowContent.playerProgressionHeader() {
    div {
        id = "player-progression"
        classes = setOf("player-progression", "player-progression-loading")
        attributes["aria-live"] = "polite"
        span {
            classes = setOf("eyebrow")
            +"Level"
        }
        strong { +"1" }
        div {
            classes = setOf("experience-track")
            attributes["aria-label"] = "Experiencia"
            div {
                classes = setOf("experience-track-fill")
            }
        }
        small { +"0 / 100 EXP" }
        span {
            id = "header-gold-balance"
            classes = setOf("header-gold-balance")
            attributes["aria-label"] = "Saldo: 0 moedas de ouro"
            span {
                classes = setOf("gold-coin-mark")
                attributes["aria-hidden"] = "true"
                +"G"
            }
            strong { +"0" }
        }
    }
}
