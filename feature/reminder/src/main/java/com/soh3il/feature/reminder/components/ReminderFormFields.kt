package com.soh3il.feature.reminder.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun ReminderFormFields(
    title: String,
    onTitleChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    titleError: Boolean = false
) {
    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text("عنوان یادآور") },
            placeholder = { Text("مثال: تمدید بیمه ماشین، سالگرد ازدواج...") },
            isError = titleError,
            supportingText = if (titleError) {
                { Text("لطفاً عنوان یادآور را وارد کنید") }
            } else null,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            )
        )

    }
}

@Composable
fun ReminderDescription(description: String, onDescriptionChange: (String) -> Unit) {
    Column {

        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = { Text("توضیحات یا یادداشت (اختیاری)") },
            leadingIcon = {
                Icon(
                    Icons.AutoMirrored.Filled.Notes,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 8,
            shape = MaterialTheme.shapes.medium,
            textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Start),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Default
            )
        )
    }
}
