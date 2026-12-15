package com.example

object AppConfig {
    /**
     * Single constant controlling the GitHub Releases update check.
     * Change to "your-username/your-repo" to check your own repository releases.
     */
    const val GITHUB_REPO = "MEYYYNASH/-Teww-"

    const val GITHUB_RELEASES_API_URL =
        "https://api.github.com/repos/$GITHUB_REPO/releases/latest"

    const val GITHUB_RELEASES_URL =
        "https://github.com/$GITHUB_REPO/releases"

    const val AUDIO_DIR_NAME = "audio"
    const val ARTWORK_DIR_NAME = "artwork"
    const val TEMP_AUDIO_DIR_NAME = "temp_audio"
}
