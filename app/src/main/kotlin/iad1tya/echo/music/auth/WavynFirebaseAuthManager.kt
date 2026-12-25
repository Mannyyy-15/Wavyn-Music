package iad1tya.echo.music.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Handles Wavyn Music Firebase Authentication:
 * - Native Google Sign-In via Android Credential Manager (shows device accounts)
 * - Email / Password sign-in & sign-up
 * - Phone number OTP verification
 * - Firestore user profile sync under `users/{uid}`
 */
object WavynFirebaseAuthManager {
    private const val TAG = "WavynFirebaseAuth"
    const val WEB_CLIENT_ID =
        "582928772771-ujv70dsm07q6aknjpp661mumetb7be3c.apps.googleusercontent.com"

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }

    private val _currentUser = MutableStateFlow<FirebaseUser?>(null)
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    init {
        runCatching {
            _currentUser.value = auth.currentUser
            auth.addAuthStateListener { firebaseAuth ->
                _currentUser.value = firebaseAuth.currentUser
            }
        }
    }

    /**
     * Launches the native Android Credential Manager bottom sheet showing the
     * Google accounts signed into this device, then signs into Firebase Auth.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setServerClientId(WEB_CLIENT_ID)
                .setFilterByAuthorizedAccounts(false)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Google sign-in returned null user"))
                syncUserProfile(user)
                Result.success(user)
            } else {
                Result.failure(IllegalStateException("Unsupported credential type returned"))
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Google Credential Manager sign-in failed: ${t.message}", t)
            Result.failure(if (t is Exception) t else RuntimeException(t.message ?: "Sign-in error", t))
        }
    }

    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            val authResult = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign-in returned null user"))
            syncUserProfile(user)
            Result.success(user)
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-in failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun signUpWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            val authResult = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Sign-up returned null user"))
            syncUserProfile(user)
            Result.success(user)
        } catch (e: Exception) {
            Log.e(TAG, "Email sign-up failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    fun sendPhoneOtp(
        activity: Activity,
        phoneNumber: String,
        onCodeSent: (verificationId: String) -> Unit,
        onVerified: (FirebaseUser) -> Unit,
        onError: (String) -> Unit,
    ) {
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phoneNumber.trim())
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    auth.signInWithCredential(credential)
                        .addOnSuccessListener { result ->
                            result.user?.let { user ->
                                syncUserProfileAsync(user)
                                onVerified(user)
                            }
                        }
                        .addOnFailureListener { err ->
                            onError(err.message ?: "Phone verification failed")
                        }
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    onError(e.message ?: "Phone verification failed")
                }

                override fun onCodeSent(
                    verificationId: String,
                    token: PhoneAuthProvider.ForceResendingToken,
                ) {
                    onCodeSent(verificationId)
                }
            })
            .build()

        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    suspend fun verifyPhoneOtp(verificationId: String, code: String): Result<FirebaseUser> {
        return try {
            val credential = PhoneAuthProvider.getCredential(verificationId, code.trim())
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Phone sign-in returned null user"))
            syncUserProfile(user)
            Result.success(user)
        } catch (e: Exception) {
            Log.e(TAG, "Phone OTP verification failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    private suspend fun syncUserProfile(user: FirebaseUser) {
        try {
            val data = mutableMapOf<String, Any>(
                "uid" to user.uid,
                "displayName" to (user.displayName ?: user.email?.substringBefore("@") ?: "Wavyn Listener").take(100),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            user.email?.takeIf { it.isNotBlank() }?.let { data["email"] = it.take(254) }
            user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let { data["photoUrl"] = it.take(2048) }
            user.phoneNumber?.takeIf { it.isNotBlank() }?.let { data["phoneNumber"] = it.take(32) }

            firestore.collection("users")
                .document(user.uid)
                .set(data, SetOptions.merge())
                .await()
        } catch (t: Throwable) {
            Log.w(TAG, "Firestore user profile sync failed: ${t.message}")
        }
    }

    private fun syncUserProfileAsync(user: FirebaseUser) {
        val data = mutableMapOf<String, Any>(
            "uid" to user.uid,
            "displayName" to (user.displayName ?: user.email?.substringBefore("@") ?: "Wavyn Listener").take(100),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        user.email?.takeIf { it.isNotBlank() }?.let { data["email"] = it.take(254) }
        user.photoUrl?.toString()?.takeIf { it.isNotBlank() }?.let { data["photoUrl"] = it.take(2048) }
        user.phoneNumber?.takeIf { it.isNotBlank() }?.let { data["phoneNumber"] = it.take(32) }

        firestore.collection("users")
            .document(user.uid)
            .set(data, SetOptions.merge())
    }

    suspend fun signOut(context: Context) {
        runCatching { auth.signOut() }
        runCatching {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
