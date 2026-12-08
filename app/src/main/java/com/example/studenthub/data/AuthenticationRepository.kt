package com.example.studenthub.data

import android.util.Log
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Locale

class RoleVerificationException(cause: Throwable) : IllegalStateException(
    "Your credentials were accepted, but StudentHub could not verify your account role. Check your connection and account permissions, then try again.",
    cause
)

object AuthenticationRepository {
    private const val TAG = "StudentHub.AuthFlow"
    private const val SESSION_INITIALIZATION_TIMEOUT_MILLIS = 15_000L

    private val client get() = SupabaseClientProvider.client
    private val recoveryClient get() = SupabaseClientProvider.recoveryClient

    suspend fun registerStudent(
        fullName: String,
        email: String,
        phone: String,
        studentId: String,
        department: String,
        semester: Int,
        gender: String,
        dateOfBirth: String?,
        address: String,
        program: String,
        username: String,
        password: String
    ): Boolean {
        client.auth.signUpWith(Email, redirectUrl = null) {
            this.email = normalizeEmail(email)
            this.password = password
            data = buildJsonObject {
                put("full_name", fullName)
                put("phone", phone)
                put("student_id", studentId)
                put("department", department)
                put("semester", semester)
                put("gender", gender)
                dateOfBirth?.takeIf(String::isNotBlank)?.let { put("date_of_birth", it) }
                put("address", address)
                put("program", program)
                put("username", username)
                put("role", "student")
            }
        }
        val userId = client.auth.currentSessionOrNull()?.user?.id ?: return false
        val student = StudentRepository.getStudentForUser(userId)
            ?: error("Your account was created, but the student record was not initialized.")
        if (student.status != ApplicationStatus.PENDING) {
            error("A newly registered student must have Pending status.")
        }
        SessionManager.startStudent(userId, student.id)
        return true
    }

