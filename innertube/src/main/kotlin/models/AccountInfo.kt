// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.models

data class AccountInfo(
    val name: String,
    val email: String?,
    val channelHandle: String?,
    val photoUrl: String? = null,
)
