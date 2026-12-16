package com.example.util

object AppConfig {
    // Only this verified Google account is granted admin (teacher) role.
    // Must match isAdmin() in firestore.rules identically.
    const val ADMIN_EMAIL = "vs3916035@gmail.com"
    const val TEACHER_NAME = "विवेक कुमार सर"
    const val BRAND_NAME = "विवेक कुमार"
    const val INVITE_SCHEME = "vivekcoaching"
    const val INVITE_HOST = "invite"
    const val INVITE_LINK_PREFIX = "$INVITE_SCHEME://$INVITE_HOST/"

    fun isAdminEmail(email: String?, isEmailVerified: Boolean): Boolean {
        if (!isEmailVerified || email.isNullOrBlank()) return false
        return email.trim().equals(ADMIN_EMAIL, ignoreCase = true)
    }
}
