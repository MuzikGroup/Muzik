package com.muzikgroup.music.utils

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdaterTest {
    @Test
    fun parseReleaseAcceptsReleaseWithoutOptionalFields() {
        val release = Updater.parseRelease(
            JSONObject(
                """
                {
                  "tag_name": "v8.2.6",
                  "name": "8.2.6",
                  "assets": []
                }
                """.trimIndent(),
            ),
        )

        assertEquals("v8.2.6", release.tagName)
        assertEquals("8.2.6", release.versionName)
        assertEquals("", release.releaseDate)
        assertTrue(release.assets.isEmpty())
    }

    @Test
    fun parseReleaseExplainsGitHubApiErrorsInsteadOfMissingTagName() {
        val error = runCatching {
            Updater.parseRelease(
                JSONObject(
                    """
                    {
                      "message": "API rate limit exceeded",
                      "documentation_url": "https://docs.github.com/rest",
                      "status": "403"
                    }
                    """.trimIndent(),
                ),
            )
        }.exceptionOrNull()

        assertEquals(
            "GitHub could not provide the latest Muzik release: API rate limit exceeded (HTTP 403)",
            error?.message,
        )
    }
}
