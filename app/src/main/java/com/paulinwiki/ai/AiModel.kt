package com.paulinwiki.ai

import java.util.Locale

/** Modelos do assistente. O Haiku 5.5 é o padrão (escolha de Paulin: muito mais barato). */
enum class AiModel(val id: String, val label: String, val inputUsdPerMTok: Double, val outputUsdPerMTok: Double) {
    HAIKU_5_5("claude-haiku-5-5", "Claude Haiku 5.5 (mais barato)", 0.10, 0.50),
    OPUS_5_5("claude-opus-5-5", "Claude Opus 5.5 (melhor qualidade)", 4.0, 20.0);

    companion object {
        val DEFAULT = HAIKU_5_5
        fun fromName(name: String?): AiModel = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

data class AiSettings(val apiKey: String?, val model: AiModel)

const val WEB_SEARCH_USD = 0.01

fun costUsd(model: AiModel, inputTokens: Long, outputTokens: Long, webSearches: Long): Double =
    inputTokens * model.inputUsdPerMTok / 1e6 + outputTokens * model.outputUsdPerMTok / 1e6 + webSearches * WEB_SEARCH_USD

/** "US$ 0,0021" */
fun formatUsd(v: Double): String = "US$ " + String.format(Locale.US, "%.4f", v).replace('.', ',')
