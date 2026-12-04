package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.databinding.ActivityLoginBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        intent.getStringExtra("LOGIN_MESSAGE")?.let { binding.textLoginMessage.text = it }
        binding.buttonSignIn.setOnClickListener { signIn() }
        binding.textRegister.setOnClickListener {
            startActivity(Intent(this, RegisterStudentActivity::class.java))
        }
        binding.textForgotPassword.setOnClickListener {
            val email = binding.inputUsername.text?.toString()?.trim().orEmpty()
            if (!com.example.studenthub.utils.ValidationUtils.validEmail(email)) {
                binding.inputUsername.error = getString(com.example.studenthub.R.string.invalid_email)
                return@setOnClickListener
            }
            lifecycleScope.launch {
                try {
                    AuthenticationRepository.requestPasswordReset(email)
                    binding.textLoginMessage.text = "Password reset instructions were sent if this email is registered."
                } catch (error: Exception) {
                    binding.textLoginMessage.text = error.message ?: "Unable to send the password reset email."
                }
            }
        }
    }

    private fun signIn() {
        val username = binding.inputUsername.text?.toString()?.trim().orEmpty()
        val password = binding.inputPassword.text?.toString().orEmpty()
        binding.inputUsername.error = if (username.isBlank()) getString(com.example.studenthub.R.string.required_field) else null
        binding.inputPassword.error = if (password.isBlank()) getString(com.example.studenthub.R.string.required_field) else null
        if (username.isBlank() || password.isBlank()) return

        binding.buttonSignIn.isEnabled = false
        binding.buttonSignIn.text = getString(com.example.studenthub.R.string.signing_in)
        lifecycleScope.launch {
            try {
                AuthenticationRepository.signIn(username, password)
                val destination = if (SessionManager.isAdmin()) {
                    MainActivity::class.java
                } else {
                    when (StudentRepository.getStudent(SessionManager.currentStudentId)?.status) {
                        ApplicationStatus.PENDING -> PendingActivity::class.java
                        ApplicationStatus.APPROVED -> StudentDashboardActivity::class.java
                        ApplicationStatus.REJECTED -> RejectedActivity::class.java
                        null -> error("The student record could not be loaded.")
                    }
                }
                startActivity(Intent(this@LoginActivity, destination)
                    .putExtra("STUDENT_ID", SessionManager.currentStudentId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            } catch (error: Exception) {
                binding.textLoginMessage.text = error.message ?: "Unable to sign in."
                SessionManager.clear()
            } finally {
            binding.buttonSignIn.isEnabled = true
            binding.buttonSignIn.text = getString(com.example.studenthub.R.string.sign_in)
            }
        }
    }
}
