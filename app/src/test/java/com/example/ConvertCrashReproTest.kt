package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.mutableStateOf
import com.example.data.local.PapyrionUserSettings
import com.example.ui.screens.ConvertScreen
import com.example.ui.theme.PapyrionTheme
import com.example.ui.viewmodel.ConversionState
import com.example.ui.viewmodel.ConverterUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ConvertCrashReproTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun transitionFromStreamingToCompleted_doesNotCrash() {
        val sampleMarkdown = """
            ---
            title: RC Transient Analysis
            subject: EEE 201
            topic: circuits
            tags: [circuits, rc, transient]
            ---

            # RC Transient Analysis

            Given a series RC circuit with ${'$'}R = 10\,\text{k}\Omega${'$'} and ${'$'}C = 4.7\,\mu\text{F}${'$'}:

            $$
            v_c(t) = V_s (1 - e^{-t/RC})
            $$

            ### Visual Spec: RC Step Circuit
            - **Type:** Circuit
            - **Components & Values:** R1 = 10 kΩ, C1 = 4.7 µF
            - **Connections & Directions:** Voltage source connected in series with R1 and C1.

            > [!NOTE]
            > Time constant τ = RC = 47 ms.

            ```c
            int main() {
                printf("hi\n");
                return 0;
            }
            ```

            > [!TIP] Code Notes & Fixes
            > Missing #include <stdio.h>.

            | t | vc(t) |
            | --- | --- |
            | 0 | 0 V |
            | τ | 0.632 Vs |

            <details>
            <summary>Rough Work & Revisions</summary>
            Crossed out 10 * 4.7 = 470, corrected to 47 ms.
            </details>

            - First bullet
              - Nested bullet
            1. Ordered item
            [? unclear symbol]
        """.trimIndent()

        val uiState = mutableStateOf(ConverterUiState(conversionState = ConversionState.Idle))

        composeRule.setContent {
            PapyrionTheme {
                ConvertScreen(
                    uiState = uiState.value,
                    settings = PapyrionUserSettings(),
                    onRemovePage = {},
                    onUpdateExtraText = {},
                    onToggleChip = {},
                    onConvert = {},
                    onCancelConversion = {},
                    onClearInputs = {},
                    onSaveNote = { _, _, _ -> },
                    onDismissBanner = {}
                )
            }
        }

        composeRule.runOnIdle {
            uiState.value = uiState.value.copy(conversionState = ConversionState.Connecting)
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            uiState.value = uiState.value.copy(
                conversionState = ConversionState.Streaming("# RC Transient\n\nStreaming...")
            )
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            uiState.value = uiState.value.copy(
                conversionState = ConversionState.Completed(sampleMarkdown)
            )
        }
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()
    }
}
