package com.example.studenthub.data

import com.example.studenthub.data.models.ProfileRecord
import com.example.studenthub.data.models.ProfileUpdate
import com.example.studenthub.data.models.ProfileSnapshot
import io.github.jan.supabase.postgrest.from

object ProfileRepository {
    private val client get() = SupabaseClientProvider.client

    suspend fun get(userId: String): ProfileRecord? =
        client.from("profiles").select {
            filter { eq("id", userId) }
        }.decodeList<ProfileRecord>().firstOrNull()

    suspend fun update(userId: String, fullName: String, phone: String?) {
        val updated = client.from("profiles").update(
            ProfileUpdate(fullName = fullName, phone = phone?.ifBlank { null })
        ) {
            select()
            filter { eq("id", userId) }
        }.decodeList<ProfileRecord>()
        check(updated.isNotEmpty()) { "The profile could not be updated for this account." }
    }

    suspend fun restore(userId: String, snapshot: ProfileSnapshot) {
        update(userId, snapshot.fullName, snapshot.phone)
    }
}
