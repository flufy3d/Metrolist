/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.metrolist.music.db.entities.AlbumEntity
import com.metrolist.music.db.entities.ArtistEntity
import com.metrolist.music.db.entities.PlaylistEntity
import com.metrolist.music.db.entities.PlaylistSongMap
import com.metrolist.music.db.entities.SongArtistMap
import com.metrolist.music.db.entities.SongEntity
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ChineseVariantSearchTest {
    private lateinit var database: InternalDatabase
    private val date = LocalDateTime.of(2026, 1, 1, 0, 0)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, InternalDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        database.runInTransaction {
            insert(song("turtle", "E隻烏龜【RIVALS外掛滿天飛】音樂", liked = true), artist = "E隻烏龜")
            insert(song("sunny", "晴天", inLibrary = date), artist = "周杰倫")
            insert(song("simplified", "后来", liked = true), artist = "刘若英")
            insert(song("english", "Bohemian Rhapsody", inLibrary = date), artist = "Queen", album = "A Night at the Opera")
            insert(song("glob", "What? [Live] *50% off*", inLibrary = date), artist = "Symbols")
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun song(
        id: String,
        title: String,
        inLibrary: LocalDateTime? = null,
        liked: Boolean = false,
        totalPlayTime: Long = 0,
        isDownloaded: Boolean = false,
    ) = SongEntity(
        id = id,
        title = title,
        inLibrary = inLibrary,
        liked = liked,
        totalPlayTime = totalPlayTime,
        isDownloaded = isDownloaded,
    )

    private fun insert(song: SongEntity, artist: String, album: String? = null) {
        val entity = album?.let {
            database.dao.insert(AlbumEntity(id = "${song.id}-album", title = it, songCount = 1, duration = 0))
            song.copy(albumId = "${song.id}-album")
        } ?: song
        database.dao.insert(entity)
        database.dao.insert(ArtistEntity(id = "${song.id}-artist", name = artist))
        database.dao.insert(SongArtistMap(songId = song.id, artistId = "${song.id}-artist", position = 0))
    }

    private fun extended(query: String) = runBlocking {
        database.dao.searchSongsExtended(query).first().map { it.id }.toSet()
    }

    private fun library(query: String) = runBlocking {
        database.dao.searchSongs(query).first().map { it.id }.toSet()
    }

    @Test
    fun `simplified query finds traditional title and artist`() {
        assertEquals(setOf("turtle"), extended("外挂满天飞"))
        assertEquals(setOf("turtle"), extended("E只乌龟"))
        assertEquals(setOf("sunny"), extended("周杰伦"))
        assertEquals(setOf("sunny"), library("晴天"))
    }

    @Test
    fun `traditional query finds simplified title`() {
        assertEquals(setOf("simplified"), extended("後來"))
        assertEquals("searchSongs keeps its library-only filter", emptySet<String>(), library("後來"))
    }

    @Test
    fun `mixed script query still matches`() {
        assertEquals(setOf("turtle"), extended("外掛满天飛"))
    }

    @Test
    fun `latin matching stays case-insensitive and covers albums`() {
        assertEquals(setOf("english"), extended("bohemian RHAPSODY"))
        assertEquals(setOf("english"), extended("night at the opera"))
        assertEquals(setOf("english"), library("BOHEMIAN"))
    }

    @Test
    fun `glob and like metacharacters match literally`() {
        assertEquals(setOf("glob"), extended("What?"))
        assertEquals(setOf("glob"), extended("[live]"))
        assertEquals(setOf("glob"), extended("*50%"))
        assertEquals(emptySet<String>(), extended("Wh_t"))
        assertEquals(emptySet<String>(), extended("50%%"))
    }

    @Test
    fun `extended search skips cached search results the user never kept`() {
        database.runInTransaction {
            insert(song("seen", "外掛滿天飛"), artist = "Someone")
            insert(song("played", "外掛滿天飛 played", totalPlayTime = 1_000), artist = "Someone")
            insert(song("downloaded", "外掛滿天飛 downloaded", isDownloaded = true), artist = "Someone")
            insert(song("listed", "外掛滿天飛 listed"), artist = "Someone")
            database.dao.insert(PlaylistEntity(id = "mine", name = "Mine", bookmarkedAt = date))
            database.dao.insert(PlaylistSongMap(playlistId = "mine", songId = "listed", position = 0))
        }
        assertEquals(setOf("turtle", "played", "downloaded", "listed"), extended("外挂满天飞"))
    }
}
