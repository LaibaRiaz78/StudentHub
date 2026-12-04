package com.example.studenthub.activities

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.studenthub.databinding.ActivityPrivacyPolicyBinding

class PrivacyPolicyActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityPrivacyPolicyBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonBack.setOnClickListener { finish() }
        binding.textPolicy.text = """
Introduction
This Privacy Policy explains how information is handled by StudentHub when connected to your configured Supabase project.

Information Collected
StudentHub sends names, student IDs, email addresses, phone numbers, departments, semesters, programs, gender, dates of birth, home addresses, usernames and application status to Supabase to provide registration and account features. Optional personal details are only sent when provided.

Purpose of Information
Information is used for student registration, application review, profiles and account management.

Data Usage
Authentication and profile data are processed by the Supabase project configured by the service operator. Supabase Authentication manages passwords; the app does not store or retrieve plaintext passwords.

Data Storage
Student records are stored in the project's Supabase PostgreSQL database. Database Row Level Security restricts access to the user's own records and authorized administrators.

Information Sharing
Information is transmitted to the configured Supabase project. Review that project's privacy, hosting region, retention and access settings before collecting real student information.

User Privacy
Do not enter information unless you are authorized to provide it and have reviewed the Supabase project's privacy and retention configuration.

Account Deletion
Delete Account requests server-side deletion of the student's Supabase Authentication account and associated profile and student records.

Policy Updates
This policy may change as the application is maintained.

Contact Information
Contact the organization operating the StudentHub Supabase project for privacy requests and support.
""".trimIndent()
    }
}
