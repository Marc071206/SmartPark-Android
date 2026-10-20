package com.example.smartpark.data.repository

import com.example.smartpark.data.model.User
import com.example.smartpark.data.remote.SupabaseClient
import io.github.jan.supabase.postgrest.from
import org.mindrot.jbcrypt.BCrypt

/**
 * Module 0 (supporting): manual, table-based authentication.
 * We never use supabase.auth — we query the "users" table ourselves.
 */
class AuthRepository {
    private val table = SupabaseClient.db.from("users")

    suspend fun register(
        username: String,
        password: String,
        email: String,
        fullName: String,
        userType: String
    ): Result<User> = runCatching {
        val existing = table.select {
            filter { eq("username", username) }
        }.decodeList<User>()

        require(existing.isEmpty()) { "Username already exists" }

        val hashed = BCrypt.hashpw(password, BCrypt.gensalt())
        val newUser = User(
            username = username,
            passwordHash = hashed,
            email = email,
            fullName = fullName,
            userType = userType
        )
        table.insert(newUser) { select() }.decodeSingle()
    }

    suspend fun login(username: String, password: String): Result<User> = runCatching {
        val results = table.select {
            filter { eq("username", username) }
        }.decodeList<User>()

        val user = results.firstOrNull() ?: error("User not found")
        val hash = user.passwordHash ?: error("Account has no password set")
        require(BCrypt.checkpw(password, hash)) { "Incorrect password" }
        user
    }

    suspend fun getUserById(userId: String): User? =
        table.select { filter { eq("id", userId) } }.decodeList<User>().firstOrNull()

    /** Admin-only: lists every registered user. */
    suspend fun getAllUsers(): List<User> =
        table.select {
            order("username", io.github.jan.supabase.postgrest.query.Order.ASCENDING)
        }.decodeList()

}
