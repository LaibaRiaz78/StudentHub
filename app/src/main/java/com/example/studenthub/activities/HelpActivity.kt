package com.example.studenthub.activities

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.studenthub.databinding.ActivityHelpBinding

class HelpActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityHelpBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonBack.setOnClickListener { finish() }
        val about = intent.getBooleanExtra("ABOUT", false)
        binding.textHelpTitle.text = if (about) "About StudentHub" else "Help and Support"
        binding.textHelpBody.text = if (about)
            "StudentHub connects to Supabase for authentication and student records.\n\nVersion 1.0"
        else
            "How to register:\nUse Create Student Account, complete the form, and submit. Confirm your email if requested.\n\nHow to log in:\nUse your registered email address and password.\n\nHow approval works:\nNew applications start as Pending. An administrator must approve or reject the application. Approved students can access the student dashboard.\n\nPassword reset:\nUse Forgot password? and follow the instructions sent to your email."
    }
}
