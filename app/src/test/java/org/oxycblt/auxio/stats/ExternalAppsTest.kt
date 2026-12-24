/*
 * Copyright (c) 2026 Auxio Project
 * ExternalAppsTest.kt is part of Auxio.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
 
package org.oxycblt.auxio.stats

import android.content.Context
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.oxycblt.auxio.R
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class ExternalAppsTest {
    private val track = ExternalTrack("Song", "Artist", "Album", 100_000)

    @Test
    fun normalizesCreditsAndEditionSuffixes() {
        for (title in
            listOf(
                "  ＳＯＮＧ  ",
                "Song (feat. Guest) [Deluxe Edition]",
                "Song ft. Guest",
                "Song featuring Guest",
                "Song - 2020 Remaster",
                "Song (Remastered 2020) - Stereo",
                "Song [Mono Version]",
                "Song - Single",
                "Song (Radio  Edit)",
            )) {
            assertEquals(title, "song", normalizeForMatch(title))
        }
        assertEquals("a song", normalizeForMatch("A   Song"))
    }

    @Test
    fun keepsDistinctPerformances() {
        for (title in listOf("song (live)", "song - remix", "song [acoustic version]")) {
            assertEquals(title, normalizeForMatch(title))
        }
    }

    private data class Candidate(val title: String, val artists: List<String>, val album: String)

    private val song = Candidate("Song", listOf("Artist", "Guest"), "Album")

    private fun match(input: ExternalTrack, songs: List<Candidate> = listOf(song)) =
        matchLibrarySong(input, songs, Candidate::title, Candidate::artists, Candidate::album)

    @Test
    fun matchesAnyArtistOrTheFirstArtistAmongSeveralCredits() {
        assertEquals(song, match(track))
        assertEquals(song, match(track.copy(artist = "Guest")))
        for (separator in listOf(", ", " & ", " x ", " feat. ")) {
            assertEquals(song, match(track.copy(artist = "Other" + separator + "ARTIST")))
        }
        assertNull(match(track.copy(artist = "Other & Guest")))
    }

    @Test
    fun prefersTheSameAlbumThenFallsBackToTheFirstMatch() {
        val other = song.copy(album = "Other")
        val songs = listOf(other, song)
        assertEquals(song, match(track.copy(album = "ALBUM (Deluxe)"), songs))
        assertEquals(other, match(track.copy(album = "Unknown"), songs))
    }

    @Test
    fun rejectsMissingOrDifferentMetadata() {
        assertNull(match(track.copy(title = " "), listOf(song.copy(title = " "))))
        assertNull(match(track.copy(title = "Song (Live)")))
        assertNull(match(track.copy(artist = "Another Artist")))
        assertNull(match(track.copy(artist = "")))
    }

    @Test
    fun keyIncludesSourceAndRawMetadataButNotDuration() {
        val key = "ext:app:Song\u001FArtist\u001FAlbum"
        assertEquals(key, track.key("app"))
        assertEquals(key, track.copy(durationMs = 0).key("app"))
        assertEquals("ext:other:Song\u001FArtist\u001FAlbum", track.key("other"))
    }

    @Test
    fun unmatchedPlayKeepsRawCredits() {
        val raw = track.copy(artist = "Artist feat. Guest")
        assertEquals(
            PlayEvent(
                songUid = raw.key("app"),
                title = "Song",
                artists = raw.artist,
                album = "Album",
                startedAt = 123,
                listenedMs = 0,
                durationMs = 100_000,
            ),
            externalPlayEvent("app", raw, 123),
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EnabledExternalAppsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    private val key = context.getString(R.string.set_key_external_apps)

    @Test
    fun noSavedSelectionEnablesAllKnownApps() {
        prefs.edit().remove(key).apply()
        assertEquals(KNOWN_STREAMING_APPS.toSet(), context.enabledExternalApps())
    }

    @Test
    fun ignoresRemovedAppsInASavedSelection() {
        val known = "com.spotify.music"
        prefs.edit().putStringSet(key, setOf("com.meld.app", known)).apply()
        assertEquals(setOf(known), context.enabledExternalApps())
    }

    @Test
    fun anExplicitlyEmptySelectionEnablesNothing() {
        prefs.edit().putStringSet(key, emptySet()).apply()
        assertEquals(emptySet<String>(), context.enabledExternalApps())
    }
}
