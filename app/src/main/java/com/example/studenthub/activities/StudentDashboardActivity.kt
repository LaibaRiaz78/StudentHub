package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.databinding.ActivityStudentDashboardBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class StudentDashboardActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "StudentHub.StudentDashboard"
    }

    private lateinit var binding: ActivityStudentDashboardBinding
    private var studentId = ""
    private var isLoggingOut = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Student dashboard onCreate started")
        if (!SessionManager.isStudent()) {
            Log.w(TAG, "Student dashboard blocked: current session is not student")
            startActivity(Intent(this, SplashActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }
        binding = ActivityStudentDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Log.i(TAG, "Student dashboard layout initialized")
        studentId = intent.getStringExtra("STUDENT_ID") ?: SessionManager.currentStudentId
        binding.buttonLogout.setOnClickListener { logout() }
        binding.buttonEditProfile.setOnClickListener {
            startActivity(Intent(this, EditStudentActivity::class.java)
                .putExtra(StudentDetailsActivity.EXTRA_STUDENT_ID, studentId))
        }
        binding.buttonProfile.setOnClickListener {
            startActivity(Intent(this, StudentProfileActivity::class.java))
        }
        binding.buttonApplication.setOnClickListener {
            startActivity(Intent(this, StudentDetailsActivity::class.java)
                .putExtra(StudentDetailsActivity.EXTRA_STUDENT_ID, studentId)
                .putExtra("STUDENT_VIEW", true))
        }
        binding.buttonNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }
        binding.buttonSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) {
            Log.d(TAG, "Refreshing student dashboard")
            render()
        }
    }

    private fun render() {
        lifecycleScope.launch {
            try {
                val student = StudentRepository.getStudent(studentId)
                if (student == null || student.status != ApplicationStatus.APPROVED) {
                    Log.w(TAG, "Student dashboard access denied by current application status")
                    finish()
                    return@launch
                }
                binding.textStudentName.text = student.fullName
                binding.textStudentId.text = "Student ID: ${student.rollNumber}"
                binding.textStudentDepartment.text = "${student.department} | Semester ${student.semester}"
                binding.textProfileProgram.text = "Program: ${student.program}"
                binding.textProfileSemester.text = "Semester: ${student.semester}"
                binding.textProfileEmail.text = "Email: ${student.email}"
                binding.textProfilePhone.text = "Phone: ${student.phoneNumber}"
                Log.i(TAG, "Student dashboard data rendered")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Student dashboard data load failed (${error.javaClass.simpleName})")
                Toast.makeText(this@StudentDashboardActivity, error.message ?: "Unable to load the approved student dashboard.", Toast.LENGTH_LONG).show()
                finish()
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
                    this@StudentDashboardActivity,
                    getString(com.example.studenthub.R.string.logout_server_failed),
                    Toast.LENGTH_LONG
                ).show()
            }

            navigateToLogin()
        }
    }

    private fun navigateToLogin() {
        if (isFinishing || isDestroyed) return
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}
