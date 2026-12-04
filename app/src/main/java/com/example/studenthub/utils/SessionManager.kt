package com.example.studenthub.utils

import com.example.studenthub.models.UserRole

object SessionManager {
    var currentRole: UserRole? = null
        private set
    var currentUserId: String = ""
        private set
    var currentStudentId: String = ""
        private set

    fun startStudent(userId: String, studentId: String) {
        currentRole = UserRole.STUDENT
        currentUserId = userId
        currentStudentId = studentId
    }

    fun startAdmin(userId: String) {
        currentRole = UserRole.ADMIN
        currentUserId = userId
        currentStudentId = ""
    }

    fun clear() {
        currentRole = null
        currentUserId = ""
        currentStudentId = ""
    }

    fun isAdmin(): Boolean = currentRole == UserRole.ADMIN
    fun isStudent(): Boolean = currentRole == UserRole.STUDENT
}
