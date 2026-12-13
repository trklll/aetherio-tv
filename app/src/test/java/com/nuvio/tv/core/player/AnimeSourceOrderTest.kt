package com.nuvio.tv.core.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeSourceOrderTest {
    @Test
    fun `anime type and provider ids are recognized as anime`() {
        assertTrue(AnimeSourceOrder.isAnimeContent("anime", "tmdb:123", null, null, null))
        assertTrue(AnimeSourceOrder.isAnimeContent("series", "animeav1:sousou-no-frieren", null, null, null))
        assertTrue(AnimeSourceOrder.isAnimeContent("series", "tmdb:123", "anilist:456", null, null))
    }

    @Test
    fun `explicit anime genres are recognized regardless of language`() {
        assertTrue(AnimeSourceOrder.isAnimeContent("series", "tmdb:123", null, "Anime • Drama", "en"))
        assertTrue(AnimeSourceOrder.isAnimeContent("series", "tmdb:123", null, "Animación japonesa", "es"))
        assertTrue(AnimeSourceOrder.isAnimeContent("series", "tmdb:123", null, "Japanese Animation", "en"))
    }

    @Test
    fun `Japanese animated titles are recognized without classifying unrelated animation`() {
        assertTrue(AnimeSourceOrder.isAnimeContent("series", "tmdb:123", null, "Animación • Drama", "ja"))
        assertFalse(AnimeSourceOrder.isAnimeContent("movie", "tmdb:456", null, "Animation", "en"))
        assertFalse(AnimeSourceOrder.isAnimeContent("series", "tmdb:789", null, "Drama", "ja"))
    }
}
