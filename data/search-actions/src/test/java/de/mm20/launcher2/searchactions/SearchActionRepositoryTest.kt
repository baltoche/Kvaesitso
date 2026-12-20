package de.mm20.launcher2.searchactions

import android.content.ComponentName
import android.content.Intent
import androidx.room3.Room
import de.mm20.launcher2.database.AppDatabase
import de.mm20.launcher2.searchactions.builders.CustomIntentActionBuilder
import de.mm20.launcher2.searchactions.builders.CustomWebsearchActionBuilder
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SearchActionRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val component = ComponentName("com.termux", "com.termux.app.RunCommandService")

    private lateinit var database: AppDatabase
    private lateinit var repository: SearchActionRepositoryImpl

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        repository = SearchActionRepositoryImpl(context, database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveReturnsAfterActionIsStored() = runBlocking {
        repository.saveSearchActionBuilders(listOf(termuxBuilder()))

        val actions = repository.getSearchActionBuilders().first()

        assertEquals(1, actions.size)
        assertEquals("SSH", actions.single().label)
    }

    @Test
    fun concurrentUpdatesDoNotLoseActions() = runBlocking {
        val updates = (0 until 8).map { index ->
            async(Dispatchers.Default) {
                repository.updateSearchActionBuilders { current ->
                    current + CustomWebsearchActionBuilder(
                        label = "Action $index",
                        urlTemplate = "https://example.org/$index?q=\${1}",
                    )
                }
            }
        }

        updates.awaitAll()

        val actions = repository.getSearchActionBuilders().first()
        assertEquals(8, actions.size)
        assertEquals((0 until 8).map { "Action $it" }.toSet(), actions.map { it.label }.toSet())
    }

    @Test
    fun termuxActionSurvivesBackupRestoreAndMatches() = runBlocking {
        repository.saveSearchActionBuilders(listOf(termuxBuilder()))
        val backupDir = File(context.cacheDir, "search-action-test-${System.nanoTime()}")
            .apply { mkdirs() }

        try {
            repository.backup(backupDir)

            val backup = JSONArray(File(backupDir, "searchactions.0000").readText())
            assertEquals(1, backup.length())
            assertTrue(backup.getJSONObject(0).getString("options").contains("regex"))

            repository.restore(backupDir)

            val restored = repository.getSearchActionBuilders().first().single()
                as CustomIntentActionBuilder
            assertEquals("^ssh\\s+(.+)$", restored.queryRegex)
            assertEquals("ssh \${g1}", restored.queryTemplate)
            assertEquals(SearchActionMatchMode.Entire, restored.queryMatchMode)
            assertEquals(CustomIntentTarget.Service, restored.target)

            val match = restored.build(
                context,
                TextClassificationResult(text = "ssh plop@test"),
            )
            assertNotNull(match)
            assertNull(
                restored.build(
                    context,
                    TextClassificationResult(text = "echo plop@test"),
                )
            )

            match!!.start(context)

            val started = shadowOf(context).nextStartedService
            assertNotNull(started)
            assertEquals("com.termux.RUN_COMMAND", started.action)
            assertEquals(component, started.component)
            assertEquals("ssh plop@test", started.getStringExtra(COMMAND_STDIN))
            assertEquals("\$PREFIX/bin/bash", started.getStringExtra(COMMAND_PATH))
            assertFalse(started.getBooleanExtra(COMMAND_BACKGROUND, true))
            assertEquals("0", started.getStringExtra(COMMAND_SESSION_ACTION))
        } finally {
            backupDir.deleteRecursively()
        }
    }

    private fun termuxBuilder() = CustomIntentActionBuilder(
        label = "SSH",
        queryKey = COMMAND_STDIN,
        queryTemplate = "ssh \${g1}",
        baseIntent = Intent()
            .setAction("com.termux.RUN_COMMAND")
            .setComponent(component)
            .putExtra(COMMAND_PATH, "\$PREFIX/bin/bash")
            .putExtra(COMMAND_BACKGROUND, false)
            .putExtra(COMMAND_SESSION_ACTION, "0"),
        queryRegex = "^ssh\\s+(.+)$",
        target = CustomIntentTarget.Service,
    )

    companion object {
        private const val COMMAND_STDIN = "com.termux.RUN_COMMAND_STDIN"
        private const val COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
        private const val COMMAND_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
        private const val COMMAND_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    }
}
