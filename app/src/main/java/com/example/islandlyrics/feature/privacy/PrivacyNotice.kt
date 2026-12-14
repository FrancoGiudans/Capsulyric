/*
 *
 *  * Copyright (c) 2026 FrancoGiudans
 *  *
 *  * This file is part of Capsulyric.
 *  *
 *  * Capsulyric is free software: you can redistribute it and/or modify
 *  * it under the terms of the GNU General Public License as published by
 *  * the Free Software Foundation, either version 3 of the License, or
 *  * (at your option) any later version.
 *  *
 *  * Capsulyric is distributed in the hope that it will be useful,
 *  * but WITHOUT ANY WARRANTY; without even the implied warranty of
 *  * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 *  * GNU General Public License for more details.
 *  *
 *  * You should have received a copy of the GNU General Public License
 *  * along with Capsulyric. If not, see <https://www.gnu.org/licenses/>.
 *
 *
 */

package com.example.islandlyrics.feature.privacy

import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.unit.dp
import com.example.islandlyrics.R
import com.example.islandlyrics.ui.miuix.blur.MiuixBlurDialog
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val PRIVACY_POLICY_URL = "https://github.com/FrancoGiudans/Capsulyric/blob/main/docs/PRIVACY.md"

@Composable
internal fun privacyNoticeText(): AnnotatedString {
    val html = stringResource(R.string.oobe_privacy_summary)
    return remember(html) { AnnotatedString.fromHtml(html) }
}

@Composable
internal fun privacyPolicyAction(): () -> Unit {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val openLinkFailed = stringResource(R.string.community_dialog_open_failed)

    return {
        try {
            uriHandler.openUri(PRIVACY_POLICY_URL)
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, openLinkFailed, Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
internal fun MiuixPrivacyNoticeDialog(show: Boolean, onDismiss: () -> Unit) {
    val openPolicy = privacyPolicyAction()
    MiuixBlurDialog(
        show = show,
        title = stringResource(R.string.oobe_privacy_title),
        onDismissRequest = onDismiss
    ) {
        val notice = privacyNoticeText()
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = notice,
                    color = MiuixTheme.colorScheme.onSurface,
                    style = MiuixTheme.textStyles.body2
                )
                TextButton(
                    text = stringResource(R.string.oobe_privacy_full_policy),
                    onClick = openPolicy,
                    modifier = Modifier.fillMaxWidth(),
                    minHeight = 48.dp,
                    colors = ButtonDefaults.textButtonColors(
                        color = Color.Transparent,
                        textColor = MiuixTheme.colorScheme.primary
                    )
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                text = stringResource(R.string.oobe_privacy_close),
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                minHeight = 48.dp
            )
        }
    }
}
