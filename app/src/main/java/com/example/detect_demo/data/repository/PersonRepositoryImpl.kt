package com.example.detect_demo.data.repository

import com.example.detect_demo.data.model.Person
import com.example.detect_demo.data.model.PersonRoster
import com.example.detect_demo.data.model.PersonSummary
import com.example.detect_demo.data.source.PersonLocalDataSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class PersonRepositoryImpl(
    private val local: PersonLocalDataSource,
) : PersonRepository {
    private val lock = Any()
    private val people = mutableListOf<Person>()
    private var loaded = false
    private var generation = 0L

    override suspend fun exists(number: String): Boolean = withContext(Dispatchers.IO) {
        local.exists(number)
    }

    override suspend fun find(number: String): Person? = withContext(Dispatchers.IO) {
        synchronized(lock) {
            ensureLoaded()
            people.firstOrNull { it.number == number }
        }
    }

    override suspend fun findByFingerprint(index: Int): Person? = withContext(Dispatchers.IO) {
        if (index <= 0) return@withContext null
        synchronized(lock) {
            ensureLoaded()
            people.firstOrNull { it.fingerprintIndex == index }
        }
    }

    override suspend fun findByCard(cardNumber: String): Person? = withContext(Dispatchers.IO) {
        if (cardNumber.isBlank()) return@withContext null
        synchronized(lock) {
            ensureLoaded()
            people.firstOrNull { it.cardNumber == cardNumber }
        }
    }

    override suspend fun insert(person: Person) = withContext(Dispatchers.IO) {
        local.insert(person)
        synchronized(lock) {
            if (!loaded) {
                people.clear()
                people.addAll(local.all())
                loaded = true
            } else {
                people.add(person)
            }
            generation += 1
        }
    }

    override suspend fun delete(number: String): Person? = withContext(Dispatchers.IO) {
        val removed = synchronized(lock) {
            ensureLoaded()
            people.firstOrNull { it.number == number }
        } ?: return@withContext null
        local.delete(number)
        synchronized(lock) {
            people.removeAll { it.number == number }
            generation += 1
        }
        removed
    }

    override suspend fun roster(): PersonRoster = withContext(Dispatchers.IO) {
        synchronized(lock) {
            ensureLoaded()
            PersonRoster(generation, people.toList())
        }
    }

    override suspend fun summaries(): List<PersonSummary> = withContext(Dispatchers.IO) {
        synchronized(lock) {
            ensureLoaded()
            people.map { PersonSummary(it.name, it.number, it.photoPath) }
        }
    }

    private fun ensureLoaded() {
        if (loaded) return
        people.clear()
        people.addAll(local.all())
        loaded = true
    }
}
