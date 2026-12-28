package com.quillnotes.data.sync

/** Passphrases shorter than this are refused when a backup is first set up. */
const val MIN_PASSPHRASE_LENGTH = 8

/** Why a backup step or a sync failed. The UI turns each into translated text. */
enum class SyncError {
    NOT_CONNECTED, OFFLINE,

    /** The Drive API is not enabled in the Google Cloud project behind the app. */
    CLOUD_API_DISABLED,

    /** Google no longer accepts the saved sign-in, or Drive access was not granted: sign in again. */
    ACCESS_DENIED, PASSPHRASE_TOO_SHORT, BACKUP_EXISTS, KEY_UPLOAD_FAILED,
    NO_BACKUP_FOUND, KEY_DOWNLOAD_FAILED, KEY_UNREADABLE, WRONG_PASSPHRASE,

    /** Some files could not be transferred; they are retried on the next sync. */
    PARTIAL,

    /** Some cloud files could not be decrypted with this phone's backup key. */
    UNDECRYPTABLE
}

/** How an interactive Google sign-in ended. */
sealed interface SignInResult {
    data object Success : SignInResult

    /** Closed by the user, or by Google after it showed its own "access blocked" page. */
    data object Cancelled : SignInResult
    data object Offline : SignInResult

    /** Google does not know this package name + signing certificate (status 10). */
    data object AppNotRegistered : SignInResult

    /** Signed in, but the box allowing Drive storage was left unticked. */
    data object DriveNotAllowed : SignInResult

    data class Failed(val code: String) : SignInResult

    companion object {
        /** Maps a Google Play services status code; see CommonStatusCodes and GoogleSignInStatusCodes. */
        fun fromStatusCode(code: Int): SignInResult = when (code) {
            10 -> AppNotRegistered
            7, 15 -> Offline
            16, 12501 -> Cancelled
            else -> Failed(code.toString())
        }
    }
}

sealed class SyncResult {
    data class Success(
        val uploaded: Int,
        val downloaded: Int,
        /** Notes edited on two phones; the older edit was kept as a "conflicted copy". */
        val conflicts: Int = 0
    ) : SyncResult() {
        val count: Int get() = uploaded + downloaded
    }

    data class Failure(val error: SyncError, val count: Int = 0) : SyncResult()

    /** No backup key exists anywhere yet: the user must choose a recovery passphrase. */
    data object NeedsBackupSetup : SyncResult()

    /** A backup exists in the cloud but this phone cannot read it yet: ask for the passphrase. */
    data object NeedsPassphrase : SyncResult()
}

enum class BackupKeyState { READY, NEEDS_SETUP, NEEDS_PASSPHRASE, UNKNOWN }
