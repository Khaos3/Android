package com.example.detect_demo.data.repository

import com.example.detect_demo.data.model.Person
import com.example.detect_demo.data.model.PersonRoster
import com.example.detect_demo.data.model.PersonSummary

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
