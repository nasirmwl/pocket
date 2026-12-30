package app.pocket

import java.util.Calendar

/**
 * Alarms, timers, reminders and tasks typed in the search box:
 *   alarm 7:30 [message]      also 7, 7pm, 7.30, 18:45, "tomorrow 9:00", "fri 8:00" (tomorrow if already passed)
 *   timer 10m [message]       10m, 90s, 1h30m; a plain number means minutes
 *   notf 10m drink water      a reminder: one chime; a time works too: notf 14:00 standup
 *   task call bank project:life due:tomorrow +phone pri:H
 * They are handed to the optional companion tasks app (package app.taskpocket), which rings them and
 * syncs them. Without it installed, the commands just say so.
 */
object Quick {
    private val KINDS = mapOf("alarm" to "⏰", "timer" to "⏱", "notf" to "🔔", "remind" to "🔔")
    private val HINTS = linkedMapOf(
        "task" to "✓ task <what> due:tomorrow project:x", "todo" to "✓ todo <what> due:tomorrow project:x",
        "alarm" to "⏰ alarm 7:30 [message]", "timer" to "⏱ timer 10m [message]",
        "notf" to "🔔 notf 10m|14:00 <message>", "remind" to "🔔 remind 10m|14:00 <message>")
    private val DAYS = listOf("sun", "mon", "tue", "wed", "thu", "fri", "sat")

    fun commands(q: String): List<Item> {
        val words = q.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val cmd = words[0].lowercase(); val args = words.drop(1)
        // Half-typed command ("tas", "ala"): show its hint, which also stops the launcher from
        // auto-opening the only matching app (e.g. a Tasks app) before the word is finished.
        if (args.isEmpty() && cmd.length >= 3 && q.trimEnd() == q.trim() && !q.endsWith(" ")) {
            HINTS.entries.firstOrNull { it.key != cmd && it.key.startsWith(cmd) }?.let { return listOf(help(it.value)) }
        }
        if (cmd == "task" || cmd == "todo") {
            if (args.isEmpty()) return listOf(help(HINTS.getValue(cmd)))
            val text = args.joinToString(" ")
            return listOf(Item.Action("✓ ${taskLabel(args)}", "") { it.addToPocket("task", text = text, done = "Task added") })
        }
        val icon = KINDS[cmd] ?: return emptyList()
        val kind = if (cmd == "remind") "notf" else cmd
        if (args.isEmpty()) return listOf(help(HINTS.getValue(cmd)))
        val (at, used) = when (kind) {
            "timer" -> duration(args[0])?.let { now() + it to 1 } ?: (null to 0)
            "alarm" -> time(args) ?: (null to 0)
            else -> duration(args[0])?.let { now() + it to 1 } ?: time(args) ?: (null to 0)
        }
        if (at == null) return listOf(help("$icon can't read \"${args.take(2).joinToString(" ")}\""))
        val msg = args.drop(used).joinToString(" ").trim('"', '\'', ' ')
        val label = "$icon ${clock(at)}${if (msg.isNotEmpty()) " · $msg" else ""}"
        val name = mapOf("alarm" to "Alarm", "timer" to "Timer", "notf" to "Reminder")[kind]
        return listOf(Item.Action(label, "") { it.addToPocket(kind, at = at, msg = msg, done = "$name set · ${clock(at)} (in ${span(at - now())})") })
    }

    private fun help(s: String) = Item.Action(s, "") { it.toast(s.drop(2)) }

    private fun now() = System.currentTimeMillis() / 1000

    /** "10m", "90s", "1h30m", "2h"; a plain number is minutes. Seconds, or null. */
    fun duration(w: String): Long? {
        val s = w.lowercase()
        s.toLongOrNull()?.let { return if (it in 1..10_000) it * 60 else null }
        val m = Regex("^(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s)?$").matchEntire(s) ?: return null
        if (m.value.isEmpty()) return null
        val (h, mi, se) = m.destructured
        val total = (h.toLongOrNull() ?: 0) * 3600 + (mi.toLongOrNull() ?: 0) * 60 + (se.toLongOrNull() ?: 0)
        return total.takeIf { it > 0 }
    }

    /** ["tomorrow"|"fri"]? + "7" / "7:30" / "7.30" / "7pm" / "7:30am" / "18:45". (epoch seconds, words used), or null. */
    fun time(args: List<String>): Pair<Long, Int>? {
        var i = 0; var dayShift: Int? = null; var weekday: Int? = null
        val first = args[0].lowercase()
        if (first == "tomorrow" || first == "tom") { dayShift = 1; i = 1 }
        else if (first == "today") { dayShift = 0; i = 1 }
        else DAYS.indexOf(first.take(3)).takeIf { it >= 0 && first.length >= 3 && first.all(Char::isLetter) }?.let { weekday = it; i = 1 }
        val w = args.getOrNull(i)?.lowercase() ?: return null
        val m = Regex("^(\\d{1,2})(?:[:.](\\d{2}))?(am|pm)?$").matchEntire(w) ?: return null
        var h = m.groupValues[1].toInt(); val min = m.groupValues[2].toIntOrNull() ?: 0
        when (m.groupValues[3]) { "pm" -> if (h < 12) h += 12; "am" -> if (h == 12) h = 0 }
        if (h > 23 || min > 59) return null
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, min); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        when {
            dayShift != null -> c.add(Calendar.DAY_OF_YEAR, dayShift)
            weekday != null -> {
                val today = c.get(Calendar.DAY_OF_WEEK) - 1
                var d = (weekday!! - today + 7) % 7
                if (d == 0 && c.timeInMillis <= System.currentTimeMillis()) d = 7
                c.add(Calendar.DAY_OF_YEAR, d)
            }
            c.timeInMillis <= System.currentTimeMillis() -> c.add(Calendar.DAY_OF_YEAR, 1)
        }
        val at = c.timeInMillis / 1000
        return if (at > now()) at to i + 1 else null
    }

    /** "07:30", "07:30 tomorrow", "07:30 fri". */
    fun clock(at: Long): String {
        val c = Calendar.getInstance().apply { timeInMillis = at * 1000 }
        val hm = String.format("%02d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
        val days = ((startOfDay(c) - startOfDay(Calendar.getInstance())) / 86_400_000L).toInt()
        return when (days) { 0 -> hm; 1 -> "$hm tomorrow"; in 2..6 -> "$hm ${DAYS[c.get(Calendar.DAY_OF_WEEK) - 1]}"
            else -> "$hm ${c.get(Calendar.DAY_OF_MONTH)}/${c.get(Calendar.MONTH) + 1}" }
    }

    private fun startOfDay(c: Calendar) = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun span(s: Long): String { val h = s / 3600; val m = (s % 3600 + 59) / 60
        return if (h > 0) "${h}h ${String.format("%02d", m)}m" else "${maxOf(m, 1)}m" }

    /** "call bank · life · due tomorrow" for the preview row. */
    private fun taskLabel(args: List<String>): String {
        val desc = mutableListOf<String>(); val extra = mutableListOf<String>()
        for (w in args) {
            val low = w.lowercase()
            when {
                Regex("^(pro|proj|project):.+").matches(low) -> extra += w.substringAfter(':')
                low.startsWith("due:") && low.length > 4 -> extra += "due ${w.substringAfter(':')}"
                Regex("^(pri|priority):[hml]$").matches(low) -> extra += "!${w.substringAfter(':').uppercase()}"
                w.startsWith("+") && w.length > 1 -> extra += w
                else -> desc += w
            }
        }
        return (listOf(desc.joinToString(" ").ifEmpty { "…" }) + extra).joinToString(" · ")
    }
}
