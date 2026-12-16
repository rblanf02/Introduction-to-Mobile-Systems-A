package com.steppy.app.data.cloud

import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Signed-in user identity exposed to the rest of the app (independent of the Firebase SDK). */
data class CloudAccount(
    val uid: String,
    val email: String?
)

sealed interface AuthResult {
    data class Success(val account: CloudAccount) : AuthResult
    data class Error(val message: String) : AuthResult
}

sealed interface AccountActionResult {
    data object Success : AccountActionResult
    data class Error(val message: String) : AccountActionResult
}

/**
 * Optional email/password account access (PROJECT_PLAN §5 "Cloud backup with an account").
 * Kept behind an interface so ViewModels and cloud backup logic can be unit-tested with fakes.
 */
interface AccountRepository {
    val currentAccount: StateFlow<CloudAccount?>

    suspend fun signUp(email: String, password: String): AuthResult

    suspend fun signIn(email: String, password: String): AuthResult

    fun signOut()

    suspend fun deleteAccount(): AccountActionResult
}

class FirebaseAccountRepository(
    private val auth: FirebaseAuth = Firebase.auth
) : AccountRepository {

    private val _currentAccount = MutableStateFlow(auth.currentUser?.toCloudAccount())
    override val currentAccount: StateFlow<CloudAccount?> = _currentAccount.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        _currentAccount.value = firebaseAuth.currentUser?.toCloudAccount()
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    override suspend fun signUp(email: String, password: String): AuthResult {
        val cleanEmail = email.trim()
        val validationError = validateCredentials(cleanEmail, password)
        if (validationError != null) return AuthResult.Error(validationError)

        return try {
            val result = auth.createUserWithEmailAndPassword(cleanEmail, password).awaitResult()
            val account = result.user?.toCloudAccount()
                ?: return AuthResult.Error("Account created, but no signed-in user was returned.")
            _currentAccount.value = account
            AuthResult.Success(account)
        } catch (e: FirebaseException) {
            AuthResult.Error(mapAuthError(e))
        }
    }

    override suspend fun signIn(email: String, password: String): AuthResult {
        val cleanEmail = email.trim()
        val validationError = validateCredentials(cleanEmail, password)
        if (validationError != null) return AuthResult.Error(validationError)

        return try {
            val result = auth.signInWithEmailAndPassword(cleanEmail, password).awaitResult()
            val account = result.user?.toCloudAccount()
                ?: return AuthResult.Error("Sign-in succeeded, but no user was returned.")
            _currentAccount.value = account
            AuthResult.Success(account)
        } catch (e: FirebaseException) {
            AuthResult.Error(mapAuthError(e))
        }
    }

    override fun signOut() {
        auth.signOut()
        _currentAccount.value = null
    }

    override suspend fun deleteAccount(): AccountActionResult {
        val user = auth.currentUser ?: return AccountActionResult.Error("You are not signed in.")
        return try {
            user.delete().awaitResult()
            _currentAccount.value = null
            AccountActionResult.Success
        } catch (e: FirebaseException) {
            AccountActionResult.Error(mapAuthError(e))
        }
    }

    companion object {
        internal fun validateCredentials(email: String, password: String): String? =
            CloudCredentials.validate(email, password)

        internal fun mapAuthError(error: FirebaseException): String = when (error) {
            is FirebaseNetworkException -> "No internet connection. Try again when you're back online."
            is FirebaseAuthWeakPasswordException -> "Choose a stronger password (at least ${CloudCredentials.MIN_PASSWORD_LENGTH} characters)."
            is FirebaseAuthUserCollisionException -> "An account with this email already exists."
            is FirebaseAuthInvalidCredentialsException -> "Incorrect email or password."
            is FirebaseAuthInvalidUserException -> "No account was found for this email."
            is FirebaseAuthRecentLoginRequiredException ->
                "For your security, please sign in again before deleting your account."
            else -> error.localizedMessage ?: "Authentication failed. Please try again."
        }
    }
}

private fun FirebaseUser.toCloudAccount() = CloudAccount(uid = uid, email = email)