    suspend fun signIn(email: String, password: String): ApplicationStatus? {
        Log.i(TAG, "Authentication request started")
        try {
            client.auth.signInWith(Email) {
                this.email = normalizeEmail(email)
                this.password = password
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(TAG, "Authentication request failed (${error.javaClass.simpleName})")
            throw error
        }
        Log.i(TAG, "Authentication succeeded")
        val userId = client.auth.currentSessionOrNull()?.user?.id
            ?: run {
                Log.e(TAG, "Authenticated response had no current user session")
                error("Authentication succeeded without an active session.")
            }
        if (isAdminForSession(userId, clearOnFailure = true)) {
            SessionManager.startAdmin(userId)
            Log.i(TAG, "Admin session initialized")
            return null
        }
        val student = studentForSession(userId, clearOnFailure = true)
        if (student == null) {
            clearLocalSession()
            Log.w(TAG, "Authenticated user has no admin or student record")
            error("This account is not registered as a student or administrator.")
        }
        SessionManager.startStudent(userId, student.id)
        Log.i(TAG, "Student session initialized")
        return student.status
    }

    suspend fun restoreSession(): ApplicationStatus? {
        SessionManager.clear()

        val initialized = withTimeoutOrNull(SESSION_INITIALIZATION_TIMEOUT_MILLIS) {
            client.auth.awaitInitialization()
            true
        } ?: false
        check(initialized) {
            "Unable to restore the saved session. Please sign in again."
        }

        val userId = when (val status = client.auth.sessionStatus.value) {
            is SessionStatus.Authenticated -> status.session.user?.id
                ?: error("The saved session is missing its user information. Please sign in again.")
            is SessionStatus.NotAuthenticated -> {
                SessionManager.clear()
                return null
            }
            is SessionStatus.RefreshFailure ->
                error("Unable to restore the saved session. Check your connection and sign in again.")
            SessionStatus.Initializing ->
                error("Authentication is still initializing. Please sign in again.")
        }
        if (isAdminForSession(userId, clearOnFailure = false)) {
            SessionManager.startAdmin(userId)
            return null
        }
        val student = studentForSession(userId, clearOnFailure = false)
        if (student == null) {
            clearLocalSession()
            return null
        }
        SessionManager.startStudent(userId, student.id)
        return student.status
    }

    suspend fun requestPasswordReset(email: String) {
        SupabaseClientProvider.beginPasswordResetRequest()
        recoveryClient.auth.resetPasswordForEmail(
            email = normalizeEmail(email),
            redirectUrl = SupabaseClientProvider.PASSWORD_RESET_REDIRECT_URL
        )
        SupabaseClientProvider.awaitPasswordResetVerifierSaved()
    }

    suspend fun establishPasswordRecoverySession(code: String) {
        require(code.isNotBlank()) { "The password recovery link is missing its authorization code." }
        recoveryClient.auth.awaitInitialization()
        val exchangedSession = recoveryClient.auth.exchangeCodeForSession(code)
        val activeSession = recoveryClient.auth.currentSessionOrNull()
        check(
            activeSession?.accessToken == exchangedSession.accessToken &&
                hasActivePasswordRecoverySession() &&
                (exchangedSession.type.isBlank() || exchangedSession.type == "recovery")
        ) {
            "The password recovery session could not be verified. Request a new reset link."
        }
    }

    fun hasActivePasswordRecoverySession(): Boolean {
        // The isolated recovery client only exchanges codes created by resetPasswordForEmail.
        val session = recoveryClient.auth.currentSessionOrNull() ?: return false
        return session.accessToken.isNotBlank() &&
            session.refreshToken.isNotBlank() &&
            session.user?.id?.isNotBlank() == true &&
            (session.type.isBlank() || session.type == "recovery")
    }

    suspend fun updatePassword(password: String) {
        client.auth.updateUser {
            this.password = password
        }
    }

    suspend fun updatePasswordFromRecovery(password: String) {
        check(hasActivePasswordRecoverySession()) {
            "The password recovery session is missing or expired. Request a new reset link."
        }
        recoveryClient.auth.updateUser {
            this.password = password
        }
        recoveryClient.auth.clearSession()
    }

    data class EmailUpdateResult(
        val pendingEmail: String?,
        val confirmationSent: Boolean
    )

    suspend fun updateEmail(email: String): EmailUpdateResult {
        val userInfo = client.auth.updateUser {
            this.email = normalizeEmail(email)
        }
        val pendingEmail = userInfo.newEmail?.takeIf(String::isNotBlank)
        val confirmationSent = pendingEmail != null ||
            userInfo.emailChangeSentAt != null
        return EmailUpdateResult(
            pendingEmail = pendingEmail ?: email.takeIf {
                confirmationSent
            },
            confirmationSent = confirmationSent
        )
    }

    suspend fun signOut() {
        try {
            client.auth.signOut()
        } finally {
            clearLocalSession()
        }
    }

    suspend fun deleteAccount(userId: String? = null) {
        client.functions.invoke(
            function = "delete-account",
            body = com.example.studenthub.data.models.DeleteAccountRequest(userId)
        )
        if (userId == null || userId == SessionManager.currentUserId) {
            clearLocalSession()
        }
    }

    private suspend fun isAdminForSession(
        userId: String,
        clearOnFailure: Boolean
    ): Boolean =
        try {
            Log.d(TAG, "Checking admin allowlist")
            val isAdmin = AdminRepository.isAdmin(userId)
            Log.d(TAG, if (isAdmin) "Admin allowlist matched" else "Admin allowlist did not match")
            isAdmin
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(TAG, "Admin allowlist query failed (${error.javaClass.simpleName})")
            if (clearOnFailure) clearLocalSession()
            throw RoleVerificationException(error)
        }

    private suspend fun studentForSession(
        userId: String,
        clearOnFailure: Boolean
    ) =
        try {
            Log.d(TAG, "Loading student record")
            StudentRepository.getStudentForUser(userId).also { student ->
                Log.d(TAG, if (student == null) "No student record found" else "Student record loaded")
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(TAG, "Student record query or decoding failed (${error.javaClass.simpleName})")
            if (clearOnFailure) clearLocalSession()
            throw RoleVerificationException(error)
        }

    private suspend fun clearLocalSession() {
        try {
            client.auth.clearSession()
        } finally {
            SessionManager.clear()
        }
    }

    private fun normalizeEmail(email: String): String =
        email.trim().lowercase(Locale.ROOT)
}
