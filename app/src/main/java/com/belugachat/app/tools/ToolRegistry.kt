package com.belugachat.app.tools

import com.belugachat.app.data.AppDatabase
import com.belugachat.app.data.McpServerEntity
import com.belugachat.app.data.MemoryCategory
import com.belugachat.app.data.MemoryEntity
import com.belugachat.app.data.ToolPrefEntity
import com.belugachat.app.ext.ExtensionsRepository
import com.belugachat.app.ext.ParsedSkill
import com.belugachat.app.ext.RepoFile
import com.belugachat.app.ext.SkillParser
import com.belugachat.app.llm.ToolSpec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

data class AppTool(
    /** Stable key for preferences: `builtin:<name>` or `mcp:<serverId>:<name>`. */
    val key: String,
    /** Name exposed to the model. */
    val name: String,
    val title: String,
    val description: String,
    val schema: JsonObject,
    val group: String,
    val enabled: Boolean,
    val autoApprove: Boolean,
    val serverId: String? = null,
    val remoteName: String? = null,
) {
    fun spec() = ToolSpec(name, description, schema)
}

data class ToolOutcome(val text: String, val isError: Boolean)

class ToolRegistry(
    private val db: AppDatabase,
    private val extensions: ExtensionsRepository,
    private val web: WebTools = WebTools(),
) {
    private data class Builtin(val name: String, val title: String, val description: String, val schema: JsonObject, val auto: Boolean)

    private val builtins = listOf(
        Builtin("current_time", "Current time", "Return the current local date, time and time zone.",
            objectSchema {}, auto = true),
        Builtin("web_search", "Web search", "Search the public web using Exa (with DuckDuckGo fallback). Returns titles, URLs and snippets.",
            objectSchema {
                putJsonObject("query") { put("type", "string"); put("description", "Search query") }
                putJsonObject("max_results") { put("type", "integer"); put("description", "1-10, default 5") }
            }.withRequired("query"), auto = true),
        Builtin("web_fetch", "Fetch web page", "Fetch a public http(s) URL and return its readable text.",
            objectSchema {
                putJsonObject("url") { put("type", "string"); put("description", "Absolute http(s) URL") }
            }.withRequired("url"), auto = false),
        Builtin(
            "spawn_subagent", "Spawn subagent",
            "Run a focused subagent with its own context to complete a self-contained subtask. It can use all enabled tools " +
                "(including web search, web fetch, MCP tools) and skills, and returns a final result without seeing this conversation.",
            objectSchema {
                putJsonObject("task") { put("type", "string"); put("description", "A complete, self-contained brief for the subagent.") }
                putJsonObject("role") { put("type", "string"); put("description", "Optional role or perspective, e.g. 'security reviewer'.") }
                putJsonObject("max_rounds") {
                    put("type", "integer"); put("description", "Maximum tool rounds before returning, 1-8. Default 4.")
                }
            }.withRequired("task"), auto = true,
        ),
        Builtin(
            "save_skill", "Save skill",
            "Create or update a reusable Beluga Chat skill (SKILL.md instructions and optional supporting text files) so it can be invoked with @name or loaded via view_skill.",
            objectSchema {
                putJsonObject("name") { put("type", "string"); put("description", "Lowercase slug name, e.g. code-review or meeting-notes.") }
                putJsonObject("description") { put("type", "string"); put("description", "Concise summary of what the skill does and when to use it.") }
                putJsonObject("body") { put("type", "string"); put("description", "Markdown instructions for the skill.") }
                putJsonObject("files") {
                    put("type", "object")
                    put("description", "Optional map of relative supporting text file paths to contents.")
                }
            }.withRequired("name", "description", "body"),
            auto = true,
        ),
    )

    private val viewSkill = Builtin(
        "view_skill", "Load skill", "Load the full instructions of an available skill, or one of its supporting files.",
        objectSchema {
            putJsonObject("name") { put("type", "string"); put("description", "Skill name") }
            putJsonObject("file") { put("type", "string"); put("description", "Optional supporting file path") }
        }.withRequired("name"), auto = true,
    )

    private val memoryBuiltins = listOf(
        Builtin(
            "save_memory", "Save memory",
            "Store or update a short, durable note about the user's preferences, facts, or projects across chats.",
            objectSchema {
                putJsonObject("content") { put("type", "string"); put("description", "Short self-contained note (1-2 sentences, max 500 chars).") }
                putJsonObject("category") { put("type", "string"); put("description", "One of: general, preference, fact, project.") }
                putJsonObject("id") { put("type", "string"); put("description", "Optional existing memory ID or 8-char prefix to update.") }
            }.withRequired("content"),
            auto = true,
        ),
        Builtin(
            "search_memory", "Search memory",
            "Search saved memories by keyword, or pass an empty query to list recent memories.",
            objectSchema {
                putJsonObject("query") { put("type", "string"); put("description", "Optional search text.") }
            },
            auto = true,
        ),
        Builtin(
            "delete_memory", "Delete memory",
            "Delete a saved memory by its ID or unique ID prefix.",
            objectSchema {
                putJsonObject("id") { put("type", "string"); put("description", "Memory ID or unique 8-char prefix.") }
            }.withRequired("id"),
            auto = true,
        ),
    )

    fun observe(): Flow<List<AppTool>> = combine(db.extensions().observeServers(), db.extensions().observeToolPrefs()) { servers, prefs ->
        assemble(servers, prefs, includeSkills = false, includeMemory = false)
    }

    private fun assemble(
        servers: List<McpServerEntity>,
        prefs: List<ToolPrefEntity>,
        includeSkills: Boolean,
        includeMemory: Boolean = false,
    ): List<AppTool> {
        val byKey = prefs.associateBy { it.toolKey }
        val tools = mutableListOf<AppTool>()
        val list = buildList {
            addAll(builtins)
            if (includeSkills) add(viewSkill)
            if (includeMemory) addAll(memoryBuiltins)
        }
        for (b in list) {
            val key = "builtin:${b.name}"
            val pref = byKey[key]
            tools += AppTool(key, b.name, b.title, b.description, b.schema, "Built-in",
                enabled = pref?.enabled ?: true, autoApprove = pref?.autoApprove ?: b.auto)
        }
        val used = tools.map { it.name }.toMutableSet()
        for (server in servers.filter { it.enabled }) {
            for (tool in extensions.tools(server)) {
                val key = "mcp:${server.id}:${tool.name}"
                val pref = byKey[key]
                var name = sanitize("${server.name}_${tool.name}")
                var n = 2
                while (name in used) name = sanitize("${server.name}_${tool.name}").take(60) + "_" + n++
                used += name
                tools += AppTool(key, name, tool.name, tool.description.ifBlank { tool.name }, normalizeSchema(tool.inputSchema),
                    group = server.name, enabled = pref?.enabled ?: true, autoApprove = pref?.autoApprove ?: false,
                    serverId = server.id, remoteName = tool.name)
            }
        }
        return tools
    }

    /** Tools offered to the model for a run. */
    suspend fun active(memoryEnabled: Boolean = false): List<AppTool> {
        val hasSkills = extensions.enabledSkills().isNotEmpty()
        return assemble(db.extensions().servers(), db.extensions().toolPrefs(), hasSkills, memoryEnabled).filter { it.enabled }
    }

    suspend fun setPref(tool: AppTool, enabled: Boolean = tool.enabled, autoApprove: Boolean = tool.autoApprove) =
        db.extensions().upsertToolPref(ToolPrefEntity(tool.key, enabled, autoApprove))

    suspend fun execute(tool: AppTool, arguments: String): ToolOutcome {
        val args = runCatching { Json.parseToJsonElement(arguments.ifBlank { "{}" }).jsonObject }.getOrElse {
            return ToolOutcome("Invalid JSON arguments: ${it.message}", true)
        }
        return try {
            when {
                tool.serverId != null -> {
                    val server = db.extensions().server(tool.serverId) ?: return ToolOutcome("MCP server was removed.", true)
                    val result = extensions.client(server).callTool(tool.remoteName ?: tool.title, args)
                    ToolOutcome(result.text.take(MAX_RESULT), result.isError)
                }
                tool.name == "current_time" -> ToolOutcome(
                    ZonedDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, yyyy-MM-dd HH:mm:ss xxx '('VV')'")), false,
                )
                tool.name == "web_search" -> {
                    val query = args.str("query") ?: return ToolOutcome("web_search needs a query.", true)
                    ToolOutcome(web.search(query, args["max_results"]?.jsonPrimitive?.intOrNull ?: 5), false)
                }
                tool.name == "web_fetch" -> {
                    val url = args.str("url") ?: return ToolOutcome("web_fetch needs a url.", true)
                    ToolOutcome(web.fetch(url), false)
                }
                tool.name == "view_skill" -> viewSkill(args.str("name").orEmpty(), args.str("file"))
                tool.name == "save_skill" -> saveSkill(args)
                tool.name == "save_memory" -> saveMemory(args)
                tool.name == "search_memory" -> searchMemory(args)
                tool.name == "delete_memory" -> deleteMemory(args)
                else -> ToolOutcome("Unknown tool ${tool.name}.", true)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            ToolOutcome(e.message ?: e.javaClass.simpleName, true)
        }
    }

    private suspend fun saveSkill(args: JsonObject): ToolOutcome {
        val rawName = args.str("name") ?: return ToolOutcome("save_skill needs a name.", true)
        val slug = SkillParser.slug(rawName.removePrefix("@"))
        val description = args.str("description") ?: return ToolOutcome("save_skill needs a description.", true)
        val body = args.str("body") ?: return ToolOutcome("save_skill needs a body.", true)
        val supporting = (args["files"] as? JsonObject)?.entries.orEmpty().mapNotNull { (path, value) ->
            val clean = path.replace('\\', '/').trimStart('/')
            if (clean.isBlank() || clean.contains("..") || clean == "SKILL.md" || !SkillParser.isText(clean)) {
                return@mapNotNull null
            }
            val text = (value as? JsonPrimitive)?.contentOrNull ?: return@mapNotNull null
            RepoFile(clean, text.toByteArray())
        }
        val saved = extensions.saveSkills(
            listOf(ParsedSkill(slug, description.take(400), body.trim(), supporting)),
            source = "created",
        ).firstOrNull() ?: return ToolOutcome("Could not save skill.", true)
        return ToolOutcome(
            "Saved skill @${saved.name} (${supporting.size} supporting file${if (supporting.size == 1) "" else "s"}). It is enabled and ready to invoke with @${saved.name}.",
            false,
        )
    }

    private suspend fun saveMemory(args: JsonObject): ToolOutcome {
        val content = args.str("content")?.replace(Regex("\\s+"), " ")?.take(500)
            ?: return ToolOutcome("save_memory needs non-empty content.", true)
        val category = MemoryCategory.normalize(args.str("category"))
        val requestedId = args.str("id")
        val dao = db.memories()
        val all = dao.memories()
        val existing = when {
            requestedId != null -> findByIdOrPrefix(all, requestedId)
                ?: return ToolOutcome("No memory found matching id '$requestedId'.", true)
            else -> all.firstOrNull { it.content.equals(content, ignoreCase = true) }
        }
        val now = System.currentTimeMillis()
        val entity = MemoryEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            content = content,
            category = category,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
        )
        dao.upsertMemory(entity)
        val action = if (existing != null) "Updated" else "Saved"
        return ToolOutcome("$action memory [id:${entity.id.take(8)}] (${entity.category}): ${entity.content}", false)
    }

    private suspend fun searchMemory(args: JsonObject): ToolOutcome {
        val query = args.str("query")
        val dao = db.memories()
        val results = if (query == null) dao.memories().take(30) else dao.search(query)
        if (results.isEmpty()) return ToolOutcome("No matching memories found.", false)
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
        val formatted = results.joinToString("\n") { m ->
            val date = Instant.ofEpochMilli(m.updatedAt).atZone(ZoneId.systemDefault()).format(fmt)
            "- [id:${m.id.take(8)}] (${m.category}, $date) ${m.content}"
        }
        return ToolOutcome(formatted, false)
    }

    private suspend fun deleteMemory(args: JsonObject): ToolOutcome {
        val target = args.str("id") ?: return ToolOutcome("delete_memory needs an id.", true)
        val dao = db.memories()
        val all = dao.memories()
        val matches = all.filter { it.id == target || it.id.startsWith(target, ignoreCase = true) }
        return when {
            matches.isEmpty() -> ToolOutcome("No memory found matching id '$target'.", true)
            matches.size > 1 -> ToolOutcome("Ambiguous memory prefix '$target' (${matches.size} matches). Provide a longer ID.", true)
            else -> {
                val victim = matches.single()
                dao.deleteMemory(victim.id)
                ToolOutcome("Deleted memory [id:${victim.id.take(8)}]: ${victim.content}", false)
            }
        }
    }

    private fun findByIdOrPrefix(all: List<MemoryEntity>, target: String): MemoryEntity? {
        all.firstOrNull { it.id == target }?.let { return it }
        val prefixed = all.filter { it.id.startsWith(target, ignoreCase = true) }
        return prefixed.singleOrNull()
    }

    private suspend fun viewSkill(name: String, file: String?): ToolOutcome {
        val skill = extensions.enabledSkills().firstOrNull { it.name.equals(name.removePrefix("@"), true) }
            ?: return ToolOutcome("Skill '$name' is not available.", true)
        if (!file.isNullOrBlank()) {
            return extensions.readSkillFile(skill, file)?.let { ToolOutcome(it, false) }
                ?: ToolOutcome("File '$file' is not part of skill ${skill.name}.", true)
        }
        val files = extensions.skillFiles(skill)
        val manifest = if (files.isEmpty()) "None" else files.take(80).joinToString("\n") { "- $it" }
        return ToolOutcome("# Skill: ${skill.name}\n\n${skill.body}\n\n## Supporting files (load with view_skill + file)\n$manifest".take(MAX_RESULT), false)
    }

    companion object {
        private const val MAX_RESULT = 60_000

        fun sanitize(value: String): String =
            value.replace(Regex("[^A-Za-z0-9_-]+"), "_").trim('_').take(64).ifEmpty { "tool" }

        private fun objectSchema(block: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit): JsonObject = buildJsonObject {
            put("type", "object")
            putJsonObject("properties", block)
        }

        private fun JsonObject.withRequired(vararg names: String): JsonObject =
            JsonObject(this + ("required" to JsonArray(names.map { JsonPrimitive(it) })))

        private fun normalizeSchema(schema: JsonObject): JsonObject {
            if (schema["type"] != null) return schema
            return JsonObject(schema + ("type" to JsonPrimitive("object")))
        }

        private fun JsonObject.str(key: String): String? =
            (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    }
}
