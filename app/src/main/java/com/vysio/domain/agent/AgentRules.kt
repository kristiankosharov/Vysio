package com.vysio.domain.agent

/**
 * Added to the assistant's rules for one conversation. A message may be a question or a job, so both are
 * covered. The remembered facts go in, so the next conversation can use them.
 */
fun agentRules(facts: List<String>): String = """
    For a question, look it up and answer in a few words.
    For a job, work in small steps:
    1. If it needs more than one step, call makePlan first.
    2. Look things up before you act. Act on facts from the notes, not guesses.
    3. If a tool returns an error, read it and fix the input, or tell the user. Don't repeat the same call.
    4. After you add tasks, call listTasks and check they are right.
    5. When a job is done, finish with a short summary: what you did, what you skipped and why.

    What you remember about the user:
    ${facts.joinToString("; ").ifEmpty { "nothing yet" }}
""".trimIndent()
