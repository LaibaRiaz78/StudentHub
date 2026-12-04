package com.example.studenthub.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.studenthub.R
import com.example.studenthub.databinding.ItemStudentBinding
import com.example.studenthub.models.Student

class StudentAdapter(
    private val onStudentClick: (Student) -> Unit
) : RecyclerView.Adapter<StudentAdapter.StudentViewHolder>() {
    private val items = mutableListOf<Student>()

    fun submitList(students: List<Student>) {
        items.clear()
        items.addAll(students)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StudentViewHolder {
        val binding = ItemStudentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return StudentViewHolder(binding)
    }

    override fun onBindViewHolder(holder: StudentViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    inner class StudentViewHolder(private val binding: ItemStudentBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(student: Student) {
            val initials = student.fullName.trim().split(Regex("\\s+"))
                .take(2).mapNotNull { it.firstOrNull()?.toString() }.joinToString("")
            binding.textInitials.text = initials.uppercase()
            binding.textName.text = student.fullName
            binding.textRoll.text = student.rollNumber
            binding.textDepartment.text =
                "${student.department} | Semester ${student.semester} | ${student.status}"
            binding.root.contentDescription =
                binding.root.context.getString(R.string.student_card_accessibility, student.fullName, student.rollNumber)
            binding.root.setOnClickListener { onStudentClick(student) }
        }
    }
}
