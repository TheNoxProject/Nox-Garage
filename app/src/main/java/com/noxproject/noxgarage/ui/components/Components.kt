package com.noxproject.noxgarage.ui.components

import com.noxproject.noxgarage.i18n.tr
import com.noxproject.noxgarage.domain.units.Units
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.ui.theme.Charcoal
import com.noxproject.noxgarage.ui.theme.Muted
import java.util.Locale

/** How figures are shown, chosen in Settings. */
val LocalUnits = compositionLocalOf { Units() }

fun Double.fmt(decimals: Int = 1): String = String.format(Locale.US, "%.${decimals}f", this)

@Composable
fun Screen(title: String?, onBack: (() -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (title != null || onBack != null) Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back", "पीछे"))
            }
            if (title != null) Text(
                title.uppercase(), fontSize = 28.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold,
            )
        }
        content()
    }
}

@Composable
fun HudCard(
    modifier: Modifier = Modifier,
    border: Color = MaterialTheme.colorScheme.outline,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        color = Charcoal, shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, border),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            (if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun Readout(label: String, value: String, modifier: Modifier = Modifier, hint: String? = null) {
    Column(modifier) {
        Text(label.uppercase(), color = Muted, fontSize = 11.sp, letterSpacing = 1.sp)
        Text(value, fontSize = 22.sp, fontWeight = FontWeight.Black)
        if (hint != null) Text(hint, color = Muted, fontSize = 11.sp)
    }
}

@Composable
fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    number: Boolean = false,
    modifier: Modifier = Modifier.fillMaxWidth(),
    supporting: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(if (number) v.filter { it.isDigit() || it == '.' } else v) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text),
        supportingText = supporting?.let { { Text(it) } },
        modifier = modifier,
    )
}
