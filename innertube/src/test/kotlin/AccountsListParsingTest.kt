// GPL-3.0
package com.jin.bitperfect.innertube

import com.jin.bitperfect.innertube.models.response.AccountsListResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountsListParsingTest {
    @Test
    fun extractsEmailFromGoogleAccountHeader() {
        val fixture = """
        {
          "actions": [{
            "getMultiPageMenuAction": {
              "menu": {
                "multiPageMenuRenderer": {
                  "sections": [{
                    "accountSectionListRenderer": {
                      "header": {
                        "googleAccountHeaderRenderer": {
                          "email": { "runs": [{ "text": "fixture@example.invalid" }] }
                        }
                      }
                    }
                  }]
                }
              }
            }
          }]
        }
        """.trimIndent()
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val response = json.decodeFromString<AccountsListResponse>(fixture)
        val email = response.actions.orEmpty()
            .firstNotNullOfOrNull { action ->
                action.getMultiPageMenuAction?.menu?.multiPageMenuRenderer?.sections.orEmpty()
                    .firstNotNullOfOrNull { section ->
                        section.accountSectionListRenderer?.header
                            ?.googleAccountHeaderRenderer?.email
                            ?.runs?.firstOrNull()?.text
                    }
            }
        assertEquals("fixture@example.invalid", email)
    }
}
