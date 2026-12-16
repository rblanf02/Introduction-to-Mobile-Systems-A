package com.steppy.app.data.transfer

/**
 * Moves the user's data to a new phone through a link in a QR code (agreed with the lecturer:
 * a QR code holds too little data, so it carries a link and the new phone downloads the data).
 * This is the only part of Steppy that uses the network.
 */
interface TransferService {

    /** Uploads the backup text and returns the link to show in the QR code. */
    suspend fun upload(backupJson: String): TransferResult<String>

    /** Downloads the backup text behind a scanned link. */
    suspend fun download(link: String): TransferResult<String>

    /** Removes the copy from the server after a successful restore. Errors are ignored. */
    suspend fun delete(link: String)
}

sealed interface TransferResult<out T> {
    data class Success<T>(val value: T) : TransferResult<T>

    /** [message] is shown to the user as it is. */
    data class Failure(val message: String) : TransferResult<Nothing>
}

object TransferConfig {
    /**
     * The Firebase project's ID (Firebase console → Project settings → Project ID).
     * While it is empty, the transfer buttons only show "not set up yet".
     */
    const val FIREBASE_PROJECT_ID: String = "steppy-tranfer"

    /** How long a transfer code works. The Firestore rules refuse anything longer than 25 hours. */
    const val VALID_HOURS: Long = 24
}
