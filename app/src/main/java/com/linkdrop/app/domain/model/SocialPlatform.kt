package com.linkdrop.app.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class SocialPlatform(val displayName: String) {
    X("X"),
    INSTAGRAM("Instagram"),
    OTHER("Web")
}

@Serializable
enum class MediaType(val displayName: String) {
    IMAGE("Imagem"),
    VIDEO("Vídeo"),
    GIF("GIF")
}

enum class GifExportMode(val displayName: String, val description: String) {
    ASK("Escolher no preview", "Mostra o seletor MP4 vs .GIF antes de baixar"),
    MP4("Sempre MP4", "Instantâneo e leve, como o X armazena nativamente"),
    REAL_GIF("Sempre .GIF real", "Converte localmente via FFmpeg com paleta otimizada")
}

enum class PreferredVideoQuality(val displayName: String, val maxHeight: Int) {
    BEST("Máxima disponível", Int.MAX_VALUE),
    P1080("Full HD (1080p)", 1080),
    P720("HD (720p)", 720)
}

enum class AppThemeMode(val displayName: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro")
}
