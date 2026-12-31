package com.merino.ddfilms

import com.merino.ddfilms.account.AccountDeletionCoordinator
import com.merino.ddfilms.account.AccountDeletionGateway
import com.merino.ddfilms.account.AccountDeletionPlanner
import com.merino.ddfilms.account.AccountDeletionResult
import com.merino.ddfilms.account.DeletionStep
import com.merino.ddfilms.account.SharedListAction
import com.merino.ddfilms.account.SharedListSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountDeletionCoordinatorTest {

    private class FakeAccountDeletionGateway(
        var failStep: DeletionStep? = null,
        var invalidCredentials: Boolean = false
    ) : AccountDeletionGateway {
        val executedSteps = mutableListOf<DeletionStep>()

        override fun reauthenticate(
            password: String,
            callback: (error: Throwable?, invalidCredentials: Boolean) -> Unit
        ) {
            executedSteps.add(DeletionStep.REAUTHENTICATE)
            if (failStep == DeletionStep.REAUTHENTICATE) {
                callback(RuntimeException("auth failed"), invalidCredentials)
            } else {
                callback(null, false)
            }
        }

        override fun cleanUserMovieLists(uid: String, callback: (error: Throwable?) -> Unit) {
            executedSteps.add(DeletionStep.CLEAN_SHARED_LISTS)
            callback(if (failStep == DeletionStep.CLEAN_SHARED_LISTS) RuntimeException("lists failed") else null)
        }

        override fun deleteUserReviews(uid: String, callback: (error: Throwable?) -> Unit) {
            executedSteps.add(DeletionStep.DELETE_REVIEWS)
            callback(if (failStep == DeletionStep.DELETE_REVIEWS) RuntimeException("reviews failed") else null)
        }

        override fun deleteDiary(uid: String, callback: (error: Throwable?) -> Unit) {
            executedSteps.add(DeletionStep.DELETE_DIARY)
            callback(if (failStep == DeletionStep.DELETE_DIARY) RuntimeException("diary failed") else null)
        }

        override fun deleteWatchlist(uid: String, callback: (error: Throwable?) -> Unit) {
            executedSteps.add(DeletionStep.DELETE_WATCHLIST)
            callback(if (failStep == DeletionStep.DELETE_WATCHLIST) RuntimeException("watchlist failed") else null)
        }

        override fun deleteUserDocument(uid: String, callback: (error: Throwable?) -> Unit) {
            executedSteps.add(DeletionStep.DELETE_USER_DOC)
            callback(if (failStep == DeletionStep.DELETE_USER_DOC) RuntimeException("user doc failed") else null)
        }

        override fun deleteAuthUser(callback: (error: Throwable?) -> Unit) {
            executedSteps.add(DeletionStep.DELETE_AUTH_USER)
            callback(if (failStep == DeletionStep.DELETE_AUTH_USER) RuntimeException("auth delete failed") else null)
        }
    }

    @Test
    fun deleteAccount_executesAllStepsInOrderAndSucceeds() {
        val gateway = FakeAccountDeletionGateway()
        val loggedErrors = mutableListOf<DeletionStep>()
        val coordinator = AccountDeletionCoordinator(gateway) { step, _ -> loggedErrors.add(step) }

        var result: AccountDeletionResult? = null
        coordinator.deleteAccount("uid-123", "secret123") { result = it }

        assertEquals(AccountDeletionResult.Success, result)
        assertEquals(
            listOf(
                DeletionStep.REAUTHENTICATE,
                DeletionStep.CLEAN_SHARED_LISTS,
                DeletionStep.DELETE_REVIEWS,
                DeletionStep.DELETE_DIARY,
                DeletionStep.DELETE_WATCHLIST,
                DeletionStep.DELETE_USER_DOC,
                DeletionStep.DELETE_AUTH_USER
            ),
            gateway.executedSteps
        )
        assertTrue(loggedErrors.isEmpty())
    }

    @Test
    fun deleteAccount_wrongPasswordStopsBeforeFirestoreWrites() {
        val gateway = FakeAccountDeletionGateway(
            failStep = DeletionStep.REAUTHENTICATE,
            invalidCredentials = true
        )
        val coordinator = AccountDeletionCoordinator(gateway)

        var result: AccountDeletionResult? = null
        coordinator.deleteAccount("uid-123", "wrong") { result = it }

        assertEquals(
            AccountDeletionResult.Error(DeletionStep.REAUTHENTICATE, isInvalidCredentials = true),
            result
        )
        assertEquals(listOf(DeletionStep.REAUTHENTICATE), gateway.executedSteps)
    }

    @Test
    fun deleteAccount_failureAtReviewsStopsAndReportsExactStep() {
        val gateway = FakeAccountDeletionGateway(failStep = DeletionStep.DELETE_REVIEWS)
        val loggedSteps = mutableListOf<DeletionStep>()
        val coordinator = AccountDeletionCoordinator(gateway) { step, _ -> loggedSteps.add(step) }

        var result: AccountDeletionResult? = null
        coordinator.deleteAccount("uid-123", "secret123") { result = it }

        assertEquals(
            AccountDeletionResult.Error(DeletionStep.DELETE_REVIEWS, isInvalidCredentials = false),
            result
        )
        assertEquals(
            listOf(
                DeletionStep.REAUTHENTICATE,
                DeletionStep.CLEAN_SHARED_LISTS,
                DeletionStep.DELETE_REVIEWS
            ),
            gateway.executedSteps
        )
        assertEquals(listOf(DeletionStep.DELETE_REVIEWS), loggedSteps)
    }

    @Test
    fun deleteAccount_blankPasswordFailsImmediately() {
        val gateway = FakeAccountDeletionGateway()
        val coordinator = AccountDeletionCoordinator(gateway)

        var result: AccountDeletionResult? = null
        coordinator.deleteAccount("uid-123", "   ") { result = it }

        assertTrue(result is AccountDeletionResult.Error)
        val error = result as AccountDeletionResult.Error
        assertEquals(DeletionStep.REAUTHENTICATE, error.step)
        assertTrue(error.isInvalidCredentials)
        assertTrue(gateway.executedSteps.isEmpty())
    }

    @Test
    fun deleteAccount_failureAtAuthUserReportsAuthStep() {
        val gateway = FakeAccountDeletionGateway(failStep = DeletionStep.DELETE_AUTH_USER)
        val coordinator = AccountDeletionCoordinator(gateway)

        var result: AccountDeletionResult? = null
        coordinator.deleteAccount("uid-123", "secret123") { result = it }

        assertEquals(
            AccountDeletionResult.Error(DeletionStep.DELETE_AUTH_USER, isInvalidCredentials = false),
            result
        )
        assertFalse(result is AccountDeletionResult.Success)
    }

    @Test
    fun planSharedListCleanup_deletesListWhenUserIsSoleMember() {
        val snapshot = SharedListSnapshot(
            listId = "list-1",
            userIds = listOf("uid-123"),
            memberAvatars = listOf("avatar_1.png")
        )

        val action = AccountDeletionPlanner.planSharedListCleanup("uid-123", snapshot)
        assertEquals(SharedListAction.DeleteList("list-1"), action)
    }

    @Test
    fun planSharedListCleanup_removesUserAndKeepsAlignedAvatars() {
        val snapshot = SharedListSnapshot(
            listId = "list-2",
            userIds = listOf("uid-a", "uid-123", "uid-b"),
            memberAvatars = listOf("avatar_1.png", "avatar_2.png", "avatar_3.png")
        )

        val action = AccountDeletionPlanner.planSharedListCleanup("uid-123", snapshot)
        assertEquals(
            SharedListAction.RemoveMember(
                listId = "list-2",
                updatedUserIds = listOf("uid-a", "uid-b"),
                updatedAvatars = listOf("avatar_1.png", "avatar_3.png")
            ),
            action
        )
    }
}
