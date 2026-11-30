package com.belugachat.app.chat

/** Slash-command modes that make the assistant work more autonomously. */
object AgentMode {
    const val CHAT = "chat"
    const val GOAL = "goal"
    const val DEEPSEARCH = "deepsearch"
    const val SKILL_CREATOR = "skill_creator"

    val autonomous = setOf(GOAL, DEEPSEARCH, SKILL_CREATOR)

    /** Tools that are safe to run without asking while in an autonomous mode. */
    val autoApproveTools = setOf(
        "current_time", "web_search", "web_fetch", "view_skill", "spawn_subagent",
        "save_skill", "save_memory", "search_memory", "delete_memory",
    )

    private val commands = mapOf(
        "goal" to GOAL,
        "deepsearch" to DEEPSEARCH,
        "research" to DEEPSEARCH,
        "skill-creator" to SKILL_CREATOR,
        "skill_creator" to SKILL_CREATOR,
        "skillcreator" to SKILL_CREATOR,
        "create-skill" to SKILL_CREATOR,
    )

    private val instructionText = mapOf(
        GOAL to "You are in autonomous goal mode. Break the request into concrete steps and work " +
            "through them using the available tools until the goal is actually achieved. Keep going " +
            "across multiple tool rounds instead of stopping at a plan. Verify important results, then " +
            "finish with a concise summary of what you did, what you found, and anything that remains. " +
            "Only ask the user a question if you are truly blocked.",
        DEEPSEARCH to "You are in deep research mode. Investigate the question thoroughly: search for " +
            "multiple angles, fetch primary sources, and cross-check claims before relying on them. " +
            "Prefer authoritative and recent sources. Separate facts from inference, note uncertainty, " +
            "and finish with a structured report that cites the URLs you used.",
        SKILL_CREATOR to "You are in skill creator mode. Help the user design and save a reusable Beluga Chat skill. " +
            "If the user's request is clear, draft and save the skill right away; otherwise ask 1-2 concise clarifying questions first. " +
            "Design a crisp SKILL.md with: a lowercase slug `name` (letters, digits, hyphens/underscores), " +
            "a trigger-focused `description` explaining both what the skill does and when to use it, and " +
            "clear imperative `body` instructions with concrete steps, guardrails, and examples. " +
            "Call `save_skill` to save or update the skill directly in Beluga Chat (including any optional supporting text files) " +
            "so it is immediately available via `@name`, then summarize what you saved and how to use or refine it.",
    )

    private val commandRegex = Regex("^\\s*/([A-Za-z_-]+)\\b")

    fun detect(text: String): String {
        val name = commandRegex.find(text)?.groupValues?.getOrNull(1)?.lowercase() ?: return CHAT
        return commands[name] ?: CHAT
    }

    /** Removes a leading mode command while keeping the rest of the message. */
    fun removeCommand(text: String): String =
        text.replaceFirst(Regex("^\\s*/[A-Za-z_-]+\\s*"), "")

    fun isAutonomous(mode: String): Boolean = mode in autonomous

    fun instructions(mode: String): String? = instructionText[mode]

    fun label(mode: String): String? = when (mode) {
        GOAL -> "Goal mode"
        DEEPSEARCH -> "Deep research"
        SKILL_CREATOR -> "Skill creator"
        else -> null
    }

    fun menuLabel(command: String): String = when (command) {
        "/goal" -> "Goal"
        "/deepsearch" -> "Deep search"
        "/skill-creator" -> "Skill creator"
        else -> command.removePrefix("/").replaceFirstChar { it.uppercase() }
    }

    fun maxRounds(mode: String): Int = when (mode) {
        GOAL -> 24
        DEEPSEARCH -> 16
        SKILL_CREATOR -> 16
        else -> ChatEngine.MAX_ROUNDS
    }

    /** Commands offered in the composer, in display order. */
    val suggestions: List<Pair<String, String>> = listOf(
        "/goal" to "Work autonomously through a task until it is done.",
        "/deepsearch" to "Search, read sources, and produce a cited report.",
        "/skill-creator" to "Design and save a reusable @skill for Beluga Chat.",
    )
}
