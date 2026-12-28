package com.vysio.data.repository

import com.vysio.BuildConfig
import com.vysio.data.model.AiCall
import com.vysio.data.model.Feedback
import com.vysio.data.observe.MeasureLog
import com.vysio.data.observe.RecentCalls
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class AiHealthRepositoryImpl internal constructor(
    private val recent: RecentCalls,
    private val measure: ((Feedback) -> Unit)?,
) : AiHealthRepository {
    @Inject constructor(recent: RecentCalls) : this(recent, if (BuildConfig.MEASURE_ON) MeasureLog()::feedback else null)

    override fun observeCalls(): Flow<List<AiCall>> = recent.all
    override fun observeFeedback(): Flow<List<Feedback>> = recent.allFeedback

    override fun send(feedback: Feedback) {
        recent.add(feedback)
        measure?.invoke(feedback)
    }
}
