// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.models.response

import kotlinx.serialization.Serializable

@Serializable
data class FeedbackResponse(
    val feedbackResponses: List<Item>? = null,
) {
    @Serializable
    data class Item(
        val isProcessed: Boolean? = null,
    )
}
