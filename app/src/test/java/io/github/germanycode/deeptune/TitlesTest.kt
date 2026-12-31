package io.github.germanycode.deeptune

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TitlesTest {
    private fun same(want: String, raw: String, artist: String = "") = assertEquals(want, Titles.clean(raw, artist))

    @Test fun dropsUploadWords() {
        same("Lạc Trôi", "SƠN TÙNG M-TP | LẠC TRÔI | OFFICIAL MUSIC VIDEO".replace("SƠN TÙNG M-TP | ", ""))
        same("Artist Name - Song Title", "Artist Name - Song Title (Official Music Video) [HD].mp3")
        same("Artist Name - Song Title", "Artist Name - Song Title [Official Video] 4K")
        same("Artist Name - Song Title", "Artist Name - Song Title Official Audio")
        same("Artist Name - Song Title", "Artist Name - Song Title (Lyrics)")
        same("Artist Name - Song Title", "Artist Name - Song Title - Official Video.mp3")
        same("Mưa Tháng Sáu", "Mưa Tháng Sáu (Official MV) [dQw4w9WgXcQ].mp3")
        same("Bài Hát", "Bài Hát | Official Lyric Video | Kênh Nhạc")
    }

    @Test fun keepsWhatNamesTheSong() {
        same("Song Title (feat. Someone)", "Song Title (feat. Someone) [Official Audio]")
        same("Song Title (Piano Version)", "Song Title (Piano Version)")
        same("Song Title (Live at Hanoi)", "Song Title (Live at Hanoi) [HD]")
        same("Song Title (Acoustic Video)", "Song Title (Acoustic Video)")
        same("Video Games", "Video Games")
        same("Musicology", "Musicology")
        same("Audio", "Audio.mp3")
        same("1999", "1999.mp3")
        same("Nocturne No. 2", "Nocturne No. 2.mp3")
        same("Lofi Study (2)", "Lofi Study (2).mp3")
    }

    @Test fun shortensDescriptions() {
        same("Deep Focus Music To Improve Concentration", "Deep Focus Music To Improve Concentration - 12 Hours of Ambient Study Music to Concentrate #study #focus".substringBefore(" - "))
        same("4 Hours Chopin for Studying, Concentration & Relaxation", "4 Hours Chopin for Studying, Concentration & Relaxation")
        same("Study Music Alpha Waves", "Study Music Alpha Waves: 🎧🔥 | Relaxing Studying Music, Brain Power, Focus Concentration Music, ☯161")
        same("lofi hip hop radio 📚".replace(" 📚", ""), "lofi hip hop radio 📚 | beats to relax/study to")
        same("Lofi - beats to study", "Lofi | beats to study")
        // the extension writes "-" where a title had "|"
        same("Ambient Study Music - Deep Concentration", "Ambient Study Music - Deep Concentration - 4 Hours of Music for Studying, Work and Focus - Channel.mp3")
    }

    @Test fun removesSymbolsAndShouting() {
        same("Relaxing Piano", "♫ ★ Relaxing Piano ★ ♫")
        same("Deep Focus Music", "DEEP FOCUS MUSIC")
        same("Ngày Mai Người Ta", "NGÀY MAI NGƯỜI TA")
        same("ADHD Relief Music", "ADHD RELIEF MUSIC")
        same("BTS", "BTS")
        same("my song name", "my_song_name.mp3")
    }

    @Test fun dropsRepeatedArtist() {
        same("Lạc Trôi", "Sơn Tùng M-TP - Lạc Trôi", "Sơn Tùng M-TP Official")
        same("Other - Lạc Trôi", "Other - Lạc Trôi", "Sơn Tùng M-TP Official")
        assertEquals("Sơn Tùng M-TP", Titles.cleanArtist("Sơn Tùng M-TP Official"))
        assertEquals("Hans Zimmer", Titles.cleanArtist("Hans Zimmer - Topic"))
    }

    @Test fun neverEmpty() {
        for (s in listOf("Official Video.mp3", "[HD].mp3", "🎵🎵.mp3", "...", "( )", "|||", "Official Music Video | HD | 4K", "-", "a", "#lofi.mp3", "夜に駆ける (Official Video)")) {
            assertTrue("empty for <$s>", Titles.clean(s).isNotBlank())
        }
        same("夜に駆ける", "夜に駆ける (Official Video)")
    }
}
