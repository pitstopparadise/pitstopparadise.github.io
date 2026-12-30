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

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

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

fun friendlySerbianFirestoreError(error: Throwable): String {
    val causes = generateSequence(error) { it.cause }
    val fsError = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    return when (fsError?.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Nemaš dozvolu za ovu radnju. Proveri prijavu i pokušaj ponovo."
        FirebaseFirestoreException.Code.UNAVAILABLE ->
            "Veza sa serverom trenutno nije dostupna. Proveri internet."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "Dnevni limit baze je dostignut. Pokušaj ponovo sutra."
        FirebaseFirestoreException.Code.ALREADY_EXISTS ->
            "Ova prijava ili glas već postoji."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "Tražena prijava više ne postoji."
        else -> error.localizedMessage ?: "Došlo je do greške u komunikaciji sa bazom."
    }
}
