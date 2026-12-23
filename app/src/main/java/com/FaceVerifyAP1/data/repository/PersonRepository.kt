package com.FaceVerifyAP1.data.repository

import com.FaceVerifyAP1.data.model.Person
import com.FaceVerifyAP1.data.model.PersonRoster
import com.FaceVerifyAP1.data.model.PersonSummary

interface PersonRepository {
    suspend fun exists(number: String): Boolean
    suspend fun find(number: String): Person?
    suspend fun findByFingerprint(index: Int): Person?
    suspend fun findByCard(cardNumber: String): Person?
    suspend fun insert(person: Person)
    suspend fun delete(number: String): Person?
    suspend fun roster(): PersonRoster
    suspend fun summaries(): List<PersonSummary>
}
