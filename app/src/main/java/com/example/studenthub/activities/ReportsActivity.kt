package com.example.studenthub.activities

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.studenthub.data.AdminRepository
import com.example.studenthub.databinding.ActivityReportsBinding
import com.example.studenthub.models.ApplicationStatus
import kotlinx.coroutines.launch

class ReportsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReportsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonBack.setOnClickListener { finish() }
        lifecycleScope.launch {
            try {
                val students = AdminRepository.listStudents()
                val pending = students.count { it.status == ApplicationStatus.PENDING }
                val approved = students.count { it.status == ApplicationStatus.APPROVED }
                val rejected = students.count { it.status == ApplicationStatus.REJECTED }
                binding.textReportTotals.text =
                    "Total registered: ${students.size}\nPending: $pending\nApproved: $approved\nRejected: $rejected"
                binding.textDepartmentReport.text = "Departments: " +
                    students.groupingBy { it.department }.eachCount().entries.joinToString { "${it.key} ${it.value}" }
                binding.textSemesterReport.text = "Applications by semester: " +
                    students.groupingBy { it.semester }.eachCount().toSortedMap().entries.joinToString { "Semester ${it.key}: ${it.value}" }
                binding.textSummary.text =
                    "Approval summary: $approved approved\nRejection summary: $rejected rejected"
            } catch (error: Exception) {
                Toast.makeText(this@ReportsActivity, error.message ?: "Unable to load reports.", Toast.LENGTH_LONG).show()
            }
        }
    }
}
