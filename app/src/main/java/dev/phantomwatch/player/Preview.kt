package dev.phantomwatch.player

sealed interface Preview {
    val key: String

    data class YouTube(val videoId: String) : Preview {
        override val key get() = "yt:$videoId"
    }

    data class Reel(val dramaId: Int, val episode: Int) : Preview {
        override val key get() = "reel:$dramaId:$episode"
    }
}
