package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.databinding.ActivitySettingsBinding
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SettingsActivity : AppCompatActivity() {
    companion object {
        private const val TAG = "StudentHub.Settings"
    }

    private var isLoggingOut = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonEditProfile.visibility =
            if (SessionManager.isStudent()) android.view.View.VISIBLE else android.view.View.GONE
        binding.buttonEditProfile.setOnClickListener {
            startActivity(Intent(this, EditStudentActivity::class.java)
                .putExtra(StudentDetailsActivity.EXTRA_STUDENT_ID, SessionManager.currentStudentId))
        }
        binding.buttonPrivacy.setOnClickListener {
            startActivity(Intent(this, PrivacyPolicyActivity::class.java))
        }
        binding.buttonHelp.setOnClickListener {
            startActivity(Intent(this, HelpActivity::class.java).putExtra("ABOUT", false))
        }
        binding.buttonFaq.setOnClickListener {
            startActivity(Intent(this, FaqActivity::class.java))
        }
        binding.buttonAbout.setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }
        binding.buttonLogout.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Log out")
                .setMessage("End this session and return to Login?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Log out") { _, _ -> logout() }
                .show()
        }
        if (SessionManager.isStudent()) {
            binding.buttonDeleteAccount.setOnClickListener {
                AlertDialog.Builder(this)
                    .setTitle("Delete Account")
                    .setMessage("This permanently removes your authentication account and student records. This cannot be undone.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete Account") { _, _ ->
                        lifecycleScope.launch {
                            try {
                                AuthenticationRepository.deleteAccount()
                                startActivity(Intent(this@SettingsActivity, LoginActivity::class.java).apply {
                                    putExtra("LOGIN_MESSAGE", "Your account was securely deleted.")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                                })
                                finish()
                            } catch (error: Exception) {
                                Toast.makeText(this@SettingsActivity, error.message ?: "Unable to delete your account.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }.show()
            }
        } else binding.buttonDeleteAccount.visibility = android.view.View.GONE

        when (AppCompatDelegate.getDefaultNightMode()) {
            AppCompatDelegate.MODE_NIGHT_NO -> binding.themeLight.isChecked = true
            AppCompatDelegate.MODE_NIGHT_YES -> binding.themeDark.isChecked = true
            else -> binding.themeSystem.isChecked = true
        }
        binding.themeLight.setOnClickListener { AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO) }
        binding.themeDark.setOnClickListener { AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES) }
        binding.themeSystem.setOnClickListener { AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM) }
    }

    private fun logout() {
        if (isLoggingOut || isFinishing || isDestroyed) return
        isLoggingOut = true

        lifecycleScope.launch {
            try {
                AuthenticationRepository.signOut()
                Log.i(TAG, "Logout completed")
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.e(TAG, "Logout failed; local session was cleared", error)
                Toast.makeText(
                    this@SettingsActivity,
                    getString(com.example.studenthub.R.string.logout_server_failed),
                    Toast.LENGTH_LONG
                ).show()
            }

            startActivity(Intent(this@SettingsActivity, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        }
    }
}
