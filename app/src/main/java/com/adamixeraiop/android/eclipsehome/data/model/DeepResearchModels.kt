package com.adamixeraiop.android.eclipsehome.data.model

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

@Keep
@Serializable
data class DeepResearchSource(
    val title: String = "",
    val url: String = "",
    val domain: String = "",
    val siteSummary: String = ""
)

data class DeepResearchResult(
    val reportText: String,
    val sources: List<DeepResearchSource> = emptyList()
)
