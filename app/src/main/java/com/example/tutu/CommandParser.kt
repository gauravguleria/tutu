package com.example.tutu

sealed class Command {
    data class Call(val name: String) : Command()
    data class Navigate(val destination: String) : Command()
    data class Play(val query: String) : Command()
    object OpenMaps : Command()
    object Unknown : Command()
}

/**
 * Turns the recognized sentence (the wake word is already removed) into a command:
 *   "call Dingli"                     -> Call("dingli")
 *   "open map, navigate to Dehradun"  -> Navigate("dehradun")
 *   "play music Arijit Singh"         -> Play("arijit singh")
 *   "open maps"                       -> OpenMaps
 */
object CommandParser {
    private val callRe = Regex("""^(?:please\s+)?call\s+(.+)$""")
    private val navRe = Regex(
        """^(?:(?:open\s+)?maps?,?\s*(?:and\s+)?)?(?:navigate|navigation|take me|directions?)\s+(?:to\s+)?(.+)$"""
    )
    private val playRe = Regex("""^(?:play|search(?:\s+for)?)\s+(?:some\s+|the\s+)?(?:music\s+|song\s+)?(.+)$""")
    private val openMapsRe = Regex("""^open\s+maps?$""")

    fun parse(raw: String): Command {
        val t = raw.trim().lowercase().trimEnd('.', '!', '?')
        callRe.find(t)?.let { return Command.Call(it.groupValues[1].trim()) }
        navRe.find(t)?.let { return Command.Navigate(it.groupValues[1].trim()) }
        playRe.find(t)?.let { return Command.Play(it.groupValues[1].trim()) }
        if (openMapsRe.matches(t)) return Command.OpenMaps
        return Command.Unknown
    }
}
