package com.example.studenthub.activities

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.R
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.databinding.ActivityRegisterStudentBinding
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.models.Student
import com.example.studenthub.utils.SessionManager
import com.example.studenthub.utils.ValidationUtils
import kotlinx.coroutines.launch
import java.text.ParseException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

open class RegisterStudentActivity : AppCompatActivity() {
    protected lateinit var binding: ActivityRegisterStudentBinding
    protected var editingStudentId: String = ""
    private var isSubmitting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (this is EditStudentActivity) {
            val editBinding = com.example.studenthub.databinding.ActivityEditStudentBinding.inflate(layoutInflater)
            binding = editBinding.formContent
            setContentView(editBinding.root)
        } else {
            binding = ActivityRegisterStudentBinding.inflate(layoutInflater)
            setContentView(binding.root)
        }
        setupForm()
        binding.buttonSubmitStudent.setOnClickListener { saveStudent() }
        binding.buttonClearForm.setOnClickListener { clearForm() }
        binding.buttonBack.setOnClickListener { finish() }
    }

    protected fun setupForm() {
        binding.spinnerDepartment.adapter = ArrayAdapter.createFromResource(
            this, R.array.departments, android.R.layout.simple_spinner_dropdown_item
        )
        binding.spinnerSemester.adapter = ArrayAdapter.createFromResource(
            this, R.array.semesters, android.R.layout.simple_spinner_dropdown_item
        )
        binding.spinnerGender.adapter = ArrayAdapter.createFromResource(
            this, R.array.gender_options, android.R.layout.simple_spinner_dropdown_item
        )
        binding.inputDateOfBirth.setOnClickListener { showDatePicker() }

        if (this is EditStudentActivity) {
            binding.layoutPassword.hint = getString(R.string.password_optional)
            binding.layoutConfirmPassword.hint = getString(R.string.confirm_password_optional)
        }
    }

    protected fun validateForm(): Boolean {
        var valid = true
        fun required(field: android.widget.EditText): String {
            val value = field.text?.toString()?.trim().orEmpty()
            if (value.isBlank()) {
                field.error = getString(R.string.required_field)
                valid = false
            } else field.error = null
            return value
        }

        val name = required(binding.inputFullName)
        val roll = required(binding.inputRollNumber)
        val email = required(binding.inputEmail)
        val username = required(binding.inputUsername)
        required(binding.inputProgram)
        val password = binding.inputPassword.text?.toString().orEmpty()
        val confirmation = binding.inputConfirmPassword.text?.toString().orEmpty()
        val editing = this is EditStudentActivity

        if (!editing) {
            if (password.isBlank()) {
                binding.inputPassword.error = getString(R.string.required_field)
                valid = false
            } else if (password.length < 6) {
                binding.inputPassword.error = "Password must be at least 6 characters"
                valid = false
            }
            if (confirmation.isBlank() || confirmation != password) {
                binding.inputConfirmPassword.error =
                    if (confirmation.isBlank()) getString(R.string.required_field) else "Passwords do not match"
                valid = false
            } else binding.inputConfirmPassword.error = null
        } else if (password.isNotBlank() && password.length < 6) {
            binding.inputPassword.error = "Password must be at least 6 characters"
            valid = false
        }

        if (name.length !in 2..150) {
            binding.inputFullName.error = getString(R.string.invalid_name)
            valid = false
        }
        if (roll.isNotBlank() && !ValidationUtils.validRollNumber(roll)) {
            binding.inputRollNumber.error = getString(R.string.invalid_roll)
            valid = false
        }
        if (email.isNotBlank() && !ValidationUtils.validEmail(email)) {
            binding.inputEmail.error = getString(R.string.invalid_email)
            valid = false
        }
        val phone = binding.inputPhoneNumber.text?.toString()?.trim().orEmpty()
        if (phone.isNotBlank() && !ValidationUtils.validPhone(phone)) {
            binding.inputPhoneNumber.error = getString(R.string.invalid_phone)
            valid = false
        } else binding.inputPhoneNumber.error = null
        val dateOfBirth = binding.inputDateOfBirth.text?.toString()?.trim().orEmpty()
        if (dateOfBirth.isNotBlank() && !validBirthDate(dateOfBirth)) {
            binding.inputDateOfBirth.error = getString(R.string.invalid_birth_date)
            valid = false
        } else binding.inputDateOfBirth.error = null
        if (username.length < 3) {
            binding.inputUsername.error = "Username must be at least 3 characters"
            valid = false
        }
        if (selectedDepartment() == null) {
            binding.textDepartmentError.text = getString(R.string.select_department)
            valid = false
        } else binding.textDepartmentError.text = ""
        if (selectedSemester() == null) {
            binding.textSemesterError.text = getString(R.string.select_semester)
            valid = false
        } else binding.textSemesterError.text = ""
        return valid
    }

    protected fun formStudent(original: Student? = null): Student {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val dateOfBirth = binding.inputDateOfBirth.text?.toString()?.trim()?.takeIf(String::isNotBlank)
        val semester = requireNotNull(selectedSemester()) {
            "Select a valid semester before saving."
        }
        val gender = if (binding.spinnerGender.selectedItemPosition == 0) {
            ""
        } else {
            binding.spinnerGender.selectedItem?.toString().orEmpty()
        }
        return Student(
            id = original?.id.orEmpty(),
            userId = original?.userId ?: SessionManager.currentUserId,
            fullName = binding.inputFullName.text?.toString()?.trim().orEmpty(),
            gender = gender,
            dateOfBirth = dateOfBirth,
            phoneNumber = binding.inputPhoneNumber.text?.toString()?.trim().orEmpty(),
            rollNumber = binding.inputRollNumber.text?.toString()?.trim().orEmpty(),
            department = requireNotNull(selectedDepartment()) {
                "Select a valid department before saving."
            },
            semester = semester,
            admissionDate = original?.admissionDate ?: date,
            email = binding.inputEmail.text?.toString()?.trim().orEmpty(),
            address = binding.inputAddress.text?.toString()?.trim().orEmpty(),
            program = binding.inputProgram.text?.toString()?.trim().orEmpty(),
            username = binding.inputUsername.text?.toString()?.trim().orEmpty(),
            status = original?.status ?: ApplicationStatus.PENDING,
            registrationDate = original?.registrationDate ?: date,
            rejectionReason = original?.rejectionReason.orEmpty()
        )
    }

    protected fun populate(student: Student) {
        binding.inputFullName.setText(student.fullName)
        binding.inputRollNumber.setText(student.rollNumber)
        binding.spinnerDepartment.setSelection(
            resources.getStringArray(R.array.departments).indexOf(student.department).coerceAtLeast(0)
        )
        binding.inputPhoneNumber.setText(student.phoneNumber)
        binding.inputDateOfBirth.setText(student.dateOfBirth.orEmpty())
        binding.inputAddress.setText(student.address)
        binding.inputProgram.setText(student.program)
        binding.spinnerSemester.setSelection(
            student.semester.takeIf { it in 1..8 } ?: 0
        )
        val genderOptions = resources.getStringArray(R.array.gender_options).toMutableList()
        if (student.gender.isNotBlank() && student.gender !in genderOptions) {
            genderOptions.add(student.gender)
            binding.spinnerGender.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                genderOptions
            )
        }
        binding.spinnerGender.setSelection(genderOptions.indexOf(student.gender).coerceAtLeast(0))
        binding.inputEmail.setText(student.email)
        binding.inputUsername.setText(student.username)
        binding.inputPassword.text?.clear()
        binding.inputConfirmPassword.text?.clear()
    }

    private fun selectedDepartment(): String? {
        val departments = resources.getStringArray(R.array.departments)
        val position = binding.spinnerDepartment.selectedItemPosition
        if (position !in 1 until departments.size) return null
        val selected = binding.spinnerDepartment.selectedItem?.toString()
        return selected?.takeIf { it == departments[position] }
    }

    private fun selectedSemester(): Int? {
        val semesters = resources.getStringArray(R.array.semesters)
        val position = binding.spinnerSemester.selectedItemPosition
        if (position !in 1 until semesters.size) return null
        val selected = binding.spinnerSemester.selectedItem?.toString()
        return position.takeIf { selected == semesters[position] && it in 1..8 }
    }

    private fun saveStudent() {
        if (isSubmitting || !validateForm()) return
        isSubmitting = true
        binding.buttonSubmitStudent.isEnabled = false
        binding.buttonSubmitStudent.text = getString(R.string.submitting_application)
        lifecycleScope.launch {
            try {
                val student = formStudent()
                val hasSession = AuthenticationRepository.registerStudent(
                    fullName = student.fullName,
                    email = student.email,
                    phone = student.phoneNumber,
                    studentId = student.rollNumber,
                    department = student.department,
                    semester = student.semester,
                    gender = student.gender,
                    dateOfBirth = student.dateOfBirth,
                    address = student.address,
                    program = student.program,
                    username = student.username,
                    password = binding.inputPassword.text?.toString().orEmpty()
                )
                if (hasSession) {
                    Toast.makeText(this@RegisterStudentActivity, "Admin approval required. Your application is Pending.", Toast.LENGTH_LONG).show()
                    startActivity(Intent(this@RegisterStudentActivity, PendingActivity::class.java)
                        .putExtra("STUDENT_ID", SessionManager.currentStudentId)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                } else {
                    startActivity(Intent(this@RegisterStudentActivity, LoginActivity::class.java)
                        .putExtra("LOGIN_MESSAGE", "Confirm your email to sign in. Admin approval is required after registration.")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
                }
                finish()
            } catch (error: Exception) {
                Toast.makeText(
                    this@RegisterStudentActivity,
                    error.message ?: "Unable to complete registration.",
                    Toast.LENGTH_LONG
                ).show()
                isSubmitting = false
                binding.buttonSubmitStudent.isEnabled = true
                binding.buttonSubmitStudent.text = getString(R.string.submit_application)
            }
        }
    }

    private fun showDatePicker() {
        val calendar = Calendar.getInstance()
        val currentDate = binding.inputDateOfBirth.text?.toString()?.trim().orEmpty()
        if (currentDate.isNotBlank()) {
            val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            try {
                parser.parse(currentDate)?.let(calendar::setTime)
            } catch (_: ParseException) {
                binding.inputDateOfBirth.error = getString(R.string.invalid_birth_date)
            }
        }
        DatePickerDialog(
            this,
            { _, year, month, dayOfMonth ->
                binding.inputDateOfBirth.setText(
                    String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                )
                binding.inputDateOfBirth.error = null
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).apply {
            datePicker.maxDate = System.currentTimeMillis()
        }.show()
    }

    private fun validBirthDate(value: String): Boolean {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val birthDate = try {
            parser.parse(value)
        } catch (_: ParseException) {
            return false
        } ?: return false
        if (parser.format(birthDate) != value) return false
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.time
        return !birthDate.after(today)
    }

    private fun clearForm() {
        listOf(
            binding.inputFullName, binding.inputRollNumber, binding.inputEmail,
            binding.inputPhoneNumber, binding.inputDateOfBirth, binding.inputAddress,
            binding.inputProgram, binding.inputUsername, binding.inputPassword, binding.inputConfirmPassword
        ).forEach { it.text?.clear(); it.error = null }
        binding.spinnerDepartment.setSelection(0)
        binding.spinnerSemester.setSelection(0)
        binding.spinnerGender.setSelection(0)
        binding.textDepartmentError.text = ""
        binding.textSemesterError.text = ""
    }
}
