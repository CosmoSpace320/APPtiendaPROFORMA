package com.example.tacnalaptop_servicios_web

import android.content.Context

class SessionManager(context: Context) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun saveSession(
        token: String,
        rol: String,
        username: String,
        email: String,
        userId: Int? = null,
        avatarUrl: String? = null
    ) {
        val editor = preferences.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_ROLE, rol)
            .putString(KEY_USERNAME, username)
            .putString(KEY_EMAIL, email)
            .putInt(KEY_USER_ID, userId ?: INVALID_USER_ID)
        if (avatarUrl != null) editor.putString(KEY_AVATAR_URL, avatarUrl)
        editor.apply()
    }

    fun getToken(): String? = preferences.getString(KEY_TOKEN, null)

    fun getRole(): String? = preferences.getString(KEY_ROLE, null)

    fun getUsername(): String? = preferences.getString(KEY_USERNAME, null)

    fun getEmail(): String? = preferences.getString(KEY_EMAIL, null)

    fun getAvatarUrl(): String? = preferences.getString(KEY_AVATAR_URL, null)

    fun saveAvatarUrl(avatarUrl: String?) {
        preferences.edit().putString(KEY_AVATAR_URL, avatarUrl).apply()
    }

    fun getPhone(): String = preferences.getString(KEY_PHONE, "").orEmpty()

    fun getDeliveryAddress(): String = preferences.getString(KEY_DELIVERY_ADDRESS, "").orEmpty()

    fun saveLocalProfile(phone: String, deliveryAddress: String) {
        preferences.edit()
            .putString(KEY_PHONE, phone)
            .putString(KEY_DELIVERY_ADDRESS, deliveryAddress)
            .apply()
    }

    fun getUserId(): Int? = preferences.getInt(KEY_USER_ID, INVALID_USER_ID)
        .takeUnless { it == INVALID_USER_ID }

    fun isLoggedIn(): Boolean = !getToken().isNullOrBlank()

    fun isAdmin(): Boolean = isAdminRole(getRole()) && isLoggedIn()

    fun isCustomer(): Boolean = isCustomerRole(getRole()) && isLoggedIn()

    fun isAdminRole(role: String?): Boolean =
        role?.trim()?.equals(ADMIN_ROLE, ignoreCase = true) == true

    fun isCustomerRole(role: String?): Boolean {
        return when (role?.trim()?.lowercase()) {
            USER_ROLE, CUSTOMER_ROLE -> true
            else -> false
        }
    }

    fun isFirstRun(): Boolean = preferences.getBoolean(KEY_FIRST_RUN, true)

    fun completeFirstRun() {
        preferences.edit().putBoolean(KEY_FIRST_RUN, false).apply()
    }

    fun clearSession() {
        preferences.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_ROLE)
            .remove(KEY_USERNAME)
            .remove(KEY_EMAIL)
            .remove(KEY_USER_ID)
            .remove(KEY_AVATAR_URL)
            .remove(KEY_PHONE)
            .remove(KEY_DELIVERY_ADDRESS)
            .apply()
    }

    companion object {
        private const val PREFERENCES_NAME = "tacnalaptop_session"
        private const val KEY_TOKEN = "token"
        private const val KEY_ROLE = "rol"
        private const val KEY_USERNAME = "username"
        private const val KEY_EMAIL = "email"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_AVATAR_URL = "avatar_url"
        private const val KEY_PHONE = "phone"
        private const val KEY_DELIVERY_ADDRESS = "delivery_address"
        private const val KEY_FIRST_RUN = "first_run"
        private const val INVALID_USER_ID = -1
        private const val ADMIN_ROLE = "admin"
        private const val USER_ROLE = "user"
        private const val CUSTOMER_ROLE = "usuario"
    }
}
