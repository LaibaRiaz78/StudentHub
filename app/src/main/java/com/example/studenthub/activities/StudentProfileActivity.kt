package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.databinding.ActivityProfileBinding
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.launch

class StudentProfileActivity : AppCompatActivity() {
    private lateinit var binding: ActivityProfileBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SessionManager.isStudent()) { finish(); return }
        binding = ActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonEditProfile.setOnClickListener {
            startActivity(Intent(this, EditStudentActivity::class.java)
                .putExtra(StudentDetailsActivity.EXTRA_STUDENT_ID, SessionManager.currentStudentId))
        }
        loadProfile()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) loadProfile()
    }

    private fun loadProfile() {
        lifecycleScope.launch {
            try {
                val student = StudentRepository.getStudent(SessionManager.currentStudentId)
                if (student == null) {
                    finish()
                    return@launch
                }
                val initials = student.fullName.split(Regex("\\s+")).take(2)
                    .mapNotNull { it.firstOrNull()?.toString() }.joinToString("")
                binding.textInitials.text = initials.uppercase()
                binding.textProfileName.text = student.fullName
                binding.textProfileId.text = "Student ID: ${student.rollNumber}"
                binding.textProfileEmail.text = "Email: ${student.email}"
                binding.textProfilePhone.text = "Phone: ${student.phoneNumber}"
                binding.textProfileDepartment.text = "Department: ${student.department}"
                binding.textProfileProgram.text = "Program: ${student.program}"
                binding.textProfileSemester.text = "Semester: ${student.semester}"
                binding.textProfileUsername.text = "Username: ${student.username}"
                binding.textProfileStatus.text = "Status: ${student.status}"
            } catch (error: Exception) {
                Toast.makeText(this@StudentProfileActivity, error.message ?: "Unable to load your profile.", Toast.LENGTH_LONG).show()
            }
        }
    }
}
