package io.github.cryptorodeo.bouncer.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import io.github.cryptorodeo.bouncer.otp.StoredAccount

@Composable
fun Paragraph(text: String) {
    LightText(
        text = text,
        variant = LightTextVariant.Copy,
        modifier = Modifier.padding(vertical = 0.5f.gridUnitsAsDp()),
    )
}

@Composable
fun MenuRow(text: String, onClick: () -> Unit) {
    LightText(
        text = text,
        variant = LightTextVariant.Copy,
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable { onClick() }
            .padding(vertical = 0.75f.gridUnitsAsDp()),
    )
}

@Composable
fun AccountListRow(account: StoredAccount, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .lightClickable { onClick() }
            .padding(vertical = 0.75f.gridUnitsAsDp()),
    ) {
        LightText(
            text = account.issuer.ifBlank { "Unknown" },
            variant = LightTextVariant.Copy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        LightText(
            text = "(${account.label.ifBlank { "—" }})",
            variant = LightTextVariant.Copy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A labelled value that opens the system text editor when tapped. */
@Composable
fun SimpleLightScreen<*>.TextFieldRow(
    label: String,
    value: String,
    placeholder: String,
    password: Boolean = false,
    onChange: (String) -> Unit,
) {
    LightTextField(
        label = label,
        value = if (password) "•".repeat(value.length) else value,
        placeholder = placeholder,
        onClick = {
            editText(
                title = label.removeSuffix(":"),
                text = value,
                singleLine = true,
                autoCapitalize = false,
                password = password,
            ) { result ->
                if (result is LightTextEditResult.Submitted) onChange(result.text)
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 0.5f.gridUnitsAsDp()),
    )
}
