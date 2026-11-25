package com.pixel.pokecollect.data

import androidx.room.Room

class ChallengeRepositoryIosTest : ChallengeRepositoryTest() {
    override fun openAppDatabase(): AppDatabase = buildDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>())
}
