// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.models.body

import kotlinx.serialization.Serializable

@Serializable
data class FeedbackBody(
    val feedbackTokens: List<String>,
)
