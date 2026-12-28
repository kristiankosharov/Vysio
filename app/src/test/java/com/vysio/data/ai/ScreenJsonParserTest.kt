package com.vysio.data.ai

import com.vysio.data.model.RawBlock
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ScreenJsonParserTest {
    @Test fun readsEveryField() {
        val blocks = parseScreenBlocks(
            """{"blocks":[{"type":"bill","noteId":1,"amount":99999,"due":"2026-12-18"},
               {"type":"checklist","text":"Buy","items":["milk","eggs"]},{"type":"action","noteId":3,"action":"ADD_TASK"},
               {"type":"heading","text":"This week"}]}""",
        )
        assertEquals(RawBlock("bill", noteId = 1, amount = 99999.0, due = "2026-12-18"), blocks[0])
        assertEquals(listOf("milk", "eggs"), blocks[1].items)
        assertEquals("ADD_TASK", blocks[2].action)
        assertEquals(RawBlock("heading", "This week"), blocks[3])
    }

    @Test fun aBlockThatIsNotAnObjectHasNoType() {
        assertEquals(listOf(RawBlock(""), RawBlock("line", "Hi")), parseScreenBlocks("""{"blocks":["video",{"type":"line","text":"Hi"}]}"""))
    }

    @Test fun badJsonThrows() {
        assertThrows(JSONException::class.java) { parseScreenBlocks("""{"blocks": [{"type": "heading", """) }
        assertThrows(JSONException::class.java) { parseScreenBlocks("""{"screen": []}""") }
        assertThrows(JSONException::class.java) { parseScreenBlocks("") }
    }
}
