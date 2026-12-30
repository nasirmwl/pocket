package app.pocket

import android.app.SearchManager
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** One row in the result list. Apps launch; actions run a lambda. */
sealed class Item(val text: String) {
    class AppItem(val app: App) : Item(app.name)
    class Action(text: String, val hint: String = "", val run: (MainActivity) -> Unit) : Item(text)
}

object Search {
    /** Higher = better; -1 = no match. */
    /** Exact search (no fuzzy) on the name you see only: your own name for renamed apps, else the real name. */
    fun score(query: String, a: App): Int = score(style(query), a.lower)   // typing a space matches the dash

    private fun score(q: String, s: String): Int {
        val i = s.indexOf(q)
        return when {
            i < 0 -> -1
            s == q -> 1000
            i == 0 -> 900 - s.length
            s[i - 1] in " -._" -> 700 - s.length
            else -> 500 - i
        }
    }

    fun apps(q: String, store: AppStore): List<Item> = store.visible()
        .map { it to score(q, it) }
        .filter { it.second >= 0 }
        .sortedWith(compareByDescending<Pair<App, Int>> { it.second + minOf(store.count(it.first), 50) * 4 }.thenBy { it.first.lower })
        .take(30)
        .map { Item.AppItem(it.first) }

    /** Typed commands. Returned first (shown closest to the keyboard). */
    fun commands(raw: String, store: AppStore): List<Item> {
        val q = raw.trim()
        val out = mutableListOf<Item>()
        // alarm 7:30 / timer 10m / notf 14:00 standup / task call bank due:tomorrow -> the companion tasks app
        out += Quick.commands(q)
        // = calculator (also plain math like "12*3")
        val expr = q.removePrefix("=").trim()
        if (expr.isNotEmpty() && (q.startsWith("=") || (expr.any { it in "+-*/^%" } && expr.all { it.isDigit() || it in "+-*/^%(). ," }))) {
            Calc.eval(expr)?.let { v ->
                val s = Calc.format(v)
                out += Item.Action("= $s", "copy") { it.copy(s) }
            }
        }
        // > settings
        if (q.startsWith(">")) {
            val f = q.drop(1).trim().lowercase()
            out += SETTINGS.filter { f.isEmpty() || it.first.contains(f) }.map { (name, action) -> Item.Action("› $name", "", action) }
            if ("hidden".startsWith(f) || f.isEmpty()) out += store.hidden().map { a -> Item.Action("unhide ${a.label}", "") { it.unhide(a) } }
        }
        // music categories (MusicCategories.kt): "lofi" in order (resumes), "lofi -s" shuffled; "music" lists all; "stop"
        val low = q.lowercase()
        val shuffle = low.endsWith(" -s")
        val name = low.removeSuffix(" -s").trim()
        if (name.length >= 2 && !q.startsWith(">") && !q.startsWith("=")) {
            val cats = if (name == "music") MusicCategories.all
                       else MusicCategories.all.filter { it.name.startsWith(name) }.sortedBy { it.name != name }
            out += cats.map { c ->
                val mixed = shuffle || c.playlists.size > 1
                Item.Action("♪ ${c.name}${if (mixed) " · shuffle" else ""}", "") { Music.play(it, c, shuffle) }
            }
            if ("stop".startsWith(name) && Music.nowPlaying != null) out += Item.Action("■ stop music", "") { Music.stop(it) }
        }
        // web prefixes: g / yt / w / maps / play
        WEB.forEach { (prefix, url) ->
            if (q.startsWith("$prefix ") && q.length > prefix.length + 1) {
                val term = q.drop(prefix.length + 1)
                out += Item.Action("$prefix › $term", "") { it.open(url + Uri.encode(term)) }
            }
        }
        return out
    }

    fun webFallback(q: String) = Item.Action("search › $q", "") { act ->
        act.safeStart(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, q)) { act.open("https://www.google.com/search?q=" + Uri.encode(q)) }
    }

    private val WEB = listOf(
        "g" to "https://www.google.com/search?q=",
        "yt" to "https://www.youtube.com/results?search_query=",
        "w" to "https://en.wikipedia.org/w/index.php?search=",
        "maps" to "geo:0,0?q=",
        "play" to "market://search?q=",
    )

    private fun panel(a: String): (MainActivity) -> Unit = { it.safeStart(Intent(a)) {} }
    private val SETTINGS: List<Pair<String, (MainActivity) -> Unit>> = listOf(
        "wifi" to panel(Settings.Panel.ACTION_WIFI),
        "internet" to panel(Settings.Panel.ACTION_INTERNET_CONNECTIVITY),
        "bluetooth" to panel(Settings.ACTION_BLUETOOTH_SETTINGS),
        "volume" to panel(Settings.Panel.ACTION_VOLUME),
        "flashlight" to { it.toggleTorch() },
        "dnd" to panel("android.settings.ZEN_MODE_SETTINGS"),
        "display" to panel(Settings.ACTION_DISPLAY_SETTINGS),
        "battery" to panel(Intent.ACTION_POWER_USAGE_SUMMARY),
        "location" to panel(Settings.ACTION_LOCATION_SOURCE_SETTINGS),
        "apps" to panel(Settings.ACTION_APPLICATION_SETTINGS),
        "developer" to panel(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
        "home app" to panel(Settings.ACTION_HOME_SETTINGS),
        "settings" to panel(Settings.ACTION_SETTINGS),
    )
}

/** Tiny calculator: + - * / % ^ and parentheses. */
object Calc {
    fun format(v: Double): String =
        if (v == Math.floor(v) && Math.abs(v) < 1e15) v.toLong().toString() else "%.6f".format(v).trimEnd('0').trimEnd('.')

    fun eval(s: String): Double? = try {
        val p = P(s.replace(" ", "").replace(",", "."))
        val v = p.expr(); if (p.i != p.s.length || v.isNaN() || v.isInfinite()) null else v
    } catch (_: Exception) { null }

    private class P(val s: String) {
        var i = 0
        fun peek() = if (i < s.length) s[i] else '\u0000'
        fun expr(): Double { var v = term(); while (peek() == '+' || peek() == '-') { if (s[i++] == '+') v += term() else v -= term() }; return v }
        fun term(): Double { var v = pow(); while (peek() in "*/%") { when (s[i++]) { '*' -> v *= pow(); '/' -> v /= pow(); else -> v %= pow() } }; return v }
        fun pow(): Double { val b = unary(); return if (peek() == '^') { i++; Math.pow(b, pow()) } else b }
        fun unary(): Double = if (peek() == '-') { i++; -unary() } else if (peek() == '+') { i++; unary() } else atom()
        fun atom(): Double {
            if (peek() == '(') { i++; val v = expr(); if (peek() != ')') throw IllegalStateException(); i++; return v }
            val st = i; while (peek().isDigit() || peek() == '.') i++
            return s.substring(st, i).toDouble()
        }
    }
}
