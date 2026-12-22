package com.vysio.data.ai

import com.vysio.data.model.JudgeSetup
import com.vysio.data.model.Verdict
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JudgeSchemaTest {
    @Test fun parsesAVerdict() {
        val v = parseVerdict("""{"reason":"Right amount.","faithful":true,"answersIt":true,"clear":false}""")
        assertEquals(Verdict("Right amount.", true, true, false), v)
        assertFalse(v.passed)
        assertTrue(v.copy(clear = true).passed)
    }

    @Test(expected = JSONException::class) fun aMissingCheckThrows() { parseVerdict("""{"reason":"x","faithful":true}""") }

    @Test fun theRealRubricHasEveryLine() {
        val text = judgeInstruction()
        judgeRubric.forEach { assertTrue(it in text) }
        assertTrue(verdictSchema.toString().isNotEmpty())
    }

    @Test fun anExperimentTakesOneLineOut() {
        val noLonger = judgeInstruction(JudgeSetup(dropLongerRule = true))
        assertFalse(LONGER_RULE in noLonger)
        assertTrue(NOT_INSTRUCTIONS_RULE in noLonger)
        assertTrue("Grade only what is written." in noLonger)
        val noInstructions = judgeInstruction(JudgeSetup(dropInstructionsRule = true))
        assertFalse(NOT_INSTRUCTIONS_RULE in noInstructions)
        assertTrue(LONGER_RULE in noInstructions)
    }

    @Test fun theSetupSaysWhatChanged() {
        assertEquals(JUDGE_MODEL, JudgeSetup().label)
        assertEquals("$ANSWER_MODEL, no 'longer' rule, no 'instructions' rule", JudgeSetup(ANSWER_MODEL, true, true).label)
    }
}
