package app.pocket

/**
 * Your music categories: type the name in search to play it ("lofi" = in order, "lofi -s" = shuffled).
 *
 * Each category is a name + one or more YouTube playlist ids. The id is the part after "list="
 * in a playlist URL:  https://www.youtube.com/playlist?list=PLxxxxxxxxxxxxxxxx  ->  "PLxxxxxxxxxxxxxxxx"
 *
 *  - one playlist  -> played in order, and it resumes where you stopped last time
 *  - several playlists (or "name -s") -> all songs mixed together, duplicates once, shuffled
 *
 * The two entries below are PLACEHOLDERS: categories whose ids still start with "YOUR_" are ignored,
 * so nothing shows up in search until you paste real ids and rebuild. Add as many as you like.
 */
object MusicCategories {
    private val defined = listOf(
        Category("lofi", listOf("YOUR_PLAYLIST_ID")),
        Category("rap", listOf("YOUR_PLAYLIST_ID")),
        Category("party", listOf("YOUR_FIRST_PLAYLIST_ID", "YOUR_SECOND_PLAYLIST_ID")),
    )

    val all: List<Category> = defined.filter { c -> c.playlists.isNotEmpty() && c.playlists.none { it.startsWith("YOUR_") } }
    fun byName(n: String) = all.firstOrNull { it.name == n }
}

class Category(val name: String, val playlists: List<String>)
