package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.R
import com.example.studenthub.data.AdminRepository
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.databinding.ActivityStudentDetailsBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.models.Student
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.launch

class StudentDetailsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityStudentDetailsBinding
    private var studentId = ""
    private var studentView = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        studentView = intent.getBooleanExtra("STUDENT_VIEW", false)
        if ((!studentView && !SessionManager.isAdmin()) ||
            (studentView && !SessionManager.isStudent())) {
            finish()
            return
        }
        binding = ActivityStudentDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        studentId = intent.getStringExtra(EXTRA_STUDENT_ID).orEmpty()
        if (studentView) {
            binding.buttonEdit.visibility = View.GONE
            binding.buttonDelete.visibility = View.GONE
        }
        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonEdit.setOnClickListener {
            startActivity(Intent(this, EditStudentActivity::class.java)
                .putExtra(EXTRA_STUDENT_ID, studentId))
        }
        binding.buttonDelete.setOnClickListener { confirmDelete() }
        binding.buttonApprove.setOnClickListener { confirmApprove() }
        binding.buttonReject.setOnClickListener { rejectApplication() }
        if (intent.getBooleanExtra(EXTRA_CREATED, false)) {
            Toast.makeText(this, R.string.registration_success, Toast.LENGTH_SHORT).show()
        }
        if (intent.getBooleanExtra(EXTRA_UPDATED, false)) {
            Toast.makeText(this, R.string.update_success, Toast.LENGTH_SHORT).show()
        }
        loadStudent()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized && studentId.isNotBlank()) loadStudent()
    }

    private fun loadStudent() {
        lifecycleScope.launch {
            try {
                val student = StudentRepository.getStudent(studentId)
                if (student == null || (studentView && student.status != ApplicationStatus.APPROVED)) {
                    finish()
                    return@launch
                }
                showStudent(student)
            } catch (error: Exception) {
                Toast.makeText(this@StudentDetailsActivity, error.message ?: "Unable to load student details.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showStudent(student: Student) {
        val initials = student.fullName.trim().split(Regex("\\s+"))
            .take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("")
        binding.textInitials.text = initials.uppercase()
        binding.textName.text = student.fullName
        binding.textRoll.text = student.rollNumber
        binding.textGender.text = student.gender
        binding.textDateOfBirth.text = student.dateOfBirth
        binding.textPhone.text = student.phoneNumber
        binding.textDepartment.text = student.department
        binding.textSemester.text = getString(R.string.semester_value, student.semester)
        binding.textAdmissionDate.text = student.admissionDate
        binding.textEmail.text = student.email
        binding.textAddress.text = student.address
        binding.textStatus.text = "Application Status: ${student.status}"
        binding.textRejectionReason.text =
            if (student.status == ApplicationStatus.REJECTED)
                "Reason: ${student.rejectionReason.ifBlank { "Not provided" }}" else ""
        val reviewVisible = !studentView && student.status == ApplicationStatus.PENDING
        binding.buttonApprove.visibility = if (reviewVisible) View.VISIBLE else View.GONE
        binding.buttonReject.visibility = if (reviewVisible) View.VISIBLE else View.GONE
    }

    private fun confirmApprove() {
        AlertDialog.Builder(this)
            .setTitle("Approve Application")
            .setMessage("Approve this student application?")
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton("Approve") { _, _ ->
                lifecycleScope.launch {
                    try {
                        AdminRepository.reviewStudent(studentId, ApplicationStatus.APPROVED)
                        Toast.makeText(this@StudentDetailsActivity, "Application approved", Toast.LENGTH_SHORT).show()
                        loadStudent()
                    } catch (error: Exception) {
                        Toast.makeText(this@StudentDetailsActivity, error.message ?: "Unable to approve the application.", Toast.LENGTH_LONG).show()
                    }
                }
            }.show()
    }

    private fun rejectApplication() {
        val input = com.google.android.material.textfield.TextInputEditText(this)
        input.hint = "Rejection reason"
        val container = android.widget.FrameLayout(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        container.setPadding(pad, pad / 2, pad, 0)
        container.addView(input)
        AlertDialog.Builder(this)
            .setTitle("Reject Application")
            .setView(container)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton("Confirm Rejection", null)
            .create().apply {
                setOnShowListener {
                    getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val reason = input.text?.toString()?.trim().orEmpty()
                        if (reason.isEmpty()) {
                            input.error = "Rejection reason is required"
                            return@setOnClickListener
                        }
                        lifecycleScope.launch {
                            try {
                                AdminRepository.reviewStudent(studentId, ApplicationStatus.REJECTED, reason)
                                Toast.makeText(this@StudentDetailsActivity, "Application rejected", Toast.LENGTH_SHORT).show()
                                dismiss()
                                loadStudent()
                            } catch (error: Exception) {
                                Toast.makeText(this@StudentDetailsActivity, error.message ?: "Unable to reject the application.", Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
                show()
            }
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_student_title)
            .setMessage(R.string.delete_student_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                lifecycleScope.launch {
                    try {
                        val student = StudentRepository.getStudent(studentId)
                            ?: error("The student record no longer exists.")
                        AuthenticationRepository.deleteAccount(student.userId)
                        startActivity(Intent(this@StudentDetailsActivity, StudentListActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        finish()
                    } catch (error: Exception) {
                        Toast.makeText(this@StudentDetailsActivity, error.message ?: "Unable to delete the student account.", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .show()
    }

    companion object {
        const val EXTRA_STUDENT_ID = "com.example.studenthub.STUDENT_ID"
        const val EXTRA_CREATED = "com.example.studenthub.CREATED"
        const val EXTRA_UPDATED = "com.example.studenthub.UPDATED"
    }
}
