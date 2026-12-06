package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.databinding.ActivityMainBinding
import com.example.studenthub.data.AdminRepository
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import com.example.studenthub.models.Student
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "StudentHub.AdminDashboard"
    }

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.i(TAG, "Admin dashboard onCreate started")
        if (!SessionManager.isAdmin()) {
            Log.w(TAG, "Admin dashboard blocked: current session is not admin")
            startActivity(Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
            return
        }
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        Log.i(TAG, "Admin dashboard layout initialized")
        binding.buttonRegister.setOnClickListener { openStudents(ApplicationStatus.PENDING) }
        binding.buttonViewStudents.setOnClickListener { openStudents() }
        binding.bottomNavigation.navHome.setOnClickListener { }
        binding.bottomNavigation.navStudents.setOnClickListener { openStudents() }
        binding.bottomNavigation.navRegister.setOnClickListener { openStudents(ApplicationStatus.PENDING) }
        binding.bottomNavigation.navHome.setTextColor(getColor(com.example.studenthub.R.color.teal))
        binding.bottomNavigation.navHome.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(getColor(com.example.studenthub.R.color.teal)))
        binding.bottomNavigation.navStudents.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(getColor(com.example.studenthub.R.color.text_secondary)))
        binding.bottomNavigation.navRegister.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(getColor(com.example.studenthub.R.color.text_secondary)))
        binding.bottomNavigation.navHome.textSize = 12f
        binding.bottomNavigation.navStudents.textSize = 12f
        binding.bottomNavigation.navRegister.textSize = 12f
        binding.buttonReports.setOnClickListener { startActivity(Intent(this, ReportsActivity::class.java)) }
        binding.buttonNotifications.setOnClickListener { startActivity(Intent(this, NotificationsActivity::class.java)) }
        binding.buttonSettings.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.buttonHelp.setOnClickListener {
            startActivity(Intent(this, HelpActivity::class.java).putExtra("ABOUT", false))
        }
        binding.buttonLogout.setOnClickListener {
            lifecycleScope.launch {
                try {
                    AuthenticationRepository.signOut()
                    startActivity(Intent(this@MainActivity, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                } catch (error: Exception) {
                    Toast.makeText(this@MainActivity, error.message ?: "Unable to log out.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) {
            Log.d(TAG, "Refreshing admin dashboard")
            lifecycleScope.launch { refreshDashboard() }
        }
    }

    private suspend fun refreshDashboard() {
        var students = emptyList<Student>()
        try {
            students = AdminRepository.listStudents()
            binding.textTotalStudents.text = students.size.toString()
            binding.textComputerScience.text = students.count { it.status == ApplicationStatus.PENDING }.toString()
            binding.textSoftwareEngineering.text = students.count { it.status == ApplicationStatus.APPROVED }.toString()
            binding.textInformationTechnology.text = students.count { it.status == ApplicationStatus.REJECTED }.toString()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(TAG, "Admin dashboard data load failed (${error.javaClass.simpleName})")
            Toast.makeText(this, error.message ?: "Unable to load the admin dashboard.", Toast.LENGTH_LONG).show()
        }
        binding.recentStudentsContainer.removeAllViews()
        students.sortedByDescending(Student::registrationDate).take(5).forEach { student ->
            val row = com.example.studenthub.databinding.ItemRecentStudentBinding.inflate(
                layoutInflater, binding.recentStudentsContainer, false
            )
            row.textRecentName.text = student.fullName
            row.textRecentMeta.text = "Student ID: ${student.rollNumber} • ${student.status}"
            row.textRecentAvatar.text = student.fullName.trim().split(Regex("\\s+"))
                .take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("")
                .uppercase()
            val spacing = (12 * resources.displayMetrics.density).toInt()
            val layoutParams = android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT
            )
            layoutParams.bottomMargin = spacing
            binding.recentStudentsContainer.addView(row.root, layoutParams)
        }
    }

    private fun openRegister() = startActivity(Intent(this, RegisterStudentActivity::class.java))
    private fun openStudents() = startActivity(Intent(this, StudentListActivity::class.java))
    private fun openStudents(status: ApplicationStatus) =
        startActivity(Intent(this, StudentListActivity::class.java).putExtra("STATUS_FILTER", status.name))
}
