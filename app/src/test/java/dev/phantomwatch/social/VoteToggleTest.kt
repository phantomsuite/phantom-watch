package dev.phantomwatch.social

import org.junit.Assert.assertEquals
import org.junit.Test

class VoteToggleTest {
    private val none = Social.Stats(likes = 4, dislikes = 2)

    @Test
    fun pickingAReactionCountsAsALike() {
        assertEquals(Social.Stats(5, 2, 5), none.toggled(Social.reactionValue(3)))
    }

    @Test
    fun tappingTheSameReactionClearsIt() {
        val picked = none.toggled(Social.reactionValue(0))
        assertEquals(none, picked.toggled(Social.reactionValue(0)))
    }

    @Test
    fun anotherReactionReplacesWithoutDoubleCounting() {
        val first = none.toggled(Social.reactionValue(0))
        assertEquals(Social.Stats(5, 2, 4), first.toggled(Social.reactionValue(2)))
    }

    @Test
    fun dislikeAndReactionSwapBuckets() {
        val disliked = none.toggled(Social.DISLIKE)
        assertEquals(Social.Stats(5, 2, 3), disliked.toggled(Social.reactionValue(1)))
        assertEquals(Social.Stats(4, 3, -1), none.toggled(Social.reactionValue(1)).toggled(Social.DISLIKE))
    }

    @Test
    fun plainLikeIsItsOwnSelection() {
        assertEquals(Social.Stats(5, 2, Social.LIKE), none.toggled(Social.LIKE))
        assertEquals(none, none.toggled(Social.LIKE).toggled(Social.LIKE))
    }

    @Test
    fun reactionValuesStayInsideTheDatabaseRange() {
        assertEquals(2, Social.REACTION)
        assertEquals(8, Social.reactionValue(6))
    }
}
