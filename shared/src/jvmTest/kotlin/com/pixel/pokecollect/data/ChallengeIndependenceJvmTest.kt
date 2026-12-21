package com.pixel.pokecollect.data

import androidx.room.Room

class ChallengeIndependenceJvmTest : ChallengeIndependenceTest() {
    override fun openAppDatabase(): AppDatabase = buildDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>())
}
