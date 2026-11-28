package dev.phantomwatch.ui

import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarsTest {
    private val names = listOf("bmo-blue", "green-robot", "mummy", "vampire")

    @Test
    fun picksFromListForAnyUid() {
        val uids = (0 until 200).map { "user-$it" } + listOf("", "polygenelubricants", "\u0000")
        val picks = uids.map { avatarFor(it, names) }
        assertTrue(picks.all { it != null && it in names })
    }

    @Test
    fun noAssetsPicksNothing() {
        assertNull(avatarFor("user-1", emptyList()))
    }
}
