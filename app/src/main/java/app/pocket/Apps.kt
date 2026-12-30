package app.pocket

import android.content.Context
import android.content.Intent

fun style(n: String) = n.trim().lowercase().replace(Regex("\\s+"), "-")

/** [label] = the app's real name; [name] = what we show (your alias, else the real name). */
data class App(val label: String, val pkg: String, val cls: String, val alias: String? = null) {
    val key = "$pkg/$cls"
    /** Shown as lower case with dashes: "Google Maps" -> "google-maps". */
    val name = style(alias ?: label)
    val lower = name
    val realLower = style(label)
    /** First letters of each word: "Google Maps" -> "gm". */
    val initials = realLower.split(' ', '-', '.', '_').filter { it.isNotEmpty() }.joinToString("") { it.take(1) }
}

/** Installed apps kept in memory, plus favorites / hidden / launch counts in SharedPreferences. */
class AppStore(private val ctx: Context) {
    @Volatile var apps: List<App> = emptyList()
        private set
    private val prefs = ctx.getSharedPreferences("pocket", Context.MODE_PRIVATE)

    fun load() {
        importDefaults()
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { val pkg = it.activityInfo.packageName; val cls = it.activityInfo.name
                App(it.loadLabel(pm).toString().trim(), pkg, cls, aliasFor("$pkg/$cls", pkg)) }
            .sortedBy { it.lower }
        // apps.tsv (label, package, activity) in Android/data/app.pocket/files: handy for writing defaults.tsv (adb pull).
        try { java.io.File(ctx.getExternalFilesDir(null), "apps.tsv").writeText(apps.joinToString("\n") { "${it.label}\t${it.pkg}\t${it.cls}" }) } catch (_: Exception) {}
    }

    // ---- aliases (your own app names), keyed by package/activity; falls back to package only ----
    private fun aliasFor(key: String, pkg: String): String? =
        prefs.getString("alias:$key", null) ?: prefs.all.entries.firstOrNull { it.key.startsWith("alias:$pkg/") }?.value as String?

    fun setAlias(a: App, name: String) {
        val e = prefs.edit()
        prefs.all.keys.filter { it.startsWith("alias:${a.pkg}/") }.forEach { e.remove(it) }
        if (name.isNotBlank() && name.trim() != a.label) e.putString("alias:${a.key}", name.trim())
        e.apply()
        load()
    }

    /** App bound to a gesture ("left", "right", "clock"), matched by activity or package. */
    fun gestureApp(g: String): App? {
        val key = prefs.getString("g:$g", null) ?: return null
        return apps.firstOrNull { it.key == key } ?: apps.firstOrNull { it.pkg == key.substringBefore('/') }
    }

    /** First run: aliases, favorites and gestures from assets/defaults.tsv (see the comments in that file). */
    private fun importDefaults() {
        if (prefs.getBoolean("imported", false)) return
        val e = prefs.edit(); val favs = mutableListOf<String>()
        ctx.assets.open("defaults.tsv").bufferedReader().readLines().filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
            val (type, key, value) = (line.split('\t') + listOf("", "")).take(3)
            when (type) { "alias" -> e.putString("alias:$key", value); "fav" -> favs += key; "gesture" -> e.putString("g:$key", value) }
        }
        if (favoriteKeys.isEmpty()) e.putString("fav", favs.joinToString("\n"))
        e.putBoolean("imported", true).apply()
    }

    fun count(a: App) = prefs.getInt("c:" + a.key, 0)
    fun launched(a: App) = prefs.edit().putInt("c:" + a.key, count(a) + 1).apply()

    var favoriteKeys: List<String>
        get() = prefs.getString("fav", "")!!.split('\n').filter { it.isNotEmpty() }
        set(v) = prefs.edit().putString("fav", v.joinToString("\n")).apply()
    var hiddenKeys: Set<String>
        get() = prefs.getStringSet("hidden", emptySet())!!
        set(v) = prefs.edit().putStringSet("hidden", v).apply()

    fun isFavorite(a: App) = a.key in favoriteKeys
    fun toggleFavorite(a: App) {
        favoriteKeys = if (isFavorite(a)) favoriteKeys - a.key else (favoriteKeys + a.key).take(MAX_FAV)
    }
    fun hide(a: App) { hiddenKeys = hiddenKeys + a.key; favoriteKeys = favoriteKeys - a.key }
    fun unhide(a: App) { hiddenKeys = hiddenKeys - a.key }
    fun visible() = hiddenKeys.let { h -> apps.filter { it.key !in h } }
    fun hidden() = hiddenKeys.let { h -> apps.filter { it.key in h } }

    /** Only the apps you pinned (long-press → Add to favorites), in pin order. */
    fun favorites(): List<App> {
        val vis = visible(); val byKey = vis.associateBy { it.key }
        return favoriteKeys.mapNotNull { k -> byKey[k] ?: vis.firstOrNull { it.pkg == k.substringBefore('/') } }.take(MAX_FAV)
    }

    companion object { const val MAX_FAV = 10 }
}
