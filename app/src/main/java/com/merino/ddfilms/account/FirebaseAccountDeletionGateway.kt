package com.merino.ddfilms.account

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.merino.ddfilms.ui.auth.LoginActivity
import com.merino.ddfilms.utils.StringUtils.DIARY_LIST
import com.merino.ddfilms.utils.StringUtils.MOVIE_LIST
import com.merino.ddfilms.utils.StringUtils.WATCH_LIST

class FirebaseAccountDeletionGateway(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) : AccountDeletionGateway {

    override fun reauthenticate(
        password: String,
        callback: (error: Throwable?, invalidCredentials: Boolean) -> Unit
    ) {
        val user = firebaseAuth.currentUser
        val email = user?.email
        if (user == null || email.isNullOrBlank()) {
            callback(IllegalStateException("No authenticated user"), false)
            return
        }
        val credential = EmailAuthProvider.getCredential(email, password)
        user.reauthenticate(credential)
            .addOnSuccessListener { callback(null, false) }
            .addOnFailureListener { error ->
                val invalidCreds = error is FirebaseAuthInvalidCredentialsException
                callback(error, invalidCreds)
            }
    }

    @Suppress("UNCHECKED_CAST")
    override fun cleanUserMovieLists(uid: String, callback: (error: Throwable?) -> Unit) {
        firestore.collection(MOVIE_LIST)
            .whereArrayContains("userID", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val tasks = mutableListOf<Task<Void>>()
                for (doc in snapshot.documents) {
                    val userIds = (doc.get("userID") as? List<String>) ?: emptyList()
                    val memberAvatars = doc.get("memberAvatarsPreview") as? List<String>
                    val action = AccountDeletionPlanner.planSharedListCleanup(
                        uid = uid,
                        list = SharedListSnapshot(
                            listId = doc.id,
                            userIds = userIds,
                            memberAvatars = memberAvatars
                        )
                    )
                    when (action) {
                        is SharedListAction.DeleteList -> {
                            tasks.add(doc.reference.delete())
                        }
                        is SharedListAction.RemoveMember -> {
                            val updates = hashMapOf<String, Any>(
                                "userID" to action.updatedUserIds
                            )
                            if (action.updatedAvatars != null) {
                                updates["memberAvatarsPreview"] = action.updatedAvatars
                            }
                            tasks.add(doc.reference.update(updates))
                        }
                    }
                }
                if (tasks.isEmpty()) {
                    callback(null)
                } else {
                    Tasks.whenAll(tasks)
                        .addOnSuccessListener { callback(null) }
                        .addOnFailureListener { error -> callback(error) }
                }
            }
            .addOnFailureListener { error -> callback(error) }
    }

    override fun deleteUserReviews(uid: String, callback: (error: Throwable?) -> Unit) {
        firestore.collection("reviews")
            .whereEqualTo("userId", uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val tasks = snapshot.documents.map { it.reference.delete() }
                if (tasks.isEmpty()) {
                    callback(null)
                } else {
                    Tasks.whenAll(tasks)
                        .addOnSuccessListener { callback(null) }
                        .addOnFailureListener { error -> callback(error) }
                }
            }
            .addOnFailureListener { error -> callback(error) }
    }

    override fun deleteDiary(uid: String, callback: (error: Throwable?) -> Unit) {
        firestore.collection(DIARY_LIST).document(uid).delete()
            .addOnSuccessListener { callback(null) }
            .addOnFailureListener { error -> callback(error) }
    }

    override fun deleteWatchlist(uid: String, callback: (error: Throwable?) -> Unit) {
        firestore.collection(WATCH_LIST).document(uid).delete()
            .addOnSuccessListener { callback(null) }
            .addOnFailureListener { error -> callback(error) }
    }

    override fun deleteUserDocument(uid: String, callback: (error: Throwable?) -> Unit) {
        firestore.collection("users").document(uid).delete()
            .addOnSuccessListener { callback(null) }
            .addOnFailureListener { error -> callback(error) }
    }

    override fun deleteAuthUser(callback: (error: Throwable?) -> Unit) {
        val user = firebaseAuth.currentUser
        if (user == null) {
            callback(IllegalStateException("No authenticated user"))
            return
        }
        user.delete()
            .addOnSuccessListener { callback(null) }
            .addOnFailureListener { error -> callback(error) }
    }

    companion object {
        private const val TAG = "AccountDeletion"

        fun createCoordinator(): AccountDeletionCoordinator {
            return AccountDeletionCoordinator(
                gateway = FirebaseAccountDeletionGateway(),
                errorLogger = { step, error ->
                    Log.e(TAG, "Failed at step ${step.name}: ${error.javaClass.simpleName}")
                }
            )
        }

        fun signOutAndNavigateToLogin(context: Context) {
            try {
                FirebaseMessaging.getInstance().deleteToken()
            } catch (_: Exception) {
                // Best-effort token cleanup.
            }
            FirebaseAuth.getInstance().signOut()
            val intent = Intent(context, LoginActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            context.startActivity(intent)
        }
    }
}
