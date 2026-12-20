// Ported from SMusic (https://github.com/devxrohan/SMusic), GPL-3.0
package com.jin.bitperfect.innertube.models.response

import com.jin.bitperfect.innertube.models.AccountInfo
import com.jin.bitperfect.innertube.models.Runs
import com.jin.bitperfect.innertube.models.Thumbnails
import kotlinx.serialization.Serializable

@Serializable
data class AccountMenuResponse(
    val actions: List<Action>,
) {
    @Serializable
    data class Action(
        val openPopupAction: OpenPopupAction,
    ) {
        @Serializable
        data class OpenPopupAction(
            val popup: Popup,
        ) {
            @Serializable
            data class Popup(
                val multiPageMenuRenderer: MultiPageMenuRenderer,
            ) {
                @Serializable
                data class MultiPageMenuRenderer(
                    val header: Header?,
                ) {
                    @Serializable
                    data class Header(
                        val activeAccountHeaderRenderer: ActiveAccountHeaderRenderer,
                    ) {
                        @Serializable
                        data class ActiveAccountHeaderRenderer(
                            val accountName: Runs,
                            val email: Runs?,
                            val channelHandle: Runs?,
                            val accountPhoto: Thumbnails? = null,
                        ) {
                            fun toAccountInfo(): AccountInfo? {
                                val name = accountName.runs?.firstOrNull()?.text?.takeIf { it.isNotBlank() }
                                    ?: return null
                                return AccountInfo(
                                    name = name,
                                    email = email?.runs?.firstOrNull()?.text?.takeIf { it.isNotBlank() },
                                    channelHandle = channelHandle?.runs?.firstOrNull()?.text?.takeIf { it.isNotBlank() },
                                    photoUrl = accountPhoto?.thumbnails?.maxByOrNull { it.width ?: 0 }?.url,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
