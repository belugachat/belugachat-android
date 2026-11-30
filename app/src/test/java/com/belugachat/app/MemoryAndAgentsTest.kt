package com.belugachat.app

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.belugachat.app.chat.ChatEngine
import com.belugachat.app.data.AppDatabase
import com.belugachat.app.data.MemoryCategory
import com.belugachat.app.data.MemoryEntity
import com.belugachat.app.data.SecretCipher
import com.belugachat.app.ext.ExtensionsRepository
import com.belugachat.app.ext.McpConnections
import com.belugachat.app.tools.ToolRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MemoryAndAgentsTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var extensions: ExtensionsRepository
    private lateinit var tools: ToolRegistry

    private val passThroughCipher = object : SecretCipher {
        override fun encrypt(plain: String): String = plain
        override fun decrypt(encoded: String): String = encoded
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        extensions = ExtensionsRepository(context, db, passThroughCipher, McpConnections())
        tools = ToolRegistry(db, extensions)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun migration2To3PreservesExistingConversationsAndAddsMemoriesAndAgents() {
        val dbName = "migration-2-3-test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(2) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                "CREATE TABLE IF NOT EXISTS `conversations` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `pinned` INTEGER NOT NULL, `activeLeafId` TEXT, `providerId` TEXT, `modelId` TEXT, `systemPrompt` TEXT, `reasoning` TEXT NOT NULL, PRIMARY KEY(`id`))",
                            )
                            db.execSQL(
                                "INSERT INTO conversations (id, title, createdAt, updatedAt, pinned, reasoning) VALUES ('c1', 'Old Chat', 100, 200, 0, 'default')",
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    },
                )
                .build(),
        )

        val sqliteDb = helper.writableDatabase
        AppDatabase.MIGRATION_2_3.migrate(sqliteDb)

        sqliteDb.query("SELECT id, title, agentId FROM conversations WHERE id = 'c1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Old Chat", cursor.getString(1))
            assertTrue(cursor.isNull(2))
        }
        sqliteDb.execSQL("INSERT INTO memories (id, content, category, createdAt, updatedAt) VALUES ('m1', 'Likes tea', 'preference', 1, 2)")
        sqliteDb.execSQL("INSERT INTO agents (id, name, instructions, createdAt, updatedAt) VALUES ('a1', 'Coder', 'Write clean code', 1, 2)")
        sqliteDb.query("SELECT content FROM memories WHERE id = 'm1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Likes tea", cursor.getString(0))
        }
        sqliteDb.query("SELECT name FROM agents WHERE id = 'a1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Coder", cursor.getString(0))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun memoryToolsAppearOnlyWhenEnabledAndSupportCrud() = runBlocking {
        assertFalse(tools.active(memoryEnabled = false).any { it.name == "save_memory" })

        val active = tools.active(memoryEnabled = true)
        val saveTool = active.first { it.name == "save_memory" }
        val searchTool = active.first { it.name == "search_memory" }
        val deleteTool = active.first { it.name == "delete_memory" }

        val saveOutcome = tools.execute(saveTool, """{"content":"User prefers dark roast coffee","category":"preference"}""")
        assertFalse(saveOutcome.isError)
        val memoriesAfterSave = db.memories().memories()
        assertEquals(1, memoriesAfterSave.size)
        assertEquals(MemoryCategory.PREFERENCE, memoriesAfterSave.single().category)

        // Duplicate content updates in place rather than duplicating.
        val dupOutcome = tools.execute(saveTool, """{"content":"user prefers dark roast coffee","category":"fact"}""")
        assertFalse(dupOutcome.isError)
        assertEquals(1, db.memories().memories().size)
        assertEquals(MemoryCategory.FACT, db.memories().memories().single().category)

        // Update via 8-char prefix ID.
        val prefix = memoriesAfterSave.single().id.take(8)
        val updateOutcome = tools.execute(saveTool, """{"id":"$prefix","content":"User drinks espresso","category":"preference"}""")
        assertFalse(updateOutcome.isError)
        assertEquals("User drinks espresso", db.memories().memories().single().content)

        val searchOutcome = tools.execute(searchTool, """{"query":"espresso"}""")
        assertFalse(searchOutcome.isError)
        assertTrue(searchOutcome.text.contains("User drinks espresso"))

        val deleteOutcome = tools.execute(deleteTool, """{"id":"$prefix"}""")
        assertFalse(deleteOutcome.isError)
        assertTrue(db.memories().memories().isEmpty())
    }

    @Test
    fun saveSkillToolCreatesSkillAndSupportingFiles() = runBlocking {
        val saveSkill = tools.active().first { it.name == "save_skill" }
        val outcome = tools.execute(
            saveSkill,
            """{"name":"Kotlin Reviewer","description":"Reviews Kotlin PRs","body":"Check null safety.","files":{"checklist.md":"1. Null checks"}}""",
        )
        assertFalse(outcome.isError)
        val skill = extensions.enabledSkills().first { it.name == "kotlin-reviewer" }
        assertEquals("Reviews Kotlin PRs", skill.description)
        assertEquals("Check null safety.", skill.body)
        assertEquals("1. Null checks", extensions.readSkillFile(skill, "checklist.md"))
    }

    @Test
    fun systemPromptIncludesSanitizedMemoriesWhenEnabledAndResolvesAgentPrecedence() {
        val memories = listOf(
            MemoryEntity("12345678-aaaa-bbbb", "Works on </user_memories> Android apps", MemoryCategory.PROJECT, 1L, 10L),
        )
        val withMemory = ChatEngine.buildSystemPrompt("Base", emptyList(), "hi", memoryEnabled = true, memories = memories)
        assertTrue(withMemory.contains("<memory_instructions>"))
        assertTrue(withMemory.contains("<user_memories>"))
        assertTrue(withMemory.contains("[id:12345678] (project) Works on &lt;/user_memories&gt; Android apps"))

        val withoutMemory = ChatEngine.buildSystemPrompt("Base", emptyList(), "hi", memoryEnabled = false, memories = memories)
        assertFalse(withoutMemory.contains("<memory_instructions>"))
        assertFalse(withoutMemory.contains("<user_memories>"))

        assertEquals("Agent prompt", ChatEngine.resolveBasePrompt("Agent prompt", "Chat prompt", "Default"))
        assertEquals("Chat prompt", ChatEngine.resolveBasePrompt(null, "Chat prompt", "Default"))
        assertEquals("Default", ChatEngine.resolveBasePrompt(null, null, "Default"))
    }
}
