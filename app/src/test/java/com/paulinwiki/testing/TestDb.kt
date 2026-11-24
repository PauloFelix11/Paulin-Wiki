package com.paulinwiki.testing

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.WikiDatabase
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

fun inMemoryDb(): WikiDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), WikiDatabase::class.java)
        .allowMainThreadQueries().build()

fun testRepository(db: WikiDatabase, filesDir: File, clock: () -> Long = { 1_000L }) =
    WikiRepository(db, { File(filesDir, it).delete() }, clock)

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(UnconfinedTestDispatcher())
    override fun finished(description: Description) = Dispatchers.resetMain()
}
