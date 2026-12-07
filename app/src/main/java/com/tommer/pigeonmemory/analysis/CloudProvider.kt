package com.tommer.pigeonmemory.analysis

enum class CloudProvider(
    val id: String,
    val displayName: String,
    val baseUrl: String,
    val defaultModel: String
) {
    OPENCODE("opencode", "OpenCode Go", "https://opencode.ai/zen/go/v1", "kimi-k3.1-pro"),
    GEMINI("gemini", "Gemini", "https://generativelanguage.googleapis.com/v1beta/openai", "gemini-3.5-flash-lite"),
    OPENAI("openai", "OpenAI", "https://api.openai.com/v1", "gpt-5.4-mini"),
    OPENROUTER("openrouter", "OpenRouter", "https://openrouter.ai/api/v1", "nvidia/nemotron-3.5-super-vl:free");

    companion object {
        fun fromId(id: String?): CloudProvider =
            entries.firstOrNull { it.id == id } ?: OPENCODE
    }
}
