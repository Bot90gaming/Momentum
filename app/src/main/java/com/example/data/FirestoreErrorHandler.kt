package com.example.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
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

    val collection = path?.substringBefore('/')?.takeIf(String::isNotBlank) ?: "unknown"
    val code = (rootError as? FirebaseFirestoreException)?.code?.name
        ?: rootError.javaClass.simpleName
    Log.e("FirestoreError", "Firestore ${operationType.name.lowercase()} failed in $collection ($code)")
    return "Firestore ${operationType.name.lowercase()} failed"
}
