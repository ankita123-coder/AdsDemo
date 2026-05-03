package com.example.mykotlintutorial

import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.gson.Gson

object FirebaseManager {
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    val realtimeDatabase: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance()
    }

    private val gson: Gson by lazy {
        Gson()
    }

    fun collection(name: String): CollectionReference {
        return firestore.collection(name)
    }

    fun databaseReference(path: String = ""): DatabaseReference {
        return if (path.isBlank()) {
            realtimeDatabase.reference
        } else {
            realtimeDatabase.getReference(path)
        }
    }

    fun toJson(value: Any): String {
        return gson.toJson(value)
    }

    fun <T> fromJson(json: String, type: Class<T>): T {
        return gson.fromJson(json, type)
    }
}
