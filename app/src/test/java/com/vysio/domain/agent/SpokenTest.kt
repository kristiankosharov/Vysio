package com.vysio.domain.agent

import org.junit.Assert.assertEquals
import org.junit.Test

class SpokenTest {
    @Test fun answerIsSaidAsIs() = assertEquals("Friday at nine.", Step.Answer("Friday at nine.", emptyList(), 1, 10).spoken())
    @Test fun aStopIsSaidOutLoud() = assertEquals("I stopped. Token limit reached (41000)", Step.Stopped("Token limit reached (41000)", emptyList()).spoken())
    @Test fun middleStepsSayNothing() = assertEquals("", Step.Calling("listTasks", emptyMap()).spoken())
}
