package com.example.smartpark.data.remote

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage

/**
 * Supabase is used ONLY as a Postgres data layer + file storage here (via
 * Postgrest + Storage). We deliberately do NOT install/use the Supabase Auth
 * plugin — user accounts are stored in our own "users" table and checked
 * manually (see AuthRepository), as required by the assignment.
 *
 * Storage is used only for admin-uploaded payment method icons (see
 * PaymentRepository) — everything else in the app is plain Postgrest rows.
 */
object SupabaseClient {

    private const val SUPABASE_URL = "YOUR_SUPABASE_URL"
    private const val SUPABASE_ANON_KEY = "YOUR_SUPABASE_ANON_KEY"

    val client = createSupabaseClient(
        supabaseUrl = SUPABASE_URL,
        supabaseKey = SUPABASE_ANON_KEY
    ) {
        install(Postgrest)
        install(Storage)
        install(Functions) // AI recommendation edge function (Module 1)
    }

    val db get() = client.postgrest
    val storage get() = client.storage
    val functions get() = client.functions
}
