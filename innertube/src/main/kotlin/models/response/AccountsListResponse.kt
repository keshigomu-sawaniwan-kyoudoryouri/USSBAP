// GPL-3.0
package com.jin.bitperfect.innertube.models.response

import com.jin.bitperfect.innertube.models.Runs
import kotlinx.serialization.Serializable

/**
 * Minimal model for `account/accounts_list`, used only to look up the Google
 * account email when `account/account_menu` omits it. The email lives in
 * sections[].accountSectionListRenderer.header.googleAccountHeaderRenderer.
 */
@Serializable
data class AccountsListResponse(
    val actions: List<Action>? = null,
) {
    @Serializable
    data class Action(
        val getMultiPageMenuAction: GetMultiPageMenuAction? = null,
    ) {
        @Serializable
        data class GetMultiPageMenuAction(
            val menu: Menu? = null,
        ) {
            @Serializable
            data class Menu(
                val multiPageMenuRenderer: MultiPageMenuRenderer? = null,
            ) {
                @Serializable
                data class MultiPageMenuRenderer(
                    val sections: List<Section>? = null,
                ) {
                    @Serializable
                    data class Section(
                        val accountSectionListRenderer: AccountSectionListRenderer? = null,
                    ) {
                        @Serializable
                        data class AccountSectionListRenderer(
                            val header: Header? = null,
                        ) {
                            @Serializable
                            data class Header(
                                val googleAccountHeaderRenderer: GoogleAccountHeaderRenderer? = null,
                            ) {
                                @Serializable
                                data class GoogleAccountHeaderRenderer(
                                    val email: Runs? = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
