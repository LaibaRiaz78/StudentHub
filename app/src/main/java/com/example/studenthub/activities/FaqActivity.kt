package com.example.studenthub.activities

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.studenthub.databinding.ActivityFaqBinding

class FaqActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityFaqBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.buttonBack.setOnClickListener { finish() }
        bindFaq(binding.faqQuestion1, binding.faqAnswer1)
        bindFaq(binding.faqQuestion2, binding.faqAnswer2)
        bindFaq(binding.faqQuestion3, binding.faqAnswer3)
        bindFaq(binding.faqQuestion4, binding.faqAnswer4)
        bindFaq(binding.faqQuestion5, binding.faqAnswer5)
    }

    private fun bindFaq(question: TextView, answer: TextView) {
        question.setOnClickListener {
            answer.visibility = if (answer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
    }
}
