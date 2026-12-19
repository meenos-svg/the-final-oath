package com.example

import com.example.data.Campaign
import org.junit.Assert.assertEquals
import org.junit.Test

class CampaignTest {
    @Test
    fun `stages match the server`() {
        // server: 1 -> 1500, 5 -> 4320, 10 -> 11675, 20 -> 85285, 30 -> 622974
        assertEquals(1500L, Campaign.enemyPower(1)); assertEquals(4320L, Campaign.enemyPower(5))
        assertEquals(11675L, Campaign.enemyPower(10)); assertEquals(85285L, Campaign.enemyPower(20))
        assertEquals(622974L, Campaign.enemyPower(30))
        assertEquals("The Obsidian King", Campaign.name(30))
        // part 253: server 31 -> 546300, 35 -> 1199483, 45 -> 4446748, 59 -> 21417414, 60 -> 31740608
        assertEquals(546300L, Campaign.enemyPower(31)); assertEquals(1199483L, Campaign.enemyPower(35))
        assertEquals(4446748L, Campaign.enemyPower(45)); assertEquals(21417414L, Campaign.enemyPower(59))
        assertEquals(31740608L, Campaign.enemyPower(60))
        assertEquals(60, Campaign.STAGES); assertEquals("The Lord Chancellor", Campaign.name(60))
        assertEquals("The Traitors' Road", Campaign.chapter(31)); assertEquals("The Usurper's Court", Campaign.chapter(60))
        assertEquals(300L, Campaign.reward(1).gold); assertEquals(3000L, Campaign.reward(5).gold); assertEquals(2L, Campaign.reward(5).hourglasses)
    }
}
