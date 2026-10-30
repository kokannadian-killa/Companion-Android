package com.kokannadian.companion.actions.apps

/**
 * A small curated name -> Play Store package map for common apps, so get_app can open the app's own store page
 * (market://details?id=...). Anything not listed falls back to a Play Store search for the name. Aliases are matched
 * case-insensitively after [AppMatcher.normalize] ("the Spotify app" -> "spotify"). Pure, unit-tested on the JVM.
 */
object KnownApps {
    data class KnownApp(
        /** How Maya names it on the card ("I need Spotify for that."). */
        val label: String,
        val packageName: String,
        val aliases: List<String> = emptyList(),
    )

    val ALL: List<KnownApp> =
        listOf(
            KnownApp("Spotify", "com.spotify.music"),
            KnownApp("WhatsApp", "com.whatsapp", listOf("whats app", "whatsapp messenger")),
            KnownApp("Google Maps", "com.google.android.apps.maps", listOf("maps", "google map")),
            KnownApp("Gmail", "com.google.android.gm", listOf("google mail", "g mail")),
            KnownApp("YouTube", "com.google.android.youtube", listOf("you tube", "yt")),
            KnownApp("Clock", "com.google.android.deskclock", listOf("google clock", "alarm clock", "alarm", "timer")),
            KnownApp("Google Calendar", "com.google.android.calendar", listOf("calendar")),
            KnownApp("Google Keep", "com.google.android.keep", listOf("keep", "keep notes")),
            KnownApp("Chrome", "com.android.chrome", listOf("google chrome", "chrome browser")),
            KnownApp("Discord", "com.discord"),
            KnownApp("Telegram", "org.telegram.messenger"),
            KnownApp("Instagram", "com.instagram.android", listOf("insta", "ig")),
            KnownApp("Netflix", "com.netflix.mediaclient"),
        )

    private val byKey: Map<String, KnownApp> =
        buildMap {
            for (app in ALL) {
                (listOf(app.label) + app.aliases).forEach { put(key(it), app) }
            }
        }

    private fun key(name: String) = AppMatcher.normalize(name).replace(" ", "")

    /** The curated entry for a spoken / typed app name, or null (then get_app searches the Play Store instead). */
    fun lookup(name: String): KnownApp? = key(name).takeIf { it.isNotEmpty() }?.let { byKey[it] }

    /** The curated entry for a package name, or null. */
    fun forPackage(packageName: String): KnownApp? = ALL.firstOrNull { it.packageName == packageName }

    /** Default handler apps for requests whose intent found no handler on the phone. */
    val CLOCK: KnownApp get() = forPackage("com.google.android.deskclock")!!
    val CALENDAR: KnownApp get() = forPackage("com.google.android.calendar")!!

    /** A syntactically valid Android package name (two or more dot-separated Java identifiers). */
    fun isValidPackage(pkg: String): Boolean = pkg.length <= 150 && PACKAGE.matches(pkg)

    private val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
}
