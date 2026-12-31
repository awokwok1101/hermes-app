package com.m57.hermescontrol.ui.chat.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m57.hermescontrol.theme.HermesControlTheme
import com.m57.hermescontrol.theme.ThemePreference
import com.m57.hermescontrol.ui.chat.ChatMessage
import com.m57.hermescontrol.ui.chat.MessageRole
import com.m57.hermescontrol.ui.chat.fullbleed.FullBleedAgentMessage

/** Reference sample response used by the ChatGPT-style renderer preview and CI capture tests. */
internal val ASSISTANT_MARKDOWN_SAMPLE =
    """
    # Apa itu Python?

    Python adalah bahasa pemrograman tingkat tinggi yang dirancang agar mudah dibaca dan digunakan.

    ## 1. Keunggulan Python

    Python memiliki beberapa keunggulan:

    - **Mudah dipelajari** — sintaks sederhana dan mudah dipahami.
    - **Multiplatform** — berjalan di Linux, Windows, dan macOS.
    - **Ekosistem luas** — memiliki banyak library dan framework.

    ## 2. Contoh kode

    ```python
    def hello():
        print("Hello World")

    hello()
    ```

    ## 3. Perbandingan

    | Bahasa | Tingkat kesulitan |
    | --- | --- |
    | Python | Mudah |
    | Java | Menengah |
    | C++ | Sulit |

    > **Kesimpulan**
    > Python cocok untuk pemula maupun developer profesional karena fleksibilitas dan ekosistemnya.
    """.trimIndent()

/** Stateless preview of the redesigned assistant renderer; render headless with android-cli preview. */
@Preview(name = "Assistant markdown dark", widthDp = 360, heightDp = 1200, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AssistantMarkdownPreview() {
    HermesControlTheme(themePreference = ThemePreference.DARK) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier =
                    Modifier
                        .width(360.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
            ) {
                FullBleedAgentMessage(
                    message =
                        ChatMessage(
                            id = "preview-assistant",
                            role = MessageRole.ASSISTANT,
                            content = ASSISTANT_MARKDOWN_SAMPLE,
                        ),
                    onToggleSpeak = {},
                    onReply = {},
                    onBranch = {},
                )
            }
        }
    }
}
