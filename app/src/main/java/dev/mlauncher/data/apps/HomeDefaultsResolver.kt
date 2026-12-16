package dev.mlauncher.data.apps

/**
 * Resolves sensible first-launch home layout defaults from the user's installed apps
 * and derives compact 2-character monograms for petal quick-launch tiles.
 */
object HomeDefaultsResolver {

    data class SeededHomeKeys(
        val textListKeys: List<String>,
        val petalKeys: List<String>,
    )

    private val textListHints = listOf(
        listOf("spotify", "music", "ytmusic", "soundcloud"),
        listOf("files", "documentsui", "filemanager"),
        listOf("photos", "gallery"),
        listOf("pinterest", "reddit", "notes", "keep"),
        listOf("gmail", "mail", "outlook", "calendar"),
    )

    private val petalHints = listOf(
        listOf("discord", "telegram", "slack"),
        listOf("youtube", "newpipe", "vlc"),
        listOf("googlequicksearchbox", "google", "search", "chatgpt"),
        listOf("maps", "gmap", "osm"),
    )

    fun seedFromInstalled(apps: List<LaunchableApp>): SeededHomeKeys {
        if (apps.isEmpty()) return SeededHomeKeys(emptyList(), emptyList())

        val usedGlobally = mutableSetOf<String>()
        val textList = pickByHints(apps, textListHints, usedGlobally, targetCount = 5)
        val petals = pickByHints(apps, petalHints, usedGlobally, targetCount = 4)

        return SeededHomeKeys(
            textListKeys = textList,
            petalKeys = petals,
        )
    }

    private val knownMonograms = mapOf(
        "discord" to "DC",
        "youtube" to "YT",
        "google" to "GG",
        "maps" to "GM",
        "telegram" to "TG",
        "whatsapp" to "WA",
        "instagram" to "IG",
    )

    /**
     * Generates a clean 2-character monogram from an app label (e.g., "YouTube" -> "YT",
     * "Google Maps" -> "GM", "Discord" -> "DC", "Files" -> "FI").
     */
    fun toMonogram(label: String): String {
        val cleaned = label.trim()
        if (cleaned.isEmpty()) return "AP"

        knownMonograms[cleaned.lowercase()]?.let { return it }

        val words = cleaned.split(Regex("[\\s._-]+")).filter { it.isNotEmpty() }
        if (words.size >= 2) {
            return "${words[0].first()}${words[1].first()}".uppercase()
        }

        val single = words.firstOrNull().orEmpty()
        val capitals = single.filter { it.isUpperCase() }
        if (capitals.length >= 2) {
            return capitals.take(2)
        }
        return single.take(2).uppercase().padEnd(2, single.first().uppercaseChar())
    }

    private fun pickByHints(
        apps: List<LaunchableApp>,
        hintGroups: List<List<String>>,
        usedGlobally: MutableSet<String>,
        targetCount: Int,
    ): List<String> {
        val chosen = mutableListOf<String>()

        for (hints in hintGroups) {
            val match = apps.firstOrNull { app ->
                app.stableKey !in usedGlobally && hints.any { hint ->
                    app.packageName.contains(hint, ignoreCase = true) ||
                        app.label.contains(hint, ignoreCase = true)
                }
            }
            if (match != null) {
                chosen.add(match.stableKey)
                usedGlobally.add(match.stableKey)
            }
        }

        if (chosen.size < targetCount) {
            val remaining = apps.filter { it.stableKey !in usedGlobally }
            for (app in remaining) {
                if (chosen.size >= targetCount) break
                chosen.add(app.stableKey)
                usedGlobally.add(app.stableKey)
            }
        }

        // If device has fewer total apps than slots, allow reusing from all apps without crashing.
        if (chosen.size < targetCount) {
            for (app in apps) {
                if (chosen.size >= targetCount) break
                if (app.stableKey !in chosen) {
                    chosen.add(app.stableKey)
                }
            }
        }

        return chosen.take(targetCount)
    }
}
