package com.vysio.data.ai

import com.vysio.data.model.RawBlock
import org.json.JSONArray
import org.json.JSONObject

/**
 * The model's JSON as raw blocks, nothing checked yet. Broken JSON throws JSONException: the caller shows the
 * plain notes list. A block that isn't an object has no type, so the check drops it and counts it.
 */
fun parseScreenBlocks(json: String): List<RawBlock> {
    val list = JSONObject(json).getJSONArray("blocks")
    return List(list.length()) { i -> list.optJSONObject(i)?.toRawBlock() ?: RawBlock(type = "") }
}

private fun JSONObject.toRawBlock() = RawBlock(
    type = optString("type"),
    text = optString("text"),
    noteId = if (has("noteId")) optLong("noteId", -1).takeIf { it >= 0 } else null,
    amount = if (has("amount")) optDouble("amount").takeUnless { it.isNaN() } else null,
    due = optString("due").ifBlank { null },
    items = optJSONArray("items")?.screenTexts().orEmpty(),
    action = optString("action").ifBlank { null },
)

private fun JSONArray.screenTexts(): List<String> = List(length()) { optString(it) }
