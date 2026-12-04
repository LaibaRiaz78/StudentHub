package com.example.studenthub.data

import com.example.studenthub.data.models.NotificationReadUpdate
import com.example.studenthub.data.models.NotificationRecord
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.datetime.Clock

object NotificationRepository {
    private val client get() = SupabaseClientProvider.client

    suspend fun listForCurrentUser(): List<NotificationRecord> {
        val userId = client.auth.currentSessionOrNull()?.user?.id
            ?: error("Sign in to view notifications.")
        val notifications = mutableListOf<NotificationRecord>()
        var offset = 0L
        while (true) {
            val page = client.from("user_notifications").select {
                filter { eq("user_id", userId) }
                order("created_at", Order.DESCENDING)
                range(offset..(offset + PAGE_SIZE - 1))
            }.decodeList<NotificationRecord>()
            notifications.addAll(page)
            if (page.size.toLong() < PAGE_SIZE) break
            offset += PAGE_SIZE
        }
        return notifications.sortedByDescending(NotificationRecord::createdAt)
    }

    suspend fun markRead(notificationId: String) {
        val userId = client.auth.currentSessionOrNull()?.user?.id
            ?: error("Sign in to update notifications.")
        client.from("user_notifications").update(
            NotificationReadUpdate(Clock.System.now().toString())
        ) {
            filter {
                eq("id", notificationId)
                eq("user_id", userId)
            }
        }
    }

    suspend fun markAllRead() {
        val userId = client.auth.currentSessionOrNull()?.user?.id
            ?: error("Sign in to update notifications.")
        client.from("user_notifications").update(
            NotificationReadUpdate(Clock.System.now().toString())
        ) {
            filter { eq("user_id", userId) }
        }
    }

    private const val PAGE_SIZE = 1000L
}
