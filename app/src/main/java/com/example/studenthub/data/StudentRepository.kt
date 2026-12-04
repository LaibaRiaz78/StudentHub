package com.example.studenthub.data

import com.example.studenthub.data.models.StudentRecord
import com.example.studenthub.data.models.StudentUpdate
import com.example.studenthub.data.models.StudentDetailsSnapshot
import com.example.studenthub.data.models.StudentEditSnapshot
import com.example.studenthub.data.models.ProfileSnapshot
import com.example.studenthub.models.Student
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from

object StudentRepository {
    private val client get() = SupabaseClientProvider.client

    suspend fun getCurrentStudent(): Student? {
        val userId = client.auth.currentSessionOrNull()?.user?.id ?: return null
        return getStudentForUser(userId)
    }

    suspend fun getStudentForUser(userId: String): Student? {
        val record = client.from("student_details").select {
            filter { eq("user_id", userId) }
        }.decodeList<StudentRecord>().firstOrNull() ?: return null
        return record.toStudent(ProfileRepository.get(userId))
    }

    suspend fun getStudent(studentId: String): Student? {
        val record = client.from("student_details").select {
            filter { eq("id", studentId) }
        }.decodeList<StudentRecord>().firstOrNull() ?: return null
        return record.toStudent(ProfileRepository.get(record.userId))
    }

    suspend fun getStudentEditSnapshot(studentId: String): StudentEditSnapshot? {
        val record = client.from("student_details").select {
            filter { eq("id", studentId) }
        }.decodeList<StudentRecord>().firstOrNull() ?: return null
        val profile = ProfileRepository.get(record.userId)
        val student = record.toStudent(profile)
        return StudentEditSnapshot(
            student = student,
            profile = ProfileSnapshot(
                fullName = profile?.fullName.orEmpty(),
                email = profile?.email.orEmpty(),
                phone = profile?.phone
            ),
            details = StudentDetailsSnapshot(
                studentId = record.studentId,
                department = record.department,
                semester = record.semester,
                gender = record.gender,
                dateOfBirth = record.dateOfBirth,
                phone = record.phone,
                address = record.address,
                program = record.program,
                username = record.username
            )
        )
    }

    suspend fun update(student: Student) {
        val updated = client.from("student_details").update(
            StudentUpdate(
                studentId = student.rollNumber,
                department = student.department,
                semester = student.semester,
                gender = student.gender.ifBlank { null },
                dateOfBirth = student.dateOfBirth?.takeIf(String::isNotBlank),
                phone = student.phoneNumber.ifBlank { null },
                address = student.address.ifBlank { null },
                program = student.program,
                username = student.username
            )
        ) {
            select()
            filter { eq("id", student.id) }
        }.decodeList<StudentRecord>()
        check(updated.isNotEmpty()) { "The student record could not be updated for this account." }
    }

    suspend fun restore(snapshot: StudentDetailsSnapshot, studentId: String) {
        val updated = client.from("student_details").update(
            StudentUpdate(
                studentId = snapshot.studentId,
                department = snapshot.department,
                semester = snapshot.semester,
                gender = snapshot.gender,
                dateOfBirth = snapshot.dateOfBirth,
                phone = snapshot.phone,
                address = snapshot.address,
                program = snapshot.program ?: "Bachelor",
                username = snapshot.username.orEmpty()
            )
        ) {
            select()
            filter { eq("id", studentId) }
        }.decodeList<StudentRecord>()
        check(updated.isNotEmpty()) { "The student details could not be restored." }
    }
}
