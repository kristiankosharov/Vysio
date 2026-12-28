package com.vysio.ui.snap

import com.vysio.data.model.PhotoError

fun PhotoError.message(): String = when (this) {
    PhotoError.NOT_A_PHOTO -> "That file isn't a photo I can open."
    PhotoError.CANT_OPEN -> "I couldn't open that photo. Please pick it again."
    PhotoError.QUOTA -> "Too many photos for now. Try again in a minute."
    PhotoError.BLOCKED -> "Gemini refused to read this photo."
    PhotoError.SERVICE -> "Gemini couldn't read it. Check your connection and try again."
    PhotoError.GARBLED -> "Gemini's answer came back garbled. Try again."
    PhotoError.BUDGET -> "You've used today's AI budget. It resets tomorrow."
    PhotoError.UNKNOWN -> "Something went wrong reading the photo."
}
