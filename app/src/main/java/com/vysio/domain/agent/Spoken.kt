package com.vysio.domain.agent

/** The last step of an agent run, as something to say. A stop is said out loud, never hidden. */
fun Step.spoken(): String = when (this) {
    is Step.Answer -> text
    is Step.Stopped -> "I stopped. $why"
    else -> ""
}
