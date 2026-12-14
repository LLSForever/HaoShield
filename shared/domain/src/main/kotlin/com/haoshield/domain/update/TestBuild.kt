package com.haoshield.domain.update

/**
 * One published test build, as the small `build-info.txt` beside it describes it.
 *
 * CI writes the file next to the APK in the "Latest debug build" release, one `key=value` per
 * line. Unknown keys are ignored, so later builds can add more without older phones choking.
 */
data class TestBuild(
    /** The run number CI stamped as Android's versionCode. Higher is newer. */
    val versionCode: Long,
    val versionName: String,
    /** Short commit the build came from, for showing which build it is. */
    val commit: String,
    /** Lower-case hex SHA-256 of the APK, checked after download. */
    val sha256: String,
    /** The APK's size in bytes. */
    val sizeBytes: Long,
    /**
     * Lower-case hex SHA-256 of the signing certificate, when CI could read it. Lets the phone
     * see before downloading that a build is signed with another key and can't update over it.
     */
    val signerSha256: String? = null,
) {
    companion object {
        /** Reads `build-info.txt`; null when a required line is missing or malformed. */
        fun parse(text: String): TestBuild? {
            val fields = text.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .mapNotNull { line ->
                    val at = line.indexOf('=')
                    if (at <= 0) null else line.substring(0, at).trim() to line.substring(at + 1).trim()
                }
                .toMap()
            val versionCode = fields["versionCode"]?.toLongOrNull()?.takeIf { it > 0 } ?: return null
            val sha256 = fields["sha256"]?.lowercase()?.takeIf(::isSha256) ?: return null
            val size = fields["size"]?.toLongOrNull()?.takeIf { it > 0 } ?: return null
            return TestBuild(
                versionCode = versionCode,
                versionName = fields["versionName"].orEmpty().ifEmpty { "build $versionCode" },
                commit = fields["commit"].orEmpty(),
                sha256 = sha256,
                sizeBytes = size,
                signerSha256 = fields["signer"]?.let(::normaliseDigest)?.takeIf(::isSha256),
            )
        }

        /** Accepts `AB:CD:…` as keytool and apksigner print it, as well as plain hex. */
        fun normaliseDigest(value: String): String =
            value.trim().replace(":", "").replace(" ", "").lowercase()

        private fun isSha256(value: String): Boolean =
            value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }
    }
}
