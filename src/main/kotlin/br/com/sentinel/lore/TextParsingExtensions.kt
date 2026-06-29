package br.com.sentinel.lore

import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension

private val supportedLoreExtensions = setOf("md", "txt")
private val tokenRegex = Regex("[\\p{L}\\p{N}]+")

fun Path.isSupportedLoreFile(): Boolean = extension.lowercase() in supportedLoreExtensions

fun Path.toLoreTitle(): String =
    nameWithoutExtension
        .replace('-', ' ')
        .replace('_', ' ')
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word -> word.replaceFirstChar { it.titlecase() } }
        .ifBlank { "Untitled Lore" }

fun String.normalizedWhitespace(): String =
    replace("\r\n", "\n")
        .replace('\r', '\n')
        .lines()
        .joinToString("\n") { it.trim() }
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()

fun String.searchTokens(): Set<String> =
    tokenRegex.findAll(lowercase())
        .map { it.value }
        .filter { it.length > 2 }
        .toSet()

