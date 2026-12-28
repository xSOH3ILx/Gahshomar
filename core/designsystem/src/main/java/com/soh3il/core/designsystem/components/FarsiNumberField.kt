package com.soh3il.core.designsystem.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.KeyboardType
import com.soh3il.core.designsystem.utils.toEnglishDigits
import com.soh3il.core.designsystem.utils.toPersianDigits

/** Transform each digit separately so the cursor can still land between adjacent digits. */
val PersianDigitOutput = OutputTransformation {
    for (index in 0 until length) {
        val c = asCharSequence()[index]
        if (c in '0'..'9' || c in '٠'..'٩') {
            replace(index, index + 1, c.toString().toEnglishDigits().toPersianDigits())
        }
    }
}

@Composable
fun FarsiNumberField(
    state: TextFieldState,
    label: String,
    maxDigits: Int,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    hint: String? = null,
    shape: Shape = OutlinedTextFieldDefaults.shape
) {
    OutlinedTextField(
        state = state,
        modifier = modifier,
        inputTransformation = remember(maxDigits) {
            InputTransformation {
                if (length > maxDigits || asCharSequence().toString().toEnglishDigits().any { it !in '0'..'9' }) {
                    revertAllChanges()
                }
            }
        },
        outputTransformation = PersianDigitOutput,
        label = { Text(label) },
        isError = isError,
        supportingText = if (hint == null) null else { { Text(hint) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = shape
    )
}
