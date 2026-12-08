package com.example.studenthub.activities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.studenthub.data.AuthenticationRepository
import com.example.studenthub.models.ApplicationStatus
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

class SplashSessionViewModel : ViewModel() {
    private val sessionRestoration: Deferred<ApplicationStatus?> by lazy {
        viewModelScope.async { AuthenticationRepository.restoreSession() }
    }

    fun restoreSession(): Deferred<ApplicationStatus?> = sessionRestoration
}
