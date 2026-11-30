package com.multiversevpn.app

data class ServerProfile(
    val id: String,
    val name: String,
    val tier: String,
    val flag: String,
    val defaultPingMs: Int
) {
    companion object {
        val DEFAULT_FREE = ServerProfile("sg-free", "Singapore Free", "Free", "🇸🇬", 35)

        @JvmStatic
        fun find(id: String?): ServerProfile? {
            if (id == null) return null
            return ServerCatalog.getServers().firstOrNull { it.id == id } ?: if (id == "sg-free") DEFAULT_FREE else null
        }

        val entries: List<ServerProfile>
            get() = ServerCatalog.getServers()
    }
}
