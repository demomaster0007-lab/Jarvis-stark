package com.example.engine

import java.net.URLEncoder
import java.util.UUID

data class BrowserTabState(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String = "New Tab",
    val url: String = "https://duckduckgo.com",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

sealed interface BrowserWebCommand {
    data class LoadUrl(val tabId: String, val url: String) : BrowserWebCommand
    data class GoBack(val tabId: String) : BrowserWebCommand
    data class GoForward(val tabId: String) : BrowserWebCommand
    data class Reload(val tabId: String) : BrowserWebCommand
    data class StopLoading(val tabId: String) : BrowserWebCommand
    data class ScrollBy(val tabId: String, val deltaY: Int) : BrowserWebCommand
}

object BrowserUrlHelper {
    private val DOMAIN_PATTERN = Regex("^[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+(/.*)?$")

    fun normalizeInputToUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isBlank()) return "https://duckduckgo.com"
        if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            return trimmed
        }
        if (' ' !in trimmed && (DOMAIN_PATTERN.matches(trimmed) || trimmed.startsWith("localhost"))) {
            return "https://$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, "UTF-8")
        return "https://duckduckgo.com/?q=$encoded"
    }
}
