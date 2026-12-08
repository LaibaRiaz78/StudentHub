package com.example.studenthub.activities

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.studenthub.R
import com.example.studenthub.adapters.StudentAdapter
import com.example.studenthub.databinding.ActivityStudentListBinding
import com.example.studenthub.models.Student
import com.example.studenthub.data.AdminRepository
import com.example.studenthub.models.ApplicationStatus
import com.example.studenthub.utils.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class StudentListActivity : AppCompatActivity() {
    private lateinit var binding: ActivityStudentListBinding
    private lateinit var adapter: StudentAdapter
    private var alphabetical = false
    private var students = emptyList<Student>()
    private var loadStudentsJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!SessionManager.isAdmin()) { finish(); return }
        binding = ActivityStudentListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        adapter = StudentAdapter(::openDetails)
        binding.recyclerStudents.layoutManager = LinearLayoutManager(this)
        binding.recyclerStudents.addItemDecoration(object : RecyclerView.ItemDecoration() {
            override fun getItemOffsets(
                outRect: android.graphics.Rect,
                view: android.view.View,
                parent: RecyclerView,
                state: RecyclerView.State
            ) {
                val spacing = (12 * resources.displayMetrics.density).toInt()
                outRect.bottom = spacing
            }
        })
        binding.recyclerStudents.adapter = adapter
        binding.spinnerDepartmentFilter.adapter = ArrayAdapter.createFromResource(
            this, R.array.department_filters, android.R.layout.simple_spinner_dropdown_item
        )
        binding.spinnerDepartmentFilter.onItemSelectedListener = SimpleItemSelectedListener { renderList() }
        binding.spinnerStatusFilter.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            listOf("All Statuses", "PENDING", "APPROVED", "REJECTED")
        )
        binding.spinnerStatusFilter.onItemSelectedListener = SimpleItemSelectedListener { renderList() }
        val statusFilter = intent.getStringExtra("STATUS_FILTER")
        if (statusFilter != null) {
            val index = listOf("All Statuses", "PENDING", "APPROVED", "REJECTED").indexOf(statusFilter)
            if (index >= 0) binding.spinnerStatusFilter.setSelection(index)
        }
        binding.buttonSort.setOnClickListener {
            alphabetical = !alphabetical
            binding.buttonSort.text = if (alphabetical) getString(R.string.sort_a_z) else getString(R.string.sort_recent)
            renderList()
        }
        binding.inputSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = renderList()
            override fun afterTextChanged(s: Editable?) = Unit
        })
        binding.buttonBack.setOnClickListener { finish() }
        binding.buttonAddStudent.visibility = android.view.View.GONE
        binding.bottomNavigation.navHome.setOnClickListener { finish() }
        binding.bottomNavigation.navStudents.setOnClickListener { }
        binding.bottomNavigation.navRegister.setOnClickListener {
            binding.spinnerStatusFilter.setSelection(1)
        }
        binding.bottomNavigation.navStudents.setTextColor(getColor(R.color.teal))
        binding.bottomNavigation.navHome.setTextColor(getColor(R.color.text_secondary))
        binding.bottomNavigation.navRegister.setTextColor(getColor(R.color.text_secondary))
        binding.bottomNavigation.navStudents.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.teal)))
        binding.bottomNavigation.navHome.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.text_secondary)))
        binding.bottomNavigation.navRegister.setCompoundDrawableTintList(android.content.res.ColorStateList.valueOf(getColor(R.color.text_secondary)))
        renderList()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) loadStudents()
    }

    private fun loadStudents() {
        loadStudentsJob?.cancel()
        loadStudentsJob = lifecycleScope.launch {
            try {
                students = AdminRepository.listStudents()
                renderList()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Toast.makeText(this@StudentListActivity, error.message ?: "Unable to load students.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun renderList() {
        if (!::adapter.isInitialized) return
        val query = binding.inputSearch.text?.toString()?.trim().orEmpty()
        val selected = binding.spinnerDepartmentFilter.selectedItem?.toString().orEmpty()
        val status = binding.spinnerStatusFilter.selectedItem?.toString().orEmpty()
        val filtered = students
            .filter { selected == getString(R.string.all_departments) || it.department == selected }
            .filter { status == "All Statuses" || it.status.name == status }
            .filter { it.fullName.contains(query, true) || it.rollNumber.contains(query, true) }
            .let { if (alphabetical) it.sortedBy(Student::fullName) else it }
        adapter.submitList(filtered)
        binding.textEmptyState.visibility = if (filtered.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
    }

    private fun openDetails(student: Student) {
        startActivity(Intent(this, StudentDetailsActivity::class.java)
            .putExtra(StudentDetailsActivity.EXTRA_STUDENT_ID, student.id))
    }

}
