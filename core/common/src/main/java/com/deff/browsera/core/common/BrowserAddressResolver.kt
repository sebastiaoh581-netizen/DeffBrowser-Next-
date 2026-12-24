package com.deff.browsera.core.common

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object BrowserAddressResolver {
    fun resolve(rawInput: String): String {
        val input = rawInput.trim()
        require(input.isNotEmpty()) { "O endereço está vazio." }
        return when {
            input.startsWith("https://", true) || input.startsWith("http://", true) -> input
            input.any(Char::isWhitespace) || !input.contains('.') -> {
                val query = URLEncoder.encode(input, StandardCharsets.UTF_8.name()).replace("+", "%20")
                "https://www.google.com/search?q=$query"
            }
            else -> "https://$input"
        }
    }
}
