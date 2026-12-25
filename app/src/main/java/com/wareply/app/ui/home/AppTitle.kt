// The app's name in the top bar.
@file:OptIn(ExperimentalMaterial3Api::class)

package com.wareply.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.wareply.app.R
import com.wareply.app.ui.theme.Space
import com.wareply.app.ui.theme.UiSize
import com.wareply.app.ui.theme.brandGreen

/** The app icon and the name, with "WA" in the brand green. The icon is decorative; the name is read once. */
@Composable
internal fun AppTitle() {
    val name = stringResource(R.string.app_name)
    val green = MaterialTheme.colorScheme.brandGreen
    val title = remember(name, green) {
        buildAnnotatedString {
            if (name.startsWith(BRAND_PREFIX)) {
                withStyle(SpanStyle(color = green, fontWeight = FontWeight.Bold)) { append(BRAND_PREFIX) }
                append(name.removePrefix(BRAND_PREFIX))
            } else {
                append(name)
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.s + Space.xxs)) {
        Image(painterResource(R.drawable.ic_wareply), contentDescription = null, modifier = Modifier.size(UiSize.titleLogo))
        Text(title, fontWeight = FontWeight.SemiBold)
    }
}

private const val BRAND_PREFIX = "WA"
