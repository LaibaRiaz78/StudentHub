package com.example.studenthub.models

enum class ApplicationStatus { PENDING, APPROVED, REJECTED }

enum class UserRole { ADMIN, STUDENT }

data class Student(
    val id: String,
    val fullName: String,
    val gender: String = "",
    val dateOfBirth: String? = null,
    val phoneNumber: String = "",
    val rollNumber: String,
    val department: String,
    val semester: Int,
    val admissionDate: String,
    val email: String,
    val address: String = "",
    val program: String = "Bachelor",
    val username: String = "",
    val status: ApplicationStatus = ApplicationStatus.PENDING,
    val registrationDate: String = admissionDate,
    val rejectionReason: String = "",
    val userId: String
)
