package com.vysio.data.ai

import com.vysio.data.model.ModelAnswer
import com.vysio.data.model.ModelCitation
import org.json.JSONObject

/** Gemini's JSON → [ModelAnswer]. Missing citations mean none; anything else malformed throws JSONException. */
fun parseAnswer(json: String): ModelAnswer {
    val o = JSONObject(json)
    val list = o.optJSONArray("citations")
    val citations = List(list?.length() ?: 0) { list!!.getJSONObject(it) }
        .map { ModelCitation(it.getInt("source"), it.getString("quote")) }
    return ModelAnswer(o.getBoolean("found"), o.optString("answer"), citations)
}
