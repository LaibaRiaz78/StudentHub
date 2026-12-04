package com.example.studenthub.activities

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.studenthub.data.NotificationRepository
import com.example.studenthub.data.models.NotificationRecord
import com.example.studenthub.databinding.ActivityNotificationsBinding
import com.example.studenthub.databinding.ItemNotificationBinding
import kotlinx.coroutines.launch

class NotificationsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityNotificationsBinding
    private val adapter = NotificationAdapter(::markRead)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityNotificationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.buttonBack.setOnClickListener { finish() }
        binding.recyclerNotifications.layoutManager = LinearLayoutManager(this)
        binding.recyclerNotifications.adapter = adapter
        binding.buttonMarkAll.setOnClickListener {
            lifecycleScope.launch {
                try {
                    NotificationRepository.markAllRead()
                    loadNotifications()
                } catch (error: Exception) {
                    Toast.makeText(this@NotificationsActivity, error.message ?: "Unable to update notifications.", Toast.LENGTH_LONG).show()
                }
            }
        }
        loadNotifications()
    }

    private fun loadNotifications() {
        lifecycleScope.launch {
            try {
                val items = NotificationRepository.listForCurrentUser()
                adapter.submit(items)
                binding.textEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                binding.recyclerNotifications.visibility = if (items.isEmpty()) View.GONE else View.VISIBLE
            } catch (error: Exception) {
                Toast.makeText(this@NotificationsActivity, error.message ?: "Unable to load notifications.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun markRead(notificationId: String) {
        lifecycleScope.launch {
            try {
                NotificationRepository.markRead(notificationId)
                loadNotifications()
            } catch (error: Exception) {
                Toast.makeText(this@NotificationsActivity, error.message ?: "Unable to update the notification.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private class NotificationAdapter(
        private val onNotificationClick: (String) -> Unit
    ) : RecyclerView.Adapter<NotificationAdapter.Holder>() {
        private val items = mutableListOf<NotificationRecord>()

        fun submit(values: List<NotificationRecord>) {
            items.clear()
            items.addAll(values)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
            Holder(ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

        override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])
        override fun getItemCount() = items.size

        inner class Holder(private val binding: ItemNotificationBinding) :
            RecyclerView.ViewHolder(binding.root) {
            fun bind(item: NotificationRecord) {
                binding.textNotificationTitle.text = item.title
                binding.textNotificationMessage.text = item.message
                binding.root.alpha = if (item.isRead) 0.65f else 1f
                binding.root.setOnClickListener { onNotificationClick(item.id) }
            }
        }
    }
}
