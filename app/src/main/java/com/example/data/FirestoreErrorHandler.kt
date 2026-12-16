package com.example.data

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun findFirestoreException(throwable: Throwable): FirebaseFirestoreException? {
    return generateSequence(throwable) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?,
    auth: FirebaseAuth? = null
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        (auth ?: FirebaseAuth.getInstance()).currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

fun toFriendlyHindiError(throwable: Throwable, fallback: String = "कुछ गड़बड़ हो गई। कृपया फिर से प्रयास करें।"): String {
    val fs = findFirestoreException(throwable)
    return when (fs?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "इस जानकारी की अनुमति नहीं है। कृपया सही खाते से लॉगिन जांचें।"
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "इंटरनेट कनेक्शन नहीं मिल रहा। कृपया नेटवर्क जांचकर दोबारा प्रयास करें।"
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "मांगा गया रिकॉर्ड नहीं मिला।"
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "आज की डेटा सीमा पूरी हो गई है। कृपया कल फिर प्रयास करें।"
        else -> throwable.message?.takeIf { it.isNotBlank() && it.any { ch -> ch in '\u0900'..'\u097F' } } ?: fallback
    }
}
