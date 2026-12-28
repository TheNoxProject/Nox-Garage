package com.noxproject.noxgarage.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.noxproject.noxgarage.i18n.Lang

/** Each language is named in its own script, so it can be found from either side. */
@Composable
fun LanguagePicker(onPick: (Boolean) -> Unit) {
    Text("Language / भाषा", fontSize = 14.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(!Lang.hindi, { onPick(false) }, { Text("English") })
        FilterChip(Lang.hindi, { onPick(true) }, { Text("हिंदी") })
    }
}
