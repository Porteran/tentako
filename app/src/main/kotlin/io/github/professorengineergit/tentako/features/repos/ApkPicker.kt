package io.github.professorengineergit.tentako.features.repos

/** which APK of a release fits this phone; split APKs name their ABI in the file name, usually */
internal object ApkPicker {
    private val tokens = linkedMapOf(
        "arm64-v8a" to listOf("arm64-v8a", "arm64", "aarch64", "armv8"),
        "armeabi-v7a" to listOf("armeabi-v7a", "armeabi", "armv7", "arm32"),
        "x86_64" to listOf("x86_64", "x86-64", "amd64", "x64"),
        "x86" to listOf("x86", "i686", "i386"),
    )

    /** null when the file names no ABI, so it runs anywhere */
    fun abiOf(name: String): String? {
        val n = name.lowercase()
        // check longer names first so "x86_64" isn't read as "x86"
        for ((abi, names) in tokens.entries.sortedByDescending { e -> e.value.maxOf { it.length } }) {
            if (names.any { token -> Regex("(^|[^a-z0-9])" + Regex.escape(token) + "($|[^a-z0-9])").containsMatchIn(n) }) return abi
        }
        return null
    }

    fun isApk(name: String) = name.endsWith(".apk", ignoreCase = true)

    /** best first: built for the phone's main ABI, then a universal one, then one of its other ABIs */
    fun <T> best(assets: List<T>, name: (T) -> String, supported: List<String>): T? {
        val apks = assets.filter { isApk(name(it)) }
        if (apks.isEmpty()) return null
        fun score(a: T): Int {
            val n = name(a).lowercase()
            val abi = abiOf(n)
            val debug = if ("debug" in n) -1 else 0
            return debug + when {
                abi == null -> if ("universal" in n || "all" in n) 50 else 40
                abi == supported.firstOrNull() -> 100
                abi in supported -> 30 - supported.indexOf(abi)
                else -> -1000
            }
        }
        return apks.maxByOrNull(::score)?.takeIf { score(it) > 0 }
    }
}
