package com.vysio.testing

import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.UsageMetadata
import com.vysio.data.ai.AiToolkit
import com.vysio.data.cost.CostMeter
import com.vysio.data.model.AiLog
import com.vysio.data.observe.RecentCalls
import io.mockk.every
import io.mockk.mockk

/** The one door, with a meter on a fixed day and the calls kept in [log]. Every call takes 10 ms. */
fun testToolkit(meter: CostMeter = testMeter(), log: AiLog = RecentCalls(100)): AiToolkit {
    var t = 0L
    return AiToolkit(meter, log) { t.also { t += 10 } }
}

/** Firebase's response types have internal constructors, so these two are the only mocks: everything around them is a fake. */
fun usage(input: Int = 300, output: Int = 60, cached: Int = 0): UsageMetadata = mockk(relaxed = true) {
    every { promptTokenCount } returns input
    every { candidatesTokenCount } returns output
    every { cachedContentTokenCount } returns cached
    every { thoughtsTokenCount } returns 0
}

/** A reply with [text] (null: empty) and no tool calls. */
fun reply(text: String?, usage: UsageMetadata? = usage()): GenerateContentResponse = mockk {
    every { this@mockk.text } returns text
    every { usageMetadata } returns usage
    every { promptFeedback } returns null
    every { functionCalls } returns emptyList()
}
