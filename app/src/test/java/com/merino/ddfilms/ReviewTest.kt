package com.merino.ddfilms

import com.merino.ddfilms.model.Review
import org.junit.Assert.*
import org.junit.Test

class ReviewTest {

    @Test
    fun testReviewLikeStateAndEquality() {
        val review1 = Review(
            id = "review_123",
            userId = "user_author",
            likeCount = listOf("user_1"),
            dislikeCount = emptyList(),
            isLikedByCurrentUser = false,
            isDislikedByCurrentUser = false
        )

        // When liking:
        val reviewLiked = review1.copy(
            likeCount = listOf("user_1", "user_current"),
            isLikedByCurrentUser = true
        )

        assertNotEquals(review1, reviewLiked)
        assertEquals(2, reviewLiked.likeCount?.size)
        assertTrue(reviewLiked.isLikedByCurrentUser)
        assertFalse(reviewLiked.isDislikedByCurrentUser)

        // When switching from like to dislike:
        val reviewDisliked = reviewLiked.copy(
            likeCount = listOf("user_1"),
            dislikeCount = listOf("user_current"),
            isLikedByCurrentUser = false,
            isDislikedByCurrentUser = true
        )

        assertNotEquals(reviewLiked, reviewDisliked)
        assertEquals(1, reviewDisliked.likeCount?.size)
        assertEquals(1, reviewDisliked.dislikeCount?.size)
        assertFalse(reviewDisliked.isLikedByCurrentUser)
        assertTrue(reviewDisliked.isDislikedByCurrentUser)

        // When removing dislike:
        val reviewNeutral = reviewDisliked.copy(
            dislikeCount = emptyList(),
            isDislikedByCurrentUser = false
        )

        assertNotEquals(reviewDisliked, reviewNeutral)
        assertEquals(0, reviewNeutral.dislikeCount?.size)
        assertFalse(reviewNeutral.isLikedByCurrentUser)
        assertFalse(reviewNeutral.isDislikedByCurrentUser)
    }

    @Test
    fun testReviewUpdateCopyTriggersStructuralInequality() {
        val originalReview = Review(
            id = "review_123",
            userId = "user_author",
            userName = "Alice",
            movieId = 42,
            rating = 3.0f,
            reviewText = "Original text",
            reviewDate = "Mon Jan 01 10:00:00 UTC 2026",
            likeCount = listOf("user_1"),
            dislikeCount = listOf("user_2"),
            isLikedByCurrentUser = true,
            isDislikedByCurrentUser = true
        )

        val updatedReview = originalReview.copy(
            rating = 4.5f,
            reviewText = "Updated text",
            reviewDate = "Tue Jan 02 12:00:00 UTC 2026",
            likeCount = emptyList(),
            dislikeCount = emptyList(),
            isLikedByCurrentUser = false,
            isDislikedByCurrentUser = false
        )

        // Original review remains unchanged
        assertEquals(3.0f, originalReview.rating)
        assertEquals("Original text", originalReview.reviewText)
        assertEquals("Mon Jan 01 10:00:00 UTC 2026", originalReview.reviewDate)
        assertEquals(listOf("user_1"), originalReview.likeCount)
        assertEquals(listOf("user_2"), originalReview.dislikeCount)
        assertTrue(originalReview.isLikedByCurrentUser)
        assertTrue(originalReview.isDislikedByCurrentUser)

        // Updated review reflects new values and reset flags
        assertEquals(4.5f, updatedReview.rating)
        assertEquals("Updated text", updatedReview.reviewText)
        assertEquals("Tue Jan 02 12:00:00 UTC 2026", updatedReview.reviewDate)
        assertTrue(updatedReview.likeCount.isNullOrEmpty())
        assertTrue(updatedReview.dislikeCount.isNullOrEmpty())
        assertFalse(updatedReview.isLikedByCurrentUser)
        assertFalse(updatedReview.isDislikedByCurrentUser)

        // Structural inequality ensures Compose mutableStateOf<List<Review>> recomposes
        assertNotEquals(originalReview, updatedReview)
        assertNotEquals(listOf(originalReview), listOf(updatedReview))
    }
}
