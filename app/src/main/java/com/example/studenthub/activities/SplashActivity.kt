package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.databinding.ActivitySplashBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySplashBinding
    private var navigationStarted = false
    private val sessionViewModel by lazy {
        ViewModelProvider(this).get(SplashSessionViewModel::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        lifecycleScope.launch {
            val status = try {
                sessionViewModel.restoreSession().await()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                navigateOnce(
                    LoginActivity::class.java,
                    loginMessage = error.message ?: "Unable to restore the saved session. Please sign in again."
                )
                return@launch
            }
            val destination = when {
                SessionManager.isAdmin() -> MainActivity::class.java
                SessionManager.isStudent() -> when (status) {
                    ApplicationStatus.PENDING -> PendingActivity::class.java
                    ApplicationStatus.APPROVED -> StudentDashboardActivity::class.java
                    ApplicationStatus.REJECTED -> RejectedActivity::class.java
                    null -> LoginActivity::class.java
                }
                else -> LoginActivity::class.java
            }
            navigateOnce(
                destination = destination,
                studentId = if (SessionManager.isStudent()) SessionManager.currentStudentId else null,
                clearTask = true
            )
        }
    }

    private fun navigateOnce(
        destination: Class<*>,
        studentId: String? = null,
        loginMessage: String? = null,
        clearTask: Boolean = false
    ) {
        if (navigationStarted || isFinishing || isDestroyed) return
        navigationStarted = true
        startActivity(Intent(this, destination).apply {
            studentId?.let { putExtra("STUDENT_ID", it) }
            loginMessage?.let { putExtra("LOGIN_MESSAGE", it) }
            if (clearTask) flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}

private class SplashSessionViewModel : ViewModel() {
    private val sessionRestoration: Deferred<ApplicationStatus?> by lazy {
        viewModelScope.async { AuthenticationRepository.restoreSession() }
    }

    fun restoreSession(): Deferred<ApplicationStatus?> = sessionRestoration
}
