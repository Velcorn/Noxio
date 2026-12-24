/*
 * Copyright (c) 2026 Auxio Project
 * TagEditMigrationTest.kt is part of Auxio.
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
 
package org.oxycblt.auxio.tags

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Test
import org.oxycblt.auxio.music.MusicRepository
import org.oxycblt.musikr.Library
import org.oxycblt.musikr.Music
import org.oxycblt.musikr.Song
import org.oxycblt.musikr.fs.Path
import org.oxycblt.musikr.playlist.db.StoredPlaylists

class TagEditMigrationTest {
    private val file = mockk<Path>()
    private val old = mockk<Music.UID>()
    private val newUid = mockk<Music.UID>()
    private val replacements = mapOf(old to newUid)
    private val repository = mockk<MusicRepository>(relaxed = true)
    private val playlists = mockk<StoredPlaylists>()
    private val library = mockk<Library>()
    private val migration = TagEditMigration(repository, playlists)
    private val changes = MusicRepository.Changes(true, false)

    private fun song(id: Music.UID, time: Long, location: Path = file) =
        mockk<Song> {
            every { path } returns location
            every { uid } returns id
            every { modifiedMs } returns time
        }

    @Test
    fun onlyWrittenFilesFinishAndOnlyChangedIdsAreMapped() {
        val missing = mockk<Path>()
        val pending = mockk<Path>()
        val unchanged = mockk<Path>()
        val stable = mockk<Music.UID>()
        val edited =
            mapOf(
                missing to Edited(mockk(), 1L),
                pending to Edited(mockk(), 1L),
                unchanged to Edited(stable, 1L),
                file to Edited(old, 1L),
            )
        val (done, renamed) =
            renames(edited) {
                when (it) {
                    missing -> null
                    pending -> newUid to 1L
                    unchanged -> stable to 2L
                    else -> newUid to 2L
                }
            }
        assertEquals(listOf(unchanged, file), done)
        assertEquals(replacements, renamed)
    }

    @Test
    fun listensOnceAndWaitsForDeviceLibraryAndWrite() {
        migration.expect(song(old, 1L))
        migration.expect(song(old, 1L, mockk()))
        verify(exactly = 1) { repository.addUpdateListener(migration) }
        every { repository.library } returns library
        every { library.findSongByPath(any()) } returns song(newUid, 2L)
        migration.onMusicChanges(MusicRepository.Changes(false, true))
        verify(exactly = 0) { library.findSongByPath(any()) }
        every { repository.library } returns null
        migration.onMusicChanges(changes)
        every { repository.library } returns library
        every { library.findSongByPath(any()) } returns song(newUid, 1L)
        migration.onMusicChanges(changes)
        verify(exactly = 2) { library.findSongByPath(any()) }
        coVerify(exactly = 0) { playlists.replaceSongs(any()) }
    }

    private fun migrate(updated: Boolean) {
        migration.expect(song(old, 1L))
        every { repository.library } returns library
        every { library.findSongByPath(file) } returns song(newUid, 2L)
        coEvery { playlists.replaceSongs(replacements) } returns updated
        migration.onMusicChanges(changes)
        coVerify(timeout = 3000) { playlists.replaceSongs(replacements) }
    }

    @Test
    fun reindexesAfterReplacingSongs() {
        migrate(true)
        coVerify(timeout = 3000) { repository.requestIndex(true) }
        coVerifyOrder {
            playlists.replaceSongs(replacements)
            repository.requestIndex(true)
        }
    }

    @Test
    fun unchangedPlaylistsNeedNeitherReindexNorRetry() {
        migrate(false)
        migration.onMusicChanges(changes)
        verify(exactly = 1) { library.findSongByPath(file) }
        coVerify(exactly = 1) { playlists.replaceSongs(any()) }
        verify(exactly = 0) { repository.requestIndex(any()) }
    }
}
