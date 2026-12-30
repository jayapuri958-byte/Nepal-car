package com.example

import com.example.data.GameCatalog
import com.example.data.PlayerProgressUi
import com.example.game3d.NepalTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NepalGameRulesTest {

    @Test
    fun progressionMath_matchesExactTenCoinsPerStarAndFiveStarsPerLevel() {
        val p0 = PlayerProgressUi(totalCoins = 0)
        assertEquals(0, p0.totalStars)
        assertEquals(1, p0.level)

        val p9 = PlayerProgressUi(totalCoins = 9)
        assertEquals(0, p9.totalStars)
        assertEquals(9, p9.coinsTowardNextStar)
        assertEquals(1, p9.level)

        val p10 = PlayerProgressUi(totalCoins = 10)
        assertEquals(1, p10.totalStars)
        assertEquals(0, p10.coinsTowardNextStar)
        assertEquals(1, p10.level)

        val p50 = PlayerProgressUi(totalCoins = 50)
        assertEquals(5, p50.totalStars)
        assertEquals(2, p50.level)

        val p250 = PlayerProgressUi(totalCoins = 250)
        assertEquals(25, p250.totalStars)
        assertEquals(6, p250.level)
    }

    @Test
    fun catalog_hasSixDistinctNepalLocationsWithProgressiveUnlocks() {
        assertEquals(6, GameCatalog.locations.size)
        val levels = GameCatalog.locations.map { it.requiredLevel }
        assertEquals(listOf(1, 2, 3, 4, 5, 6), levels)
        val uniqueIds = GameCatalog.locations.map { it.id }.toSet()
        assertEquals(6, uniqueIds.size)
    }

    @Test
    fun track_spacesCoinsFarApartOnEveryLocation() {
        for (loc in GameCatalog.locations) {
            val track = NepalTrack(loc)
            assertTrue("Expected at least 20 coins on ${loc.name}", track.coins.size >= 20)
            for (i in 1 until track.coins.size) {
                val spacing = track.coins[i].z - track.coins[i - 1].z
                assertTrue(
                    "Coins too close on ${loc.name}: ${spacing}m",
                    spacing >= 60f,
                )
            }
        }
    }

    @Test
    fun track_dayAndNightZonesSpanFullThreeKilometers() {
        val track = NepalTrack(GameCatalog.locations.first())
        assertEquals(3000f, track.totalLength, 0.01f)
        assertEquals(1500f, GameCatalog.DAY_DISTANCE_METERS, 0.01f)
        assertTrue("Expected river bridges in both day and night halves", track.bridges.any { it.startZ < 1500f } && track.bridges.any { it.startZ > 1500f })
    }

    @Test
    fun track_offlineMapDataMatchesEnvironmentAndIsDeterministic() {
        for (loc in GameCatalog.locations) {
            val a = NepalTrack(loc)
            val b = NepalTrack(loc)
            assertEquals(57, a.mountains.size) // 54 flanking peaks + 3 horizon massif peaks
            assertEquals(a.mountains.first(), b.mountains.first())
            assertTrue("Expected dirt side roads on ${loc.name}", a.sideRoads.isNotEmpty())
            assertEquals(a.sideRoads.size, b.sideRoads.size)
            assertTrue("Expected village props on ${loc.name}", a.villageProps.isNotEmpty())
            assertEquals(a.villageProps.size, b.villageProps.size)
            assertEquals(a.bridges.size, b.bridges.size)
        }
    }

    @Test
    fun settings_cameraModeDefaultsAndSupportsAllThreeViews() {
        val defaults = com.example.data.GameSettings()
        assertEquals(com.example.data.CameraViewMode.CHASE, defaults.defaultCameraMode)
        assertEquals(3, com.example.data.CameraViewMode.entries.size)
        assertTrue(defaults.engineSoundEnabled && defaults.musicEnabled && defaults.sfxEnabled)
    }
}
