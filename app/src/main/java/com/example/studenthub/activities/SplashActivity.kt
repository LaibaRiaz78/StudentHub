package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.R
import com.example.studenthub.databinding.ActivitySplashBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SplashActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "StudentHub.Splash"
    }

    private lateinit var binding: ActivitySplashBinding
    private var navigationStarted = false
    private val sessionViewModel by lazy {
        ViewModelProvider(this)[SplashSessionViewModel::class.java]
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
                Log.e(TAG, "Saved-session initialization failed", error)
                SessionManager.clear()
                navigateOnce(
                    LoginActivity::class.java,
                    loginMessage = getString(R.string.session_restore_failed)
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
