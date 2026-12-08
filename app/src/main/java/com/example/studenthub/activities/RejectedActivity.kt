package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.databinding.ActivityRejectedBinding
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class RejectedActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "StudentHub.RejectedActivity"
    }

    private var isLoggingOut = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Rejected activity onCreate started")
        if (!SessionManager.isStudent()) {
            Log.w(TAG, "Rejected activity blocked: current session is not student")
            startActivity(Intent(this, SplashActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }
        val binding = ActivityRejectedBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Log.i(TAG, "Rejected activity layout initialized")
        val id = intent.getStringExtra("STUDENT_ID") ?: SessionManager.currentStudentId
        lifecycleScope.launch {
            try {
                val student = StudentRepository.getStudent(id)
                binding.textRejectionReason.text =
                    "Reason: ${student?.rejectionReason?.ifBlank { "No reason was provided." } ?: "No reason was provided."}"
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Rejection details load failed (${error.javaClass.simpleName})")
                Toast.makeText(this@RejectedActivity, error.message ?: "Unable to load the rejection reason.", Toast.LENGTH_LONG).show()
            }
        }
        binding.buttonLogout.setOnClickListener {
            logout()
        }
    }

    private fun logout() {
        if (isLoggingOut || isFinishing || isDestroyed) return
        isLoggingOut = true

        lifecycleScope.launch {
            try {
                AuthenticationRepository.signOut()
                Log.i(TAG, "Student logout completed")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Student logout failed", error)
                Toast.makeText(
                    this@RejectedActivity,
                    getString(com.example.studenthub.R.string.logout_server_failed),
                    Toast.LENGTH_LONG
                ).show()
            }

            startActivity(Intent(this@RejectedActivity, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        }
    }
}
