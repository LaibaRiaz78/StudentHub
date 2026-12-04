package com.example.studenthub.data

import com.example.studenthub.data.models.ProfileRecord
import com.example.studenthub.data.models.ReviewStudentRequest
import com.example.studenthub.data.models.StudentRecord
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.models.Student
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class AdminRecord(
    @SerialName("user_id")
    val userId: String
)

object AdminRepository {
    private val client get() = SupabaseClientProvider.client

    suspend fun isAdmin(userId: String): Boolean =
        client.from("admin_details").select {
            filter { eq("user_id", userId) }
        }.decodeList<AdminRecord>().isNotEmpty()

    suspend fun listStudents(): List<Student> {
        val students = mutableListOf<StudentRecord>()
        var offset = 0L
        while (true) {
            val page = client.from("student_details").select {
                order("id", Order.ASCENDING)
                range(offset..(offset + PAGE_SIZE - 1))
            }.decodeList<StudentRecord>()
            students.addAll(page)
            if (page.size.toLong() < PAGE_SIZE) break
            offset += PAGE_SIZE
        }

        val profiles = mutableListOf<ProfileRecord>()
        offset = 0L
        while (true) {
            val page = client.from("profiles").select {
                order("id", Order.ASCENDING)
                range(offset..(offset + PAGE_SIZE - 1))
            }.decodeList<ProfileRecord>()
            profiles.addAll(page)
            if (page.size.toLong() < PAGE_SIZE) break
            offset += PAGE_SIZE
        }
        val profilesById = profiles.associateBy(ProfileRecord::id)
        return students.map { it.toStudent(profilesById[it.userId]) }
    }

    suspend fun reviewStudent(
        studentId: String,
        status: ApplicationStatus,
        reason: String = ""
    ) {
        require(status == ApplicationStatus.APPROVED || status == ApplicationStatus.REJECTED) {
            "A review must approve or reject the application."
        }
        require(status != ApplicationStatus.REJECTED || reason.isNotBlank()) {
            "A rejection reason is required."
        }
        client.functions.invoke(
            function = "review-student",
            body = ReviewStudentRequest(
                studentId = studentId,
                status = status.name,
                rejectionReason = reason.takeIf { status == ApplicationStatus.REJECTED }
            )
        )
    }

    private const val PAGE_SIZE = 1000L
}
