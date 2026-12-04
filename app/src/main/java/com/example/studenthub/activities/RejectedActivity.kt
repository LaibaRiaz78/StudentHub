package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.databinding.ActivityRejectedBinding
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.launch

class RejectedActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SessionManager.isStudent()) { finish(); return }
        val binding = ActivityRejectedBinding.inflate(layoutInflater)
        setContentView(binding.root)
        val id = intent.getStringExtra("STUDENT_ID") ?: SessionManager.currentStudentId
        lifecycleScope.launch {
            try {
                val student = StudentRepository.getStudent(id)
                binding.textRejectionReason.text =
                    "Reason: ${student?.rejectionReason?.ifBlank { "No reason was provided." } ?: "No reason was provided."}"
            } catch (error: Exception) {
                Toast.makeText(this@RejectedActivity, error.message ?: "Unable to load the rejection reason.", Toast.LENGTH_LONG).show()
            }
        }
        binding.buttonLogout.setOnClickListener {
            lifecycleScope.launch {
                try {
                    AuthenticationRepository.signOut()
                    startActivity(Intent(this@RejectedActivity, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                } catch (error: Exception) {
                    Toast.makeText(this@RejectedActivity, error.message ?: "Unable to log out.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}
