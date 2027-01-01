package com.pes.app.navigation

object PESRoutes {
    const val HOME = "home"
    const val CHAT = "chat"
    const val LIFE = "life"
    const val PROGRESS = "progress"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val MEMORY = "memory"
    val topLevel: Set<String> = setOf(HOME, CHAT, LIFE, PROGRESS)
    val all: Set<String> = topLevel + setOf(PROFILE, SETTINGS, MEMORY)
}
