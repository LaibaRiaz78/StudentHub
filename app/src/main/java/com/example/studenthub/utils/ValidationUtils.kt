package com.example.studenthub.utils

import android.util.Patterns

object ValidationUtils {
    fun validEmail(value: String): Boolean = Patterns.EMAIL_ADDRESS.matcher(value.trim()).matches()

    fun validPhone(value: String): Boolean =
        value.count { it.isDigit() } in 7..15 && value.all { it.isDigit() || it in "+- ()" }

    fun validRollNumber(value: String): Boolean =
        value.trim().matches(Regex("[A-Za-z0-9][A-Za-z0-9-]{2,19}"))
}
