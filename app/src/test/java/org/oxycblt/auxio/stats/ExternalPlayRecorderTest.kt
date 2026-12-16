/*
 * Copyright (c) 2026 Auxio Project
 * ExternalPlayRecorderTest.kt is part of Auxio.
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

import java.io.OutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExternalPlayRecorderTest {
    private class FakeRepository : StatsRepository {
        val rows = mutableListOf<PlayEvent>()

        override suspend fun record(event: PlayEvent): Long {
            rows += event.copy(id = rows.size + 1L)
            return rows.last().id
        }

        override suspend fun updateExternalDuration(id: Long, durationMs: Long) {
            val index = rows.indexOfFirst { it.id == id }
            rows[index] = rows[index].copy(durationMs = durationMs)
        }

        override suspend fun updateListened(id: Long, listenedMs: Long) {
            val index = rows.indexOfFirst { it.id == id }
            rows[index] = rows[index].copy(listenedMs = listenedMs)
        }

        override suspend fun summary(range: LongRange, unknownArtist: String) = error("not used")

        override suspend fun exportCsv(out: OutputStream) = error("not used")

        override suspend fun importCsv(files: List<StatsCsvImport.Parsed>) = error("not used")
    }

    private val scope = TestScope()
    private val repository = FakeRepository()
    private val track = ExternalTrack("First", "Artist", "Album", 100_000)
    private val recorder =
        ExternalPlayRecorder(
            pkg = "app",
            repository = repository,
            eventFor = { song, start -> externalPlayEvent("app", song, start) },
            mainScope = scope,
            writeScope = scope,
            now = { scope.testScheduler.currentTime },
            wallNow = { 1000 + scope.testScheduler.currentTime },
        )

    private fun elapse(ms: Long) {
        scope.advanceTimeBy(ms)
        scope.runCurrent()
    }

    @Test
    fun checkpointsOnePlayAfterThirtySecondsAndSavesTheRemainderOnRelease() {
        recorder.onUpdate(track, true, 0)
        elapse(29_999)
        assertTrue(repository.rows.isEmpty())
        elapse(1)
        assertEquals(30_000L, repository.rows.single().listenedMs)
        elapse(17_000)
        assertEquals(45_000L, repository.rows.single().listenedMs)
        recorder.release()
        elapse(30_000)
        assertEquals(47_000L, repository.rows.single().listenedMs)
    }

    @Test
    fun earlyReleaseDoesNotCount() {
        recorder.onUpdate(track, true, 0)
        elapse(29_999)
        recorder.release()
        scope.runCurrent()
        assertTrue(repository.rows.isEmpty())
    }

    @Test
    fun pauseStopsTimeAndSavesThePlaySoFar() {
        recorder.onUpdate(track, true, 0)
        elapse(20_000)
        recorder.onUpdate(track, false, 20_000)
        elapse(60_000)
        assertTrue(repository.rows.isEmpty())
        recorder.onUpdate(track, true, 20_000)
        elapse(12_000)
        recorder.onUpdate(track, false, 32_000)
        elapse(60_000)
        assertEquals(32_000L, repository.rows.single().listenedMs)
        recorder.release()
        scope.runCurrent()
    }

    @Test
    fun changingTracksFinishesThePreviousPlay() {
        recorder.onUpdate(track, true, 0)
        elapse(37_000)
        recorder.onUpdate(track.copy(title = "Second"), true, 0)
        elapse(30_000)
        recorder.release()
        scope.runCurrent()
        assertEquals(listOf("First", "Second"), repository.rows.map { it.title })
        assertEquals(listOf(37_000L, 30_000L), repository.rows.map { it.listenedMs })
    }

    @Test
    fun lateDurationEnablesLoopsAndSurvivesUnknownUpdates() {
        val unknown = track.copy(durationMs = 0)
        recorder.onUpdate(unknown, true, 0)
        elapse(5_000)
        recorder.onUpdate(track.copy(durationMs = 20_000), true, -1)
        elapse(14_000)
        recorder.onUpdate(unknown, true, 0)
        elapse(10_000)
        recorder.release()
        scope.runCurrent()
        assertEquals(listOf(19_000L, 10_000L), repository.rows.map { it.listenedMs })
        assertEquals(listOf(20_000L, 20_000L), repository.rows.map { it.durationMs })
    }

    @Test
    fun durationArrivingAfterFirstCheckpointUpdatesTheSameRow() {
        recorder.onUpdate(track.copy(durationMs = 0), true, 0)
        elapse(31_000)
        assertEquals(0L, repository.rows.single().durationMs)
        recorder.onUpdate(track, true, -1)
        recorder.onUpdate(track.copy(durationMs = 0), true, -1)
        recorder.release()
        scope.runCurrent()
        assertEquals(track.durationMs, repository.rows.single().durationMs)
    }

    @Test
    fun returningToTheStartAfterMostOfTheSongCountsAgain() {
        recorder.onUpdate(track, true, 0)
        elapse(91_000)
        recorder.onUpdate(track, true, -1)
        elapse(1_000)
        recorder.onUpdate(track, true, 0)
        elapse(31_000)
        recorder.release()
        scope.runCurrent()
        assertEquals(listOf(1_000L, 93_000L), repository.rows.map { it.startedAt })
        assertEquals(listOf(92_000L, 31_000L), repository.rows.map { it.listenedMs })
    }

    @Test
    fun nullOrBlankTrackEndsAShortSongAtHalfItsDuration() {
        for (next in listOf(null, track.copy(title = "  "))) {
            recorder.onUpdate(track.copy(durationMs = 20_000), true, 0)
            elapse(10_000)
            recorder.onUpdate(next, true, 0)
            elapse(40_000)
        }
        assertEquals(listOf(10_000L, 10_000L), repository.rows.map { it.listenedMs })
    }
}
