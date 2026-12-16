package com.steppy.app.data.cloud

/**
 * Email and password rules for the optional account (PROJECT_PLAN §5 "Cloud backup with an
 * account"). Pure Kotlin, shared by [FirebaseAccountRepository] (checked again before every
 * sign-in or sign-up) and the sign-in dialog in Profile (enables its buttons).
 */
object CloudCredentials {

    /** Firebase Auth refuses shorter passwords. */
    const val MIN_PASSWORD_LENGTH = 6

    /** The reason [email] and [password] can't be sent, or null when they can. */
    fun validate(email: String, password: String): String? = when {
        email.isBlank() || !email.contains("@") -> "Enter a valid email address."
        password.length < MIN_PASSWORD_LENGTH ->
            "Password must be at least $MIN_PASSWORD_LENGTH characters."
        else -> null
    }

    /** True when the sign-in dialog's fields can be sent; spaces around the email are ignored. */
    fun canSubmit(email: String, password: String): Boolean = validate(email.trim(), password) == null
}
