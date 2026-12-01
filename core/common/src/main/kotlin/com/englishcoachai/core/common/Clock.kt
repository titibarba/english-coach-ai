package com.englishcoachai.core.common

import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/** Horloge injectable pour rendre la logique temporelle testable. */
interface AppClock {
    fun nowMillis(): Long
    fun todayEpochDay(): Long
}

@Singleton
class SystemClock @Inject constructor() : AppClock {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun todayEpochDay(): Long = LocalDate.now(ZoneId.systemDefault()).toEpochDay()
}
