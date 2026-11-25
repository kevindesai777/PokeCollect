package com.pixel.pokecollect.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry

class ChallengeRepositoryDeviceTest : ChallengeRepositoryTest() {
    override fun openAppDatabase(): AppDatabase = buildDatabase(
        Room.inMemoryDatabaseBuilder<AppDatabase>(InstrumentationRegistry.getInstrumentation().targetContext),
    )
}
