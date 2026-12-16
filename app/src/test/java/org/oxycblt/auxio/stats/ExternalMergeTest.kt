/*
 * Copyright (c) 2026 Auxio Project
 * ExternalMergeTest.kt is part of Auxio.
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
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExternalMergeTest {
    private val database =
        Room.inMemoryDatabaseBuilder(
                ApplicationProvider.getApplicationContext<Context>(),
                StatsDatabase::class.java,
            )
            .allowMainThreadQueries()
            .build()
    private val dao = database.playEventDao()

    @After fun close() = database.close()

    private val repository = StatsRepositoryImpl(dao)

    @Test
    fun mergeOnlyReplacesSongFieldsAndCachesHitsAndMisses() = runBlocking {
        val track = ExternalTrack("Title", "Artist", "Album", 0)
        val first = externalPlayEvent("app", track, 100).copy(id = 1, listenedMs = 31_000)
        val second =
            externalPlayEvent("other", track.copy(durationMs = 90_000), 200)
                .copy(id = 2, listenedMs = 42_000, estimated = true)
        val missing = externalPlayEvent("app", track.copy(album = "Other"), 300).copy(id = 3)
        val repeat = missing.copy(id = 4, startedAt = 400)
        val local = first.copy(id = 5, songUid = "local", startedAt = 500)
        dao.insertAll(listOf(first, second, missing, repeat, local))
        val library =
            PlayEvent(
                songUid = "library",
                title = "Library title",
                artists = "Library artists",
                album = "Library album",
                startedAt = 0,
                listenedMs = 0,
                durationMs = 95_000,
                filePath = "Music/song.flac",
                albumArtist = "Band",
                genre = "Rock",
                year = 2020,
            )
        val calls = mutableListOf<String>()
        val match: (ExternalTrack, Long) -> PlayEvent? = { candidate, start ->
            calls += candidate.album
            if (candidate.album == track.album) library.copy(startedAt = start) else null
        }
        assertEquals(2, repository.mergeExternal(match))
        assertEquals(listOf("Album", "Other"), calls.sorted())
        val merged = library.copy(id = 1, startedAt = 100, listenedMs = 31_000)
        val mergedAgain =
            library.copy(id = 2, startedAt = 200, listenedMs = 42_000, estimated = true)
        val expected = listOf(merged, mergedAgain, missing, repeat, local)
        assertEquals(expected, dao.all())

        calls.clear()
        assertEquals(0, repository.mergeExternal(match))
        assertEquals(listOf("Other"), calls)
        assertEquals(expected, dao.all())
        repository.updateListened(first.id, 60_000)
        repository.updateExternalDuration(first.id, 80_000)
        repository.updateExternalDuration(missing.id, 80_000)
        assertEquals(merged.copy(listenedMs = 60_000), dao.all().first())
        assertEquals(missing.copy(durationMs = 80_000), dao.all()[2])
    }
}
