package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.R
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.data.ProfileRepository
import com.example.studenthub.data.StudentRepository
import com.example.studenthub.data.models.StudentEditSnapshot
import com.example.studenthub.models.Student
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class EditStudentActivity : RegisterStudentActivity() {
    private var originalStudent: Student? = null
    private var originalSnapshot: StudentEditSnapshot? = null
    private var isUpdating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val studentId = intent.getStringExtra(StudentDetailsActivity.EXTRA_STUDENT_ID).orEmpty()
        if (studentId.isBlank()) {
            finish()
            return
        }
        editingStudentId = studentId
        binding.textFormTitle.text = getString(R.string.edit_student)
        binding.buttonSubmitStudent.text = getString(R.string.save_changes)
        binding.buttonClearForm.text = getString(R.string.cancel)
        binding.buttonClearForm.setOnClickListener { finish() }
        binding.buttonSubmitStudent.setOnClickListener { saveChanges() }
        if (SessionManager.isAdmin()) {
            binding.inputEmail.isEnabled = false
            binding.inputPassword.isEnabled = false
            binding.inputConfirmPassword.isEnabled = false
        }

        lifecycleScope.launch {
            try {
                val snapshot = StudentRepository.getStudentEditSnapshot(studentId)
                if (snapshot == null) {
                    finish()
                    return@launch
                }
                originalSnapshot = snapshot
                originalStudent = snapshot.student
                populate(snapshot.student)
            } catch (error: Exception) {
                Toast.makeText(
                    this@EditStudentActivity,
                    error.message ?: "Unable to load the student profile.",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
        }
    }

    private fun saveChanges() {
        val original = originalStudent ?: return
        val snapshot = originalSnapshot ?: return
        if (isUpdating || !validateForm()) return
        val newPassword = binding.inputPassword.text?.toString().orEmpty()
        val confirmation = binding.inputConfirmPassword.text?.toString().orEmpty()
        if (SessionManager.isAdmin() && newPassword.isNotBlank()) {
            binding.inputPassword.error = "Administrators cannot change a student's password here."
            return
        }
        if (newPassword.isNotBlank() && newPassword != confirmation) {
            binding.inputConfirmPassword.error = "Passwords do not match"
            return
        }

        isUpdating = true
        binding.buttonSubmitStudent.isEnabled = false
        lifecycleScope.launch {
            var databaseUpdated = false
            var profileUpdated = false
            var studentUpdated = false
            var passwordChanged = false
            try {
                val updated = formStudent(original)
                val changedEmail = updated.email != original.email
                if (changedEmail && SessionManager.isAdmin()) {
                    error("Administrators cannot change a student's authentication email.")
                }

                try {
                    ProfileRepository.update(updated.userId, updated.fullName, updated.phoneNumber)
                    profileUpdated = true
                    databaseUpdated = true
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    throw IllegalStateException("profiles update failed: ${error.message ?: "Unknown error"}", error)
                }

                try {
                    StudentRepository.update(updated)
                    studentUpdated = true
                } catch (cancellation: CancellationException) {
                    throw cancellation
                } catch (error: Exception) {
                    val compensationMessage = compensateDatabaseUpdate(
                        snapshot,
                        compensateProfile = true,
                        compensateStudent = false
                    )
                    profileUpdated = false
                    databaseUpdated = false
                    val rollbackDetails = if (compensationMessage == null) {
                        "profiles was restored to its original values."
                    } else {
                        "profiles rollback failed: $compensationMessage"
                    }
                    throw IllegalStateException(
                        "student_details update failed: ${error.message ?: "Unknown error"} $rollbackDetails",
                        error
                    )
                }

                if (newPassword.isNotBlank()) {
                    try {
                        AuthenticationRepository.updatePassword(newPassword)
                        passwordChanged = true
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (error: Exception) {
                        val compensationMessage = compensateDatabaseUpdate(
                            snapshot,
                            compensateProfile = profileUpdated,
                            compensateStudent = studentUpdated
                        )
                        profileUpdated = false
                        studentUpdated = false
                        databaseUpdated = false
                        val details = compensationMessage?.let {
                            " Password was not changed. Database rollback failed: $it"
                        } ?: " Password was not changed. profiles and student_details were restored."
                        throw IllegalStateException(
                            (error.message ?: "Unable to update the password.") + details
                        )
                    }
                }

                if (changedEmail) {
                    try {
                        val emailResult = AuthenticationRepository.updateEmail(updated.email)
                        val emailMessage = if (emailResult.confirmationSent) {
                            val pending = emailResult.pendingEmail ?: updated.email
                            "Confirmation is pending for $pending. The Auth email is not active yet; profiles.email remains unchanged until the confirmation workflow updates it."
                        } else {
                            "The Auth email update request completed. profiles.email remains separate and was not changed."
                        }
                        Toast.makeText(
                            this@EditStudentActivity,
                            buildPartialSuccessMessage(
                                profileSucceeded = true,
                                studentSucceeded = true,
                                passwordSucceeded = passwordChanged,
                                emailOutcome = emailMessage
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (error: Exception) {
                        Toast.makeText(
                            this@EditStudentActivity,
                            buildPartialSuccessMessage(
                                profileSucceeded = true,
                                studentSucceeded = true,
                                passwordSucceeded = passwordChanged,
                                emailOutcome = "Email update failed: ${error.message ?: "Please try again."}"
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                        navigateAfterUpdate(original)
                        return@launch
                    }
                }

                if (changedEmail) {
                    // Email outcome is reported above after inspecting Supabase's response.
                } else if (passwordChanged) {
                    Toast.makeText(
                        this@EditStudentActivity,
                        buildPartialSuccessMessage(
                            profileSucceeded = true,
                            studentSucceeded = true,
                            passwordSucceeded = true,
                            emailOutcome = "No email change requested."
                        ),
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        this@EditStudentActivity,
                        "profiles and student_details updated.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                navigateAfterUpdate(original)
            } catch (cancellation: CancellationException) {
                if (databaseUpdated) {
                    val compensationMessage = withContext(NonCancellable) {
                        compensateDatabaseUpdate(
                            snapshot,
                            compensateProfile = profileUpdated,
                            compensateStudent = studentUpdated
                        )
                    }
                    val rollbackDetails = if (compensationMessage == null) {
                        "Database changes were restored."
                    } else {
                        "Database rollback failed: $compensationMessage"
                    }
                    Toast.makeText(
                        this@EditStudentActivity,
                        "Update cancelled. $rollbackDetails",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(
                        this@EditStudentActivity,
                        "Update cancelled.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                isUpdating = false
                binding.buttonSubmitStudent.isEnabled = true
                throw cancellation
            } catch (error: Exception) {
                val compensationMessage = if (databaseUpdated && !studentUpdated) {
                    compensateDatabaseUpdate(
                        snapshot,
                        compensateProfile = profileUpdated,
                        compensateStudent = studentUpdated
                    )
                } else null
                Toast.makeText(
                    this@EditStudentActivity,
                    if (compensationMessage != null) {
                        "${error.message ?: "Unable to update the profile."} Rollback also failed: $compensationMessage"
                    } else {
                        error.message ?: "Unable to update the student profile."
                    },
                    Toast.LENGTH_LONG
                ).show()
                isUpdating = false
                binding.buttonSubmitStudent.isEnabled = true
            }
        }
    }

    private suspend fun compensateDatabaseUpdate(
        snapshot: StudentEditSnapshot,
        compensateProfile: Boolean,
        compensateStudent: Boolean
    ): String? {
        val failures = mutableListOf<String>()
        if (compensateStudent) {
            try {
                StudentRepository.restore(snapshot.details, snapshot.student.id)
            } catch (error: Exception) {
                failures.add(error.message ?: "Unable to restore student details.")
            }
        }
        if (compensateProfile) {
            try {
                ProfileRepository.restore(snapshot.student.userId, snapshot.profile)
            } catch (error: Exception) {
                failures.add(error.message ?: "Unable to restore profile details.")
            }
        }
        return failures.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    private fun buildPartialSuccessMessage(
        profileSucceeded: Boolean,
        studentSucceeded: Boolean,
        passwordSucceeded: Boolean,
        emailOutcome: String
    ): String = "profiles: ${if (profileSucceeded) "updated" else "not updated"}; " +
        "student_details: ${if (studentSucceeded) "updated" else "not updated"}; " +
        "password: ${if (passwordSucceeded) "updated" else "not updated"}; " +
        "email: $emailOutcome"

    private fun navigateAfterUpdate(original: Student) {
        val destination = if (SessionManager.isStudent()) {
            StudentProfileActivity::class.java
        } else {
            StudentDetailsActivity::class.java
        }
        startActivity(Intent(this@EditStudentActivity, destination)
            .putExtra(StudentDetailsActivity.EXTRA_STUDENT_ID, original.id)
            .putExtra(StudentDetailsActivity.EXTRA_UPDATED, true)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP))
        finish()
    }
}
