
package com.example.studenthub.activities

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.res.ColorStateList
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.R
import com.example.studenthub.data.AdminRepository
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.databinding.ActivityMainBinding
import com.example.studenthub.databinding.ItemRecentStudentBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.models.Student
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.PrintWriter
import java.io.StringWriter

class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "StudentHub.AdminDashboard"
        private const val RECENT_STUDENT_LIMIT = 5
    }

    private var _binding: ActivityMainBinding? = null
    private val binding: ActivityMainBinding
        get() = checkNotNull(_binding) {
            "MainActivity binding is not available."
        }

    private var dashboardRefreshJob: Job? = null
    private var isLoggingOut = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Log.i(TAG, "Admin dashboard initialization started")

        try {
            if (!SessionManager.isAdmin()) {
                Log.w(TAG, "Admin session validation failed")
                redirectToSplash()
                return
            }

            Log.i(TAG, "Admin session validated")

            Log.i(TAG, "Inflating admin dashboard layout")
            val activityBinding = ActivityMainBinding.inflate(layoutInflater)
            Log.i(TAG, "Admin dashboard layout inflated")
            _binding = activityBinding

            Log.i(TAG, "Setting admin dashboard content view")
            setContentView(activityBinding.root)
            Log.i(TAG, "Admin dashboard content view set")

            Log.i(TAG, "Admin dashboard layout initialized")

            Log.i(TAG, "Setting up admin navigation")
            setupNavigation()
            Log.i(TAG, "Admin navigation setup completed")

            Log.i(TAG, "Setting up admin dashboard actions")
            setupDashboardActions()
            Log.i(TAG, "Admin dashboard actions setup completed")

            Log.i(TAG, "Admin dashboard initialization completed")

        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Exception) {
            Log.e(
                TAG,
                "Admin dashboard initialization failed " +
                    "(${error.javaClass.name}): ${error.message}",
                error
            )

            val stackTraceWriter = StringWriter()
            PrintWriter(stackTraceWriter).use { writer ->
                error.printStackTrace(writer)
            }
            val diagnosticText = redactDiagnosticSecrets(
                "Exception: ${error.javaClass.name}\n" +
                    "Message: ${error.message ?: "(no message)"}\n\n" +
                    stackTraceWriter.toString()
            )
            val scrollView = ScrollView(this).apply {
                addView(
                    TextView(this@MainActivity).apply {
                        text = diagnosticText
                        setTextIsSelectable(true)
                        setPadding(32, 24, 32, 24)
                    }
                )
            }

            AlertDialog.Builder(this)
                .setTitle("Admin dashboard initialization error")
                .setView(scrollView)
                .setPositiveButton("Copy Error", null)
                .setNegativeButton("Close", null)
                .create()
                .apply {
                    setOnShowListener {
                        getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                            val clipboard =
                                getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText(
                                    "Admin dashboard error",
                                    diagnosticText
                                )
                            )
                            Toast.makeText(
                                this@MainActivity,
                                "Diagnostic error copied",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    show()
                }
        }
    }

    private fun redactDiagnosticSecrets(value: String): String {
        return value
            .replace(
                Regex(
                    """(?i)\b(password|passwd|access[_-]?token|refresh[_-]?token|authorization|session[_-]?(?:token|id|key)|api[_-]?key|client[_-]?secret)(\s*[=:]\s*)(?:"[^"]*"|'[^']*'|[^\s,;&}]+)"""
                ),
                "\$1\$2[REDACTED]"
            )
            .replace(
                Regex("""(?i)\b(bearer\s+)[A-Za-z0-9._~+/=-]+"""),
                "\$1[REDACTED]"
            )
            .replace(
                Regex("""\beyJ[A-Za-z0-9_-]*\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\b"""),
                "[REDACTED JWT]"
            )
    }

    private fun setupNavigation() {
        val activityBinding = _binding ?: return

        activityBinding.buttonRegister.setOnClickListener {
            openStudents(ApplicationStatus.PENDING)
        }

        activityBinding.buttonViewStudents.setOnClickListener {
            openStudents()
        }

        activityBinding.bottomNavigation.navHome.setOnClickListener {
            refreshDashboard()
        }

        activityBinding.bottomNavigation.navStudents.setOnClickListener {
            openStudents()
        }

        activityBinding.bottomNavigation.navRegister.setOnClickListener {
            openStudents(ApplicationStatus.PENDING)
        }

        val tealColor = getColor(R.color.teal)
        val secondaryColor = getColor(R.color.text_secondary)

        activityBinding.bottomNavigation.navHome.setTextColor(tealColor)

        activityBinding.bottomNavigation.navHome
            .setCompoundDrawableTintList(ColorStateList.valueOf(tealColor))

        activityBinding.bottomNavigation.navStudents
            .setCompoundDrawableTintList(ColorStateList.valueOf(secondaryColor))

        activityBinding.bottomNavigation.navRegister
            .setCompoundDrawableTintList(ColorStateList.valueOf(secondaryColor))

        activityBinding.bottomNavigation.navHome.textSize = 12f
        activityBinding.bottomNavigation.navStudents.textSize = 12f
        activityBinding.bottomNavigation.navRegister.textSize = 12f

        Log.d(TAG, "Admin navigation initialized")
    }

    private fun setupDashboardActions() {
        val activityBinding = _binding ?: return

        activityBinding.buttonReports.setOnClickListener {
            startActivity(Intent(this, ReportsActivity::class.java))
        }

        activityBinding.buttonNotifications.setOnClickListener {
            startActivity(Intent(this, NotificationsActivity::class.java))
        }

        activityBinding.buttonSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        activityBinding.buttonHelp.setOnClickListener {
            startActivity(
                Intent(this, HelpActivity::class.java)
                    .putExtra("ABOUT", false)
            )
        }

        activityBinding.buttonLogout.setOnClickListener {
            logout()
        }

        Log.d(TAG, "Admin dashboard actions initialized")
    }

    override fun onResume() {
        super.onResume()

        if (_binding != null && !isLoggingOut) {
            refreshDashboard()
        }
    }

    private fun refreshDashboard() {
        if (_binding == null || isFinishing || isDestroyed || isLoggingOut) {
            return
        }

        dashboardRefreshJob?.cancel()

        Log.d(TAG, "Admin dashboard refresh started")

        dashboardRefreshJob = lifecycleScope.launch {
            loadDashboardData()
        }
    }

    private suspend fun loadDashboardData() {
        try {
            Log.d(TAG, "Loading admin student records")

            val students = AdminRepository.listStudents()

            ensureActivityAvailable()

            Log.d(TAG, "Admin student records loaded successfully")

            renderDashboard(students)

            Log.d(TAG, "Admin dashboard refresh completed")

        } catch (cancellation: CancellationException) {
            Log.d(TAG, "Admin dashboard refresh cancelled")
            throw cancellation

        } catch (error: Exception) {
            Log.e(
                TAG,
                "Admin dashboard refresh failed: ${error.javaClass.simpleName}",
                error
            )

            if (!isFinishing && !isDestroyed && _binding != null) {
                Toast.makeText(
                    this,
                    "Unable to load admin dashboard. Please try again.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun renderDashboard(students: List<Student>) {
        ensureActivityAvailable()

        val activityBinding = _binding ?: return

        val pendingCount = students.count {
            it.status == ApplicationStatus.PENDING
        }

        val approvedCount = students.count {
            it.status == ApplicationStatus.APPROVED
        }

        val rejectedCount = students.count {
            it.status == ApplicationStatus.REJECTED
        }

        activityBinding.textTotalStudents.text = students.size.toString()
        activityBinding.textPending.text = pendingCount.toString()
        activityBinding.textApproved.text = approvedCount.toString()
        activityBinding.textRejected.text = rejectedCount.toString()

        activityBinding.recentStudentsContainer.removeAllViews()

        activityBinding.textRecentEmpty.visibility =
            if (students.isEmpty()) View.VISIBLE else View.GONE

        val recentStudents = students
            .sortedByDescending(Student::registrationDate)
            .take(RECENT_STUDENT_LIMIT)

        recentStudents.forEach { student ->

            ensureActivityAvailable()

            val row = ItemRecentStudentBinding.inflate(
                layoutInflater,
                activityBinding.recentStudentsContainer,
                false
            )

            row.textRecentName.text = student.fullName

            row.textRecentMeta.text =
                "Student ID: ${student.rollNumber} • ${student.status}"

            row.textRecentAvatar.text = student.fullName
                .trim()
                .split(Regex("\\s+"))
                .take(2)
                .mapNotNull { it.firstOrNull()?.toString() }
                .joinToString("")
                .uppercase()

            val spacing = (12 * resources.displayMetrics.density).toInt()

            val layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = spacing
            }

            activityBinding.recentStudentsContainer.addView(
                row.root,
                layoutParams
            )
        }
    }

    private fun ensureActivityAvailable() {
        if (isFinishing || isDestroyed || _binding == null) {
            throw CancellationException(
                "Admin dashboard activity is no longer available."
            )
        }
    }

    private fun logout() {
        if (isLoggingOut || isFinishing || isDestroyed) {
            return
        }

        isLoggingOut = true
        dashboardRefreshJob?.cancel()

        Log.i(TAG, "Admin logout started")

        lifecycleScope.launch {
            try {
                AuthenticationRepository.signOut()

                Log.i(TAG, "Admin logout completed")

                navigateToLogin()

            } catch (cancellation: CancellationException) {
                throw cancellation

            } catch (error: Exception) {
                Log.e(
                    TAG,
                    "Admin logout failed: ${error.javaClass.simpleName}",
                    error
                )

                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(
                        this@MainActivity,
                        "Unable to complete server logout. Returning to login.",
                        Toast.LENGTH_LONG
                    ).show()
                }

                navigateToLogin()
            }
        }
    }

    private fun navigateToLogin() {
        if (isFinishing || isDestroyed) {
            return
        }

        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )

        finish()
    }

    private fun redirectToSplash() {
        if (isFinishing || isDestroyed) {
            return
        }

        startActivity(
            Intent(this, SplashActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )

        finish()
    }

    private fun openRegister() {
        startActivity(Intent(this, RegisterStudentActivity::class.java))
    }

    private fun openStudents() {
        startActivity(Intent(this, StudentListActivity::class.java))
    }

    private fun openStudents(status: ApplicationStatus) {
        startActivity(
            Intent(this, StudentListActivity::class.java)
                .putExtra("STATUS_FILTER", status.name)
        )
    }

    override fun onDestroy() {
        dashboardRefreshJob?.cancel()
        dashboardRefreshJob = null

        _binding = null

        Log.d(TAG, "Admin dashboard destroyed")

        super.onDestroy()
    }
}
