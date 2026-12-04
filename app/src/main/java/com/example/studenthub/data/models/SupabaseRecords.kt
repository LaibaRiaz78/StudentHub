package com.example.studenthub.data.models

import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.models.Student
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProfileRecord(
    val id: String,
    @SerialName("full_name")
    val fullName: String,
    val email: String,
    val phone: String? = null
)

@Serializable
data class StudentRecord(
    val id: String,
    @SerialName("user_id")
    val userId: String,
    @SerialName("student_id")
    val studentId: String,
    val department: String,
    val semester: Int,
    @SerialName("registration_date")
    val registrationDate: String,
    @SerialName("approval_status")
    val approvalStatus: String,
    @SerialName("rejection_reason")
    val rejectionReason: String? = null,
    val gender: String? = null,
    @SerialName("date_of_birth")
    val dateOfBirth: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val program: String? = null,
    val username: String? = null
) {
    fun toStudent(profile: ProfileRecord?) = Student(
        id = id,
        userId = userId,
        fullName = profile?.fullName.orEmpty(),
        gender = gender.orEmpty(),
        dateOfBirth = dateOfBirth,
        phoneNumber = phone ?: profile?.phone.orEmpty(),
        rollNumber = studentId,
        department = department,
        semester = semester,
        admissionDate = registrationDate,
        email = profile?.email.orEmpty(),
        address = address.orEmpty(),
        program = program ?: "Bachelor",
        username = username.orEmpty(),
        status = ApplicationStatus.valueOf(approvalStatus.uppercase()),
        registrationDate = registrationDate,
        rejectionReason = rejectionReason.orEmpty()
    )
}

@Serializable
data class ProfileUpdate(
    @SerialName("full_name")
    val fullName: String,
    val phone: String?
)

data class ProfileSnapshot(
    val fullName: String,
    val email: String,
    val phone: String?
)

data class StudentDetailsSnapshot(
    val studentId: String,
    val department: String,
    val semester: Int,
    val gender: String?,
    val dateOfBirth: String?,
    val phone: String?,
    val address: String?,
    val program: String?,
    val username: String?
)

data class StudentEditSnapshot(
    val student: Student,
    val profile: ProfileSnapshot,
    val details: StudentDetailsSnapshot
)

@Serializable
@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
data class StudentUpdate(
    @SerialName("student_id")
    val studentId: String,
    val department: String,
    val semester: Int,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val gender: String?,
    @SerialName("date_of_birth")
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val dateOfBirth: String?,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val phone: String?,
    @EncodeDefault(EncodeDefault.Mode.ALWAYS)
    val address: String?,
    val program: String,
    val username: String
)

@Serializable
data class ReviewStudentRequest(
    val studentId: String,
    val status: String,
    val rejectionReason: String? = null
)

@Serializable
data class DeleteAccountRequest(
    val userId: String? = null
)

@Serializable
data class NotificationRecord(
    val id: String,
    @SerialName("user_id")
    val userId: String,
    val title: String,
    val message: String,
    @SerialName("read_at")
    val readAt: String? = null,
    @SerialName("created_at")
    val createdAt: String
) {
    val isRead: Boolean get() = readAt != null
}

@Serializable
data class NotificationReadUpdate(
    @SerialName("read_at")
    val readAt: String
)
