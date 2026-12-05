package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.RoleVerificationException
import com.example.studenthub.databinding.ActivityLoginBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import com.example.studenthub.utils.ValidationUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {
    private lateinit var binding: ActivityLoginBinding
    private var isPasswordResetRequestInProgress = false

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
            if (isPasswordResetRequestInProgress) return@setOnClickListener
            if (!ValidationUtils.validEmail(email)) {
                binding.inputUsername.error = getString(com.example.studenthub.R.string.invalid_email)
                return@setOnClickListener
            }
            isPasswordResetRequestInProgress = true
            binding.textForgotPassword.isEnabled = false
            lifecycleScope.launch {
                try {
                    AuthenticationRepository.requestPasswordReset(email)
                    binding.textLoginMessage.text = "Password reset instructions were sent if this email is registered."
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    binding.textLoginMessage.text = error.message ?: "Unable to send the password reset email."
                } finally {
                    isPasswordResetRequestInProgress = false
                    binding.textForgotPassword.isEnabled = true
                }
            }
        }
    }

    private fun signIn() {
        val email = binding.inputUsername.text?.toString()?.trim().orEmpty()
        val password = binding.inputPassword.text?.toString().orEmpty()
        binding.inputUsername.error = when {
            email.isBlank() -> getString(com.example.studenthub.R.string.required_field)
            !ValidationUtils.validEmail(email) -> getString(com.example.studenthub.R.string.invalid_email)
            else -> null
        }
        binding.inputPassword.error = if (password.isBlank()) getString(com.example.studenthub.R.string.required_field) else null
        if (email.isBlank() || !ValidationUtils.validEmail(email) || password.isBlank()) return

        binding.buttonSignIn.isEnabled = false
        binding.buttonSignIn.text = getString(com.example.studenthub.R.string.signing_in)
        lifecycleScope.launch {
            try {
                val studentStatus = AuthenticationRepository.signIn(email, password)
                val destination = if (SessionManager.isAdmin()) {
                    MainActivity::class.java
                } else {
                    when (studentStatus) {
                        ApplicationStatus.PENDING -> PendingActivity::class.java
                        ApplicationStatus.APPROVED -> StudentDashboardActivity::class.java
                        ApplicationStatus.REJECTED -> RejectedActivity::class.java
                        null -> error("The student application status could not be loaded.")
                    }
                }
                startActivity(Intent(this@LoginActivity, destination)
                    .putExtra("STUDENT_ID", SessionManager.currentStudentId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                finish()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: RoleVerificationException) {
                binding.textLoginMessage.text = error.message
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
