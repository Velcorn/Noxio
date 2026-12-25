/*
 * Copyright (c) 2026 Auxio Project
 * AppBackupTest.kt is part of Auxio.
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
 
package org.oxycblt.auxio.backup

import android.content.Context
import android.net.Uri
import androidx.core.content.edit
import androidx.documentfile.provider.DocumentFile
import androidx.preference.PreferenceManager
import androidx.test.core.app.ApplicationProvider
import io.mockk.mockk
import java.io.File
import java.io.OutputStream
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.oxycblt.auxio.R
import org.oxycblt.auxio.music.MusicRepository
import org.oxycblt.auxio.stats.PlayEvent
import org.oxycblt.auxio.stats.StatsCsvImport
import org.oxycblt.auxio.stats.StatsRepository
import org.oxycblt.auxio.stats.summarize
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppBackupTest {
    private class FakeRepository : StatsRepository {
        var exports = 0
        var plays = 3
        val imported = mutableListOf<StatsCsvImport.Parsed>()

        override suspend fun record(event: PlayEvent) = 1L

        override suspend fun updateListened(id: Long, listenedMs: Long) {}

        override suspend fun summary(range: LongRange, unknownArtist: String) =
            summarize(
                List(plays) {
                    PlayEvent(
                        songUid = "u",
                        title = "t",
                        artists = "a",
                        album = "b",
                        startedAt = 1,
                        listenedMs = 1,
                        durationMs = 1,
                    )
                },
            )

        override suspend fun exportCsv(out: OutputStream) {
            exports += 1
            out.write(
                "FILE_PATH,TITLE,ARTIST,ALBUM,ALBUM_ARTIST,COMPOSER,GENRE,YEAR,DURATION_MS,PLAY_COUNT,PLAYED_AT,LISTENED_MS,ESTIMATED\n"
                    .toByteArray(),
            )
        }

        override suspend fun importCsv(files: List<StatsCsvImport.Parsed>): Int {
            imported += files
            return files.size
        }
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val repository = FakeRepository()
    private val music = mockk<MusicRepository>(relaxed = true)

    private var day = LocalDateTime.of(2026, 11, 9, 8, 30)

    @get:Rule val folder = TemporaryFolder()

    private val treeUri = Uri.parse("content://tree/backups")

    private fun backupInto(dir: File = folder.root) =
        AppBackup(
                context,
                repository,
                music,
                { _, _ -> DocumentFile.fromFile(dir) },
                { day },
            )
            .also { it.folder = treeUri }

    private fun files() = folder.root.list()!!.sorted()

    private fun clearPreferences() =
        PreferenceManager.getDefaultSharedPreferences(context).edit(commit = true) { clear() }

    @org.junit.Before fun setUp() = clearPreferences()

    @Test
    fun withoutAFolderThereIsNothingToWrite() = runBlocking {
        val backup = AppBackup(context, repository, music, { _, _ -> null }, { day })
        assertNull(backup.folder)
        assertNull(backup.folderName)
        assertEquals(AppBackup.Outcome.NoFolder, backup.run())
        assertEquals(0, repository.exports)
    }

    @Test
    fun theFolderIsRememberedAndCanBeForgotten() {
        val uri =
            Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments")
        val backup = AppBackup(context, repository, music, { _, _ -> null }, { day })
        backup.folder = uri
        assertEquals(
            uri,
            AppBackup(context, repository, music, { _, _ -> null }, { day }).folder,
        )
        backup.folder = null
        assertNull(backup.folder)
    }

    @Test
    fun aBackupIsAZipNamedAfterTheDayWithEverythingInIt() = runBlocking {
        PreferenceManager.getDefaultSharedPreferences(context).edit(commit = true) {
            putString("some_setting", "value")
            putBoolean("flag", true)
        }
        val backup = backupInto()
        assertEquals(
            AppBackup.Outcome.Written("Noxio_Backup_2026-11-09_08-30-00.zip"),
            backup.run(),
        )
        assertEquals(listOf("Noxio_Backup_2026-11-09_08-30-00.zip"), files())
        assertNotNull(backup.lastBackupMs)

        val read =
            backup.read(Uri.fromFile(File(folder.root, "Noxio_Backup_2026-11-09_08-30-00.zip")))!!
        assertEquals(3, read.info.plays)
        assertEquals("value", read.settings["some_setting"])
        assertEquals(true, read.settings["flag"])
    }

    @Test
    fun theSettingsOfThisPhoneAreNotSaved() = runBlocking {
        PreferenceManager.getDefaultSharedPreferences(context).edit(commit = true) {
            putString("noxio_stats_backup_folder_uri", "content://x")
            putLong("noxio_stats_backup_last", 5L)
            putBoolean("noxio_stats_backup", true)
            putBoolean("noxio_replay_gain_prefer_tags", false)
            putBoolean("kept", true)
        }
        val backup = backupInto()
        assertEquals(setOf("kept"), backup.settings().keys)
    }

    @Test
    fun everyBackupGetsItsOwnFileAlsoOnTheSameDay() = runBlocking {
        val backup = backupInto()
        backup.run()
        day = day.plusHours(2).plusSeconds(15)
        backup.run()
        assertEquals(
            listOf("Noxio_Backup_2026-11-09_08-30-00.zip", "Noxio_Backup_2026-11-09_10-30-15.zip"),
            files(),
        )
    }

    @Test
    fun onlyTheLastFiveBackupsAreKept() = runBlocking {
        val backup = backupInto()
        repeat(8) {
            backup.run()
            day = day.plusDays(7)
        }
        assertEquals(5, files().size)
        assertEquals("Noxio_Backup_2026-12-28_08-30-00.zip", files().last())
        assertFalse("Noxio_Backup_2026-11-09_08-30-00.zip" in files())
    }

    @Test
    fun otherFilesInTheFolderAreLeftAlone() = runBlocking {
        File(folder.root, "noxio-stats.csv").writeText("old")
        File(folder.root, "notes.txt").writeText("mine")
        val backup = backupInto()
        repeat(7) {
            backup.run()
            day = day.plusDays(1)
        }
        assertTrue("noxio-stats.csv" in files())
        assertTrue("notes.txt" in files())
    }

    @Test
    fun anEmptyAppDoesNotReplaceAGoodBackup() = runBlocking {
        val backup = backupInto()
        assertTrue(backup.run() is AppBackup.Outcome.Written)
        val before = File(folder.root, "Noxio_Backup_2026-11-09_08-30-00.zip").readBytes().size

        repository.plays = 0
        day = day.plusDays(7)
        val outcome = backup.run()
        assertTrue(outcome is AppBackup.Outcome.Suspicious)
        assertEquals(BackupPolicy.Verdict.EMPTY, (outcome as AppBackup.Outcome.Suspicious).verdict)
        assertEquals(listOf("Noxio_Backup_2026-11-09_08-30-00.zip"), files())
        assertEquals(
            before,
            File(folder.root, "Noxio_Backup_2026-11-09_08-30-00.zip").readBytes().size,
        )
        assertEquals(BackupPolicy.Verdict.EMPTY, backup.skipped?.verdict)

        // A good run clears the note.
        repository.plays = 3
        backup.run()
        assertNull(backup.skipped)
    }

    @Test
    fun aSkippedBackupKeepsWhatTheUserIsAskedAbout() = runBlocking {
        val backup = backupInto()
        repository.plays = 100
        backup.run()
        repository.plays = 10
        day = day.plusDays(7)
        backup.run()
        val skipped = backup.skipped!!
        assertEquals(BackupPolicy.Verdict.SHRUNK, skipped.verdict)
        assertEquals(10, skipped.now.plays)
        assertEquals(100, skipped.biggest.plays)
        // It is the same one the next time the screen is made.
        assertEquals(skipped, backupInto().skipped)
    }

    @Test
    fun aMuchSmallerBackupIsOnlyWrittenWhenConfirmedAndIsThenAPlainBackup() = runBlocking {
        val backup = backupInto()
        repository.plays = 100
        backup.run()
        repository.plays = 10
        day = day.plusDays(7)
        assertTrue(backup.run() is AppBackup.Outcome.Suspicious)
        assertEquals(listOf("Noxio_Backup_2026-11-09_08-30-00.zip"), files())
        assertEquals(
            AppBackup.Outcome.Written("Noxio_Backup_2026-11-16_08-30-00.zip"),
            backup.run(confirmed = true),
        )
        assertEquals(
            listOf("Noxio_Backup_2026-11-09_08-30-00.zip", "Noxio_Backup_2026-11-16_08-30-00.zip"),
            files(),
        )
        assertNull(backup.skipped)
    }

    @Test
    fun afterConfirmingASmallerLevelTheNextBackupsAreNotAskedAgain() = runBlocking {
        val backup = backupInto()
        repository.plays = 100
        backup.run()
        repository.plays = 10
        day = day.plusDays(7)
        backup.run(confirmed = true)
        // The next one at the same level is fine, the big one from before is no longer the level.
        day = day.plusDays(7)
        assertTrue(backup.run() is AppBackup.Outcome.Written)
        // Losing a lot of that level is asked about again.
        repository.plays = 0
        day = day.plusDays(7)
        assertTrue(backup.run() is AppBackup.Outcome.Suspicious)
    }

    @Test
    fun aSlowDeclineCannotPushOutTheGoodBackups() = runBlocking {
        val backup = backupInto()
        repository.plays = 1000
        backup.run()
        var written = 0
        // Every step loses a bit, but never a quarter of the last one.
        for (plays in listOf(900, 810, 729, 656, 590, 531)) {
            repository.plays = plays
            day = day.plusDays(7)
            if (backup.run() is AppBackup.Outcome.Written) written++
        }
        // 900 and 810 are fine (the biggest is 1000), 729 is under three quarters of it.
        assertEquals(2, written)
        assertTrue(
            "the first backup is still there: ${files()}",
            "Noxio_Backup_2026-11-09_08-30-00.zip" in files(),
        )
    }

    @Test
    fun aBackupOfTheSameDayByAnOlderVersionStaysNextToTheNewOne() = runBlocking {
        File(folder.root, "noxio_2026-11-09.zip").writeText("an older backup of today")
        val backup = backupInto()
        assertEquals(
            AppBackup.Outcome.Written("Noxio_Backup_2026-11-09_08-30-00.zip"),
            backup.run(),
        )
        assertEquals(
            listOf("Noxio_Backup_2026-11-09_08-30-00.zip", "noxio_2026-11-09.zip"),
            files(),
        )
    }

    @Test
    fun anAcceptedSmallerLevelHoldsForTheNextBackupOfTheSameDay() = runBlocking {
        val backup = backupInto()
        repository.plays = 100
        backup.run()
        repository.plays = 10
        day = day.plusHours(1)
        backup.run(confirmed = true)
        day = day.plusHours(1)
        assertTrue(backup.run() is AppBackup.Outcome.Written)
    }

    @Test
    fun anAcceptedDayOfAnOlderVersionStillCounts() = runBlocking {
        val backup = backupInto()
        repository.plays = 100
        backup.run()
        PreferenceManager.getDefaultSharedPreferences(context).edit {
            putLong("noxio_stats_backup_accepted_from", day.toLocalDate().plusDays(1).toEpochDay())
        }
        repository.plays = 10
        day = day.plusDays(1)
        assertTrue(backup.run() is AppBackup.Outcome.Written)
    }

    @Test
    fun olderSmallFilesOfEarlierVersionsAreBackupsLikeAnyOther() = runBlocking {
        File(folder.root, "noxio_2026-11-01_small.zip").writeText("not a real backup")
        val backup = backupInto()
        assertTrue(backup.run() is AppBackup.Outcome.Written)
        // Not readable, so it is nothing to compare with, and it stays.
        assertTrue("noxio_2026-11-01_small.zip" in files())
    }

    @Test
    fun aFolderThatCannotBeWrittenToIsAFailure() = runBlocking {
        val readOnly = folder.newFolder().apply { setWritable(false) }
        val backup = backupInto(readOnly)
        // A user that can write anything (root on a build machine) cannot make a folder read only.
        if (!readOnly.canWrite()) {
            assertEquals(AppBackup.Outcome.NoFolder, backup.run())
            assertNull(backup.lastBackupMs)
        }
    }

    @Test
    fun theScheduleIsStoredAndOffAtFirst() {
        val backup = backupInto()
        assertEquals(BackupSchedule.Frequency.OFF, backup.schedule.frequency)
        val schedule =
            BackupSchedule(BackupSchedule.Frequency.MONTHLY, java.time.DayOfWeek.FRIDAY, 12, 21)
        backup.schedule = schedule
        assertEquals(schedule, backupInto().schedule)
    }

    @Test
    fun theOlderBackupThatWasOnBecomesAWeeklyOne() {
        PreferenceManager.getDefaultSharedPreferences(context).edit(commit = true) {
            putBoolean("noxio_stats_backup", true)
        }
        val backup = backupInto()
        assertEquals(BackupSchedule.Frequency.WEEKLY, backup.schedule.frequency)
        // Storing it once makes that stick, the old switch is gone.
        backup.schedule = backup.schedule
        assertFalse(
            PreferenceManager.getDefaultSharedPreferences(context).contains("noxio_stats_backup"),
        )
        assertEquals(BackupSchedule.Frequency.WEEKLY, backupInto().schedule.frequency)
    }

    @Test
    fun theScheduleIsNotPartOfABackup() {
        val backup = backupInto()
        backup.schedule = BackupSchedule(BackupSchedule.Frequency.DAILY)
        assertTrue(backup.settings().keys.none { it.startsWith("noxio_backup_") })
    }

    @Test
    fun theNextBackupIsPlannedAndTurningItOffCancelsIt() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val work = androidx.work.WorkManager.getInstance(context)
        fun infos() = work.getWorkInfosForUniqueWork(AppBackup.WORK_NAME).get()
        val backup = backupInto()

        backup.schedule = BackupSchedule(BackupSchedule.Frequency.DAILY, hour = 3)
        val now = java.time.ZonedDateTime.of(2026, 11, 10, 13, 0, 0, 0, java.time.ZoneId.of("UTC"))
        backup.reschedule(now)
        val planned = infos().single()
        assertEquals(androidx.work.WorkInfo.State.ENQUEUED, planned.state)
        // Tomorrow at 3, fourteen hours from now.
        assertEquals(14 * 3600_000L, planned.initialDelayMillis)

        // Planning again replaces the plan instead of adding a second one.
        backup.reschedule(now)
        assertEquals(1, infos().count { it.state == androidx.work.WorkInfo.State.ENQUEUED })

        backup.schedule = BackupSchedule(BackupSchedule.Frequency.OFF)
        backup.reschedule(now)
        assertTrue(infos().all { it.state == androidx.work.WorkInfo.State.CANCELLED })
    }

    @Test
    fun planningCancelsTheWeeklyJobOfTheOlderBackup() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val work = androidx.work.WorkManager.getInstance(context)
        work.enqueueUniquePeriodicWork(
            AppBackup.OLD_WORK_NAME,
            androidx.work.ExistingPeriodicWorkPolicy.KEEP,
            androidx.work
                .PeriodicWorkRequestBuilder<org.oxycblt.auxio.stats.StatsBackupWorker>(
                    7,
                    java.util.concurrent.TimeUnit.DAYS,
                )
                .build(),
        )
        val backup = backupInto()
        backup.schedule = BackupSchedule(BackupSchedule.Frequency.WEEKLY)
        backup.reschedule()
        assertTrue(
            work.getWorkInfosForUniqueWork(AppBackup.OLD_WORK_NAME).get().all {
                it.state == androidx.work.WorkInfo.State.CANCELLED
            },
        )
    }

    // --- restoring ---

    private fun data(settings: Map<String, Any>, playlists: List<BackupPlaylist> = emptyList()) =
        BackupData(
            BackupInfo(BackupArchive.FORMAT, "1.0.0", 0, 1, playlists.size, settings.size),
            settings,
            ("FILE_PATH,TITLE,ARTIST,ALBUM,ALBUM_ARTIST,COMPOSER,GENRE,YEAR,DURATION_MS,PLAY_COUNT,PLAYED_AT,LISTENED_MS,ESTIMATED\n" +
                    "a.mp3,T,A,B,<unknown>,<unknown>,<unknown>,0,5,1,2026-11-09T10:00:00Z,5,0\n")
                .toByteArray(),
            playlists,
        )

    @Test
    fun restoringLegacyCoverEnablesCoverColorsOverDracula() = runBlocking {
        val accent = context.getString(R.string.set_key_accent)
        val colors = context.getString(R.string.set_key_cover_colors)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        prefs.edit { putInt(accent, 18) }
        val backup = backupInto()
        assertTrue(backup.restore(data(mapOf(accent to 17))).themeChanged)
        assertEquals(18, prefs.getInt(accent, -1))
        assertTrue(prefs.getBoolean(colors, false))
    }

    @Test
    fun restoringADifferentThemeSaysSoThatTheScreenCanBeMadeAgain() = runBlocking {
        clearPreferences()
        val black = context.getString(R.string.set_key_black_theme)
        val backup = backupInto()
        // After clearing the app data nothing is set, so the black theme of the backup is new.
        assertTrue(backup.restore(data(mapOf(black to true))).themeChanged)
        // The same again, and other settings, change no theme.
        assertFalse(backup.restore(data(mapOf(black to true))).themeChanged)
        assertFalse(backup.restore(data(mapOf("some_other_setting" to 3))).themeChanged)
        assertTrue(backup.restore(data(mapOf(black to false))).themeChanged)
        // The accent and the theme count as well.
        assertTrue(
            backup
                .restore(data(mapOf(context.getString(R.string.set_key_accent) to 4)))
                .themeChanged,
        )
        assertTrue(
            backup
                .restore(data(mapOf(context.getString(R.string.set_key_theme) to 2)))
                .themeChanged,
        )
    }

    @Test
    fun restoringPutsTheSettingsBackAndAddsThePlays() = runBlocking {
        val backup = backupInto()
        val restored =
            backup.restore(
                data(
                    mapOf(
                        "flag" to true,
                        "n" to 4,
                        "s" to "x",
                        "tags" to setOf("a"),
                        "noxio_stats_backup_folder_uri" to "content://other",
                    ),
                ),
            )
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        assertEquals(true, prefs.getBoolean("flag", false))
        assertEquals(4, prefs.getInt("n", 0))
        assertEquals("x", prefs.getString("s", null))
        assertEquals(setOf("a"), prefs.getStringSet("tags", null))
        // The folder of this phone is not overwritten by the one of the backup.
        assertEquals(treeUri.toString(), prefs.getString("noxio_stats_backup_folder_uri", null))
        assertEquals(4, restored.settings)
        assertEquals(1, restored.plays)
        assertEquals(1, repository.imported.size)
    }

    @Test
    fun playlistsAreNotRestoredWithoutALoadedLibrary() = runBlocking {
        val withoutLibrary = mockk<MusicRepository>(relaxed = true)
        io.mockk.every { withoutLibrary.library } returns null
        val backup =
            AppBackup(
                context,
                repository,
                withoutLibrary,
                { _, _ -> DocumentFile.fromFile(folder.root) },
                { day },
            )
        val restored =
            backup.restore(
                data(
                    emptyMap(),
                    listOf(BackupPlaylist("Gym", listOf(BackupSong("a.mp3", "T", "A", "B")))),
                ),
            )
        assertTrue(restored.libraryMissing)
        assertEquals(0, restored.playlists)
    }

    // --- playlists from and into the library ---

    private fun name(raw: String) =
        mockk<org.oxycblt.musikr.tag.Name.Known> {
            io.mockk.every { this@mockk.raw } returns raw
        }

    private fun song(path: String, title: String, artist: String, album: String) =
        mockk<org.oxycblt.musikr.Song>(relaxed = true) {
            io.mockk.every { this@mockk.path } returns
                org.oxycblt.musikr.fs.Path(
                    mockk(relaxed = true),
                    org.oxycblt.musikr.fs.Components.parseUnix(path),
                )
            io.mockk.every { this@mockk.name } returns name(title)
            val credited =
                mockk<org.oxycblt.musikr.Artist> {
                    io.mockk.every { this@mockk.name } returns name(artist)
                }
            io.mockk.every { artists } returns listOf(credited)
            val onAlbum =
                mockk<org.oxycblt.musikr.Album> {
                    io.mockk.every { this@mockk.name } returns name(album)
                }
            io.mockk.every { this@mockk.album } returns onAlbum
        }

    private fun playlist(title: String, songs: List<org.oxycblt.musikr.Song>) =
        mockk<org.oxycblt.musikr.Playlist> {
            io.mockk.every { name } returns name(title)
            io.mockk.every { this@mockk.songs } returns songs
        }

    private fun libraryWith(
        songs: List<org.oxycblt.musikr.Song>,
        playlists: List<org.oxycblt.musikr.Playlist> = emptyList(),
    ): MusicRepository {
        val library =
            mockk<org.oxycblt.musikr.Library> {
                io.mockk.every { this@mockk.songs } returns songs
                io.mockk.every { this@mockk.playlists } returns playlists
            }
        return mockk(relaxed = true) { io.mockk.every { this@mockk.library } returns library }
    }

    @Test
    fun thePlaylistsOfTheLibraryAreInTheBackup() = runBlocking {
        val a = song("Music/a.mp3", "A", "X", "Al")
        val b = song("Music/b.mp3", "B", "Y", "Bl")
        val music = libraryWith(listOf(a, b), listOf(playlist("Gym", listOf(b, a))))
        val backup =
            AppBackup(
                    context,
                    repository,
                    music,
                    { _, _ -> DocumentFile.fromFile(folder.root) },
                    { day },
                )
                .also { it.folder = treeUri }
        backup.run()
        val read =
            backup.read(Uri.fromFile(File(folder.root, "Noxio_Backup_2026-11-09_08-30-00.zip")))!!
        assertEquals(1, read.info.playlists)
        assertEquals(
            listOf(
                BackupPlaylist(
                    "Gym",
                    listOf(
                        BackupSong("Music/b.mp3", "B", "Y", "Bl"),
                        BackupSong("Music/a.mp3", "A", "X", "Al"),
                    ),
                ),
            ),
            read.playlists,
        )
    }

    @Test
    fun withoutALibraryThePlaylistsOfTheLastBackupAreKept() = runBlocking {
        val a = song("Music/a.mp3", "A", "X", "Al")
        val first =
            AppBackup(
                    context,
                    repository,
                    libraryWith(listOf(a), listOf(playlist("Gym", listOf(a)))),
                    { _, _ -> DocumentFile.fromFile(folder.root) },
                    { day },
                )
                .also { it.folder = treeUri }
        first.run()
        val noLibrary = mockk<MusicRepository>(relaxed = true)
        io.mockk.every { noLibrary.library } returns null
        day = day.plusDays(7)
        val second =
            AppBackup(
                context,
                repository,
                noLibrary,
                { _, _ -> DocumentFile.fromFile(folder.root) },
                { day },
            )
        second.run()
        val read =
            second.read(Uri.fromFile(File(folder.root, "Noxio_Backup_2026-11-16_08-30-00.zip")))!!
        assertEquals(listOf("Gym"), read.playlists.map { it.name })
    }

    @Test
    fun restoredPlaylistsFindTheirSongsByPathOrByName() = runBlocking {
        val moved = song("Other/a.mp3", "A", "X", "Al")
        val same = song("Music/b.mp3", "B", "Y", "Bl")
        val music = libraryWith(listOf(moved, same), listOf(playlist("Existing", emptyList())))
        val backup =
            AppBackup(
                context,
                repository,
                music,
                { _, _ -> DocumentFile.fromFile(folder.root) },
                { day },
            )
        val restored =
            backup.restore(
                data(
                    emptyMap(),
                    listOf(
                        BackupPlaylist(
                            "Night",
                            listOf(
                                // Found by its path.
                                BackupSong("Music/b.mp3", "B", "Y", "Bl"),
                                // Moved, so found by its title, artist and album.
                                BackupSong("Music/a.mp3", "A", "X", "Al"),
                                // Not in the library.
                                BackupSong("Music/c.mp3", "C", "Z", "Cl"),
                            ),
                        ),
                        // Already there, so it is not made a second time.
                        BackupPlaylist(
                            "Existing",
                            listOf(BackupSong("Music/b.mp3", "B", "Y", "Bl")),
                        ),
                        // None of its songs is there, so there is nothing to make.
                        BackupPlaylist("Gone", listOf(BackupSong("x.mp3", "X", "X", "X"))),
                    ),
                ),
            )
        io.mockk.coVerify(exactly = 1) { music.createPlaylist("Night", listOf(same, moved)) }
        io.mockk.coVerify(exactly = 0) { music.createPlaylist("Existing", any()) }
        io.mockk.coVerify(exactly = 0) { music.createPlaylist("Gone", any()) }
        assertEquals(1, restored.playlists)
        assertEquals(2, restored.missingSongs)
        assertFalse(restored.libraryMissing)
    }

    @Test
    fun aFileThatIsNoBackupReadsAsNothing() {
        val file = File(folder.root, "photo.zip").apply { writeText("no zip") }
        assertNull(backupInto().read(Uri.fromFile(file)))
        assertNull(backupInto().read(Uri.fromFile(File(folder.root, "missing.zip"))))
    }

    @Test
    fun theNextRunFollowsTheSchedule() {
        val backup = backupInto()
        val now = java.time.ZonedDateTime.of(2026, 11, 10, 13, 0, 0, 0, java.time.ZoneId.of("UTC"))
        assertNull(backup.nextRun(now))
        backup.schedule = BackupSchedule(BackupSchedule.Frequency.DAILY, hour = 3)
        assertEquals(now.plusHours(14), backup.nextRun(now))
    }

    @Test
    fun aBackupRightAwayIsQueuedOnceWithoutPlanningTheNext() {
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val work = androidx.work.WorkManager.getInstance(context)
        backupInto().backUpSoon()
        val queued =
            work.getWorkInfosByTag(org.oxycblt.auxio.stats.StatsBackupWorker::class.java.name).get()
        assertEquals(1, queued.size)
        assertTrue(work.getWorkInfosForUniqueWork(AppBackup.WORK_NAME).get().isEmpty())
    }
}
