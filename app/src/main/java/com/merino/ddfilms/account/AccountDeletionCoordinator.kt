package com.merino.ddfilms.account

enum class DeletionStep {
    REAUTHENTICATE,
    CLEAN_SHARED_LISTS,
    DELETE_REVIEWS,
    DELETE_DIARY,
    DELETE_WATCHLIST,
    DELETE_USER_DOC,
    DELETE_AUTH_USER
}

sealed class AccountDeletionResult {
    object Success : AccountDeletionResult()
    data class Error(
        val step: DeletionStep,
        val isInvalidCredentials: Boolean = false
    ) : AccountDeletionResult()
}

data class SharedListSnapshot(
    val listId: String,
    val userIds: List<String>,
    val memberAvatars: List<String>? = null
)

sealed class SharedListAction {
    data class DeleteList(val listId: String) : SharedListAction()
    data class RemoveMember(
        val listId: String,
        val updatedUserIds: List<String>,
        val updatedAvatars: List<String>?
    ) : SharedListAction()
}

interface AccountDeletionGateway {
    fun reauthenticate(password: String, callback: (error: Throwable?, invalidCredentials: Boolean) -> Unit)
    fun cleanUserMovieLists(uid: String, callback: (error: Throwable?) -> Unit)
    fun deleteUserReviews(uid: String, callback: (error: Throwable?) -> Unit)
    fun deleteDiary(uid: String, callback: (error: Throwable?) -> Unit)
    fun deleteWatchlist(uid: String, callback: (error: Throwable?) -> Unit)
    fun deleteUserDocument(uid: String, callback: (error: Throwable?) -> Unit)
    fun deleteAuthUser(callback: (error: Throwable?) -> Unit)
}

object AccountDeletionPlanner {

    fun planSharedListCleanup(uid: String, list: SharedListSnapshot): SharedListAction {
        val remainingIndices = list.userIds.indices.filter { index ->
            list.userIds[index] != uid
        }
        if (remainingIndices.isEmpty()) {
            return SharedListAction.DeleteList(list.listId)
        }

        val updatedUserIds = remainingIndices.map { list.userIds[it] }
        val updatedAvatars = list.memberAvatars?.let { avatars ->
            remainingIndices.mapNotNull { index ->
                avatars.getOrNull(index)
            }
        }

        return SharedListAction.RemoveMember(
            listId = list.listId,
            updatedUserIds = updatedUserIds,
            updatedAvatars = updatedAvatars
        )
    }
}

class AccountDeletionCoordinator(
    private val gateway: AccountDeletionGateway,
    private val errorLogger: (DeletionStep, Throwable) -> Unit = { _, _ -> }
) {

    fun deleteAccount(
        uid: String,
        password: String,
        onResult: (AccountDeletionResult) -> Unit
    ) {
        if (uid.isBlank()) {
            onResult(AccountDeletionResult.Error(DeletionStep.REAUTHENTICATE))
            return
        }
        if (password.isBlank()) {
            onResult(AccountDeletionResult.Error(DeletionStep.REAUTHENTICATE, isInvalidCredentials = true))
            return
        }

        gateway.reauthenticate(password) { authError, invalidCredentials ->
            if (authError != null) {
                errorLogger(DeletionStep.REAUTHENTICATE, authError)
                onResult(
                    AccountDeletionResult.Error(
                        step = DeletionStep.REAUTHENTICATE,
                        isInvalidCredentials = invalidCredentials
                    )
                )
                return@reauthenticate
            }

            gateway.cleanUserMovieLists(uid) { listsError ->
                if (listsError != null) {
                    errorLogger(DeletionStep.CLEAN_SHARED_LISTS, listsError)
                    onResult(AccountDeletionResult.Error(DeletionStep.CLEAN_SHARED_LISTS))
                    return@cleanUserMovieLists
                }

                gateway.deleteUserReviews(uid) { reviewsError ->
                    if (reviewsError != null) {
                        errorLogger(DeletionStep.DELETE_REVIEWS, reviewsError)
                        onResult(AccountDeletionResult.Error(DeletionStep.DELETE_REVIEWS))
                        return@deleteUserReviews
                    }

                    gateway.deleteDiary(uid) { diaryError ->
                        if (diaryError != null) {
                            errorLogger(DeletionStep.DELETE_DIARY, diaryError)
                            onResult(AccountDeletionResult.Error(DeletionStep.DELETE_DIARY))
                            return@deleteDiary
                        }

                        gateway.deleteWatchlist(uid) { watchlistError ->
                            if (watchlistError != null) {
                                errorLogger(DeletionStep.DELETE_WATCHLIST, watchlistError)
                                onResult(AccountDeletionResult.Error(DeletionStep.DELETE_WATCHLIST))
                                return@deleteWatchlist
                            }

                            gateway.deleteUserDocument(uid) { userDocError ->
                                if (userDocError != null) {
                                    errorLogger(DeletionStep.DELETE_USER_DOC, userDocError)
                                    onResult(AccountDeletionResult.Error(DeletionStep.DELETE_USER_DOC))
                                    return@deleteUserDocument
                                }

                                gateway.deleteAuthUser { deleteAuthError ->
                                    if (deleteAuthError != null) {
                                        errorLogger(DeletionStep.DELETE_AUTH_USER, deleteAuthError)
                                        onResult(AccountDeletionResult.Error(DeletionStep.DELETE_AUTH_USER))
                                        return@deleteAuthUser
                                    }

                                    onResult(AccountDeletionResult.Success)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
