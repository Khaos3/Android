package com.example.detect_demo.data.repository

import com.example.detect_demo.data.model.CardMatch
import com.example.detect_demo.data.model.WiegandCard
import com.example.detect_demo.data.source.WiegandLocalDataSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class WiegandRepository(
    private val source: WiegandLocalDataSource,
    private val people: PersonRepository,
) {
    fun start() = source.start()

    fun observe(): Flow<WiegandCard> = source.observe()

    fun identify(): Flow<CardMatch> = source.observe().map { card -> resolve(card) }

    private suspend fun resolve(card: WiegandCard): CardMatch {
        val person = people.findByCard(card.decimal)
            ?: return CardMatch(message = "卡号未登记")
        return CardMatch(matched = true, name = person.name, message = "请通行")
    }
}
