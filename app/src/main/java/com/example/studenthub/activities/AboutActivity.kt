package com.example.studenthub.activities

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.studenthub.databinding.ActivityAboutBinding

class AboutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonBack.setOnClickListener { finish() }
        binding.textAbout.text = """
StudentHub is a university student management application designed to simplify student registration, application management and academic administration through separate Admin and Student experiences.

Purpose
Connect student registration, approval workflows and account management to Supabase.

Main Features
• Student registration and application status
• Admin application review
• Student profiles
• Notifications and reports
• Theme preferences

Roles
Administrators manage student applications and records. Students manage their own profile and application status.

Version
1.0

Backend and Security
StudentHub uses Supabase Authentication and PostgreSQL. Account access is protected by database Row Level Security and administrator-only server functions.
""".trimIndent()
    }
}
