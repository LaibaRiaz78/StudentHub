package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.databinding.ActivityPendingBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class PendingActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "StudentHub.PendingActivity"
    }

    private lateinit var binding: ActivityPendingBinding
    private var studentId = ""
    private var isLoggingOut = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Pending activity onCreate started")
        if (!SessionManager.isStudent()) {
            Log.w(TAG, "Pending activity blocked: current session is not student")
            startActivity(Intent(this, SplashActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }
        binding = ActivityPendingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Log.i(TAG, "Pending activity layout initialized")
        studentId = intent.getStringExtra("STUDENT_ID") ?: SessionManager.currentStudentId
        binding.buttonLogout.setOnClickListener { logout() }
        binding.buttonCheckStatus.setOnClickListener {
            lifecycleScope.launch {
                try {
                    val student = StudentRepository.getStudent(studentId)
                        ?: error("The student record could not be found.")
                    val destination = when (student.status) {
                        ApplicationStatus.PENDING -> null
                        ApplicationStatus.APPROVED -> StudentDashboardActivity::class.java
                        ApplicationStatus.REJECTED -> RejectedActivity::class.java
                    }
                    if (destination == null) {
                        binding.textPendingName.text = "${student.fullName} - still under review"
                    } else {
                        startActivity(
                            Intent(this@PendingActivity, destination)
                                .putExtra("STUDENT_ID", studentId)
                                .addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TASK
                                )
                        )
                        finish()
                    }
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    Log.e(TAG, "Status check failed (${error.javaClass.simpleName})")
                    Toast.makeText(this@PendingActivity, error.message ?: "Unable to check application status.", Toast.LENGTH_LONG).show()
                }
            }
        }
        render()
    }

    private fun render() {
        lifecycleScope.launch {
            try {
                val student = StudentRepository.getStudent(studentId) ?: return@launch
                binding.textPendingName.text = student.fullName
                binding.textPendingId.text = "Student ID: ${student.rollNumber}"
                binding.textPendingDate.text = "Registered: ${student.registrationDate}"
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Pending details load failed (${error.javaClass.simpleName})")
                Toast.makeText(this@PendingActivity, error.message ?: "Unable to load application details.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun logout() {
        if (isLoggingOut || isFinishing || isDestroyed) return
        isLoggingOut = true
        binding.buttonLogout.isEnabled = false

        lifecycleScope.launch {
            try {
                AuthenticationRepository.signOut()
                Log.i(TAG, "Student logout completed")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Student logout failed", error)
                Toast.makeText(
                    this@PendingActivity,
                    getString(com.example.studenthub.R.string.logout_server_failed),
                    Toast.LENGTH_LONG
                ).show()
            }

            startActivity(Intent(this@PendingActivity, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        }
    }
}
