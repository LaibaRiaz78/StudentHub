package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.util.Log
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
    companion object {
        private const val TAG = "StudentHub.Login"
    }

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
                    Log.e(TAG, "Password reset request failed", error)
                    binding.textLoginMessage.setText(
                        com.example.studenthub.R.string.password_reset_request_failed
                    )
                } finally {
                    isPasswordResetRequestInProgress = false
                    if (!isFinishing && !isDestroyed) {
                        binding.textForgotPassword.isEnabled = true
                    }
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
            var stage = "authentication and role verification"
            try {
                Log.i(TAG, "Login flow started")
                val studentStatus = AuthenticationRepository.signIn(email, password)
                stage = "destination selection"
                val isAdmin = SessionManager.isAdmin()
                val destination = if (isAdmin) {
                    MainActivity::class.java
                } else {
                    when (studentStatus) {
                        ApplicationStatus.PENDING -> PendingActivity::class.java
                        ApplicationStatus.APPROVED -> StudentDashboardActivity::class.java
                        ApplicationStatus.REJECTED -> RejectedActivity::class.java
                        null -> error("The student application status could not be loaded.")
                    }
                }
                Log.i(
                    TAG,
                    "Destination selected: ${destination.simpleName} (role=${if (isAdmin) "ADMIN" else "STUDENT"})"
                )
                stage = "starting destination activity"
                startActivity(Intent(this@LoginActivity, destination)
                    .putExtra("STUDENT_ID", SessionManager.currentStudentId)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                Log.i(TAG, "Destination activity launch requested")
                finish()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: RoleVerificationException) {
                Log.e(TAG, "Login role verification failed", error)
                binding.textLoginMessage.setText(
                    com.example.studenthub.R.string.account_role_verification_failed
                )
            } catch (error: Exception) {
                Log.e(TAG, "Login flow failed during $stage", error)
                binding.textLoginMessage.setText(com.example.studenthub.R.string.login_failed)
                SessionManager.clear()
            } finally {
                if (!isFinishing && !isDestroyed) {
                    binding.buttonSignIn.isEnabled = true
                    binding.buttonSignIn.text = getString(com.example.studenthub.R.string.sign_in)
                }
            }
        }
    }
}
