// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.models.response

import com.jin.bitperfect.innertube.models.SearchSuggestionsSectionRenderer
import kotlinx.serialization.Serializable

@Serializable
data class GetSearchSuggestionsResponse(
    val contents: List<Content>? = null,
) {
    @Serializable
    data class Content(
        val searchSuggestionsSectionRenderer: SearchSuggestionsSectionRenderer? = null,
    )
}
