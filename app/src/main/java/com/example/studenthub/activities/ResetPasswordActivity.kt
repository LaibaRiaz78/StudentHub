package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.R
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.SupabaseClientProvider
import com.example.studenthub.databinding.ActivityResetPasswordBinding
import kotlinx.coroutines.launch

class ResetPasswordActivity : AppCompatActivity() {
    private lateinit var binding: ActivityResetPasswordBinding
    private var recoverySessionReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResetPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.layoutResetForm.visibility = View.GONE
        binding.buttonResetBack.setOnClickListener { returnToLogin() }
        binding.buttonUpdatePassword.setOnClickListener { updatePassword() }
        handleRecoveryLink(intent)
    }

    private fun handleRecoveryLink(intent: Intent) {
        val data = intent.data
        if (data?.scheme != SupabaseClientProvider.AUTH_DEEP_LINK_SCHEME ||
            data.host != SupabaseClientProvider.AUTH_DEEP_LINK_HOST ||
            data.path != "/password-reset"
        ) {
            showInvalidLink()
            return
        }

        binding.textResetMessage.text = getString(R.string.recovery_link_verifying)
        val code = data.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            showInvalidLink()
            return
        }

        lifecycleScope.launch {
            try {
                AuthenticationRepository.establishPasswordRecoverySession(code)
                recoverySessionReady = true
                binding.textResetMessage.text = getString(R.string.reset_password_instructions)
                binding.layoutResetForm.visibility = View.VISIBLE
            } catch (_: Exception) {
                showInvalidLink()
            }
        }
    }

    private fun updatePassword() {
        if (!recoverySessionReady ||
            !AuthenticationRepository.hasActivePasswordRecoverySession()
        ) {
            showInvalidLink()
            return
        }

        val password = binding.inputNewPassword.text?.toString().orEmpty()
        val confirmation = binding.inputConfirmPassword.text?.toString().orEmpty()
        binding.inputNewPassword.error =
            if (password.length < 6) getString(R.string.password_too_short) else null
        binding.inputConfirmPassword.error =
            if (confirmation != password) getString(R.string.passwords_do_not_match) else null
        if (password.length < 6 || confirmation != password) return

        binding.buttonUpdatePassword.isEnabled = false
        lifecycleScope.launch {
            try {
                AuthenticationRepository.updatePasswordFromRecovery(password)
                startActivity(Intent(this@ResetPasswordActivity, LoginActivity::class.java).apply {
                    putExtra("LOGIN_MESSAGE", getString(R.string.password_reset_success))
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
            } catch (error: Exception) {
                binding.textResetMessage.text =
                    error.message ?: getString(R.string.password_reset_failed)
                binding.buttonUpdatePassword.isEnabled = true
            }
        }
    }

    private fun showInvalidLink() {
        recoverySessionReady = false
        binding.layoutResetForm.visibility = View.GONE
        binding.textResetMessage.text = getString(R.string.recovery_link_invalid)
    }

    private fun returnToLogin() {
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finish()
    }
}
