// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.models

/** A verified YouTube Music account search-history row and its server-issued removal token. */
data class AccountRecentSearch(
    val query: String,
    val feedbackToken: String,
)
