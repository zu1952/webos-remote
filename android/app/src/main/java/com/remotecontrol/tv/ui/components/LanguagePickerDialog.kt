package com.remotecontrol.tv.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.remotecontrol.tv.R
import com.remotecontrol.tv.core.i18n.AppLanguage
import com.remotecontrol.tv.core.i18n.AppLocaleManager

@Composable
fun LanguagePickerDialog(
    currentLanguage: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    val systemResolvedLabel = when (
        AppLocaleManager.resolveEffectiveTag(
            AppLanguage.SYSTEM,
            AppLocaleManager.systemLanguageTag()
        )
    ) {
        "ru" -> stringResource(R.string.language_russian)
        "fr" -> stringResource(R.string.language_french)
        "es" -> stringResource(R.string.language_spanish)
        "de" -> stringResource(R.string.language_german)
        "ar-AE" -> stringResource(R.string.language_arabic)
        "zh-Hant" -> stringResource(R.string.language_chinese_traditional)
        "ko" -> stringResource(R.string.language_korean)
        "ja" -> stringResource(R.string.language_japanese)
        else -> stringResource(R.string.language_english)
    }

    val options = listOf(
        Triple(
            AppLanguage.SYSTEM,
            stringResource(R.string.language_system),
            stringResource(R.string.language_system_subtitle, systemResolvedLabel)
        ),
        Triple(
            AppLanguage.EN,
            stringResource(R.string.language_english),
            null
        ),
        Triple(
            AppLanguage.RU,
            stringResource(R.string.language_russian),
            null
        ),
        Triple(
            AppLanguage.FR,
            stringResource(R.string.language_french),
            null
        ),
        Triple(
            AppLanguage.ES,
            stringResource(R.string.language_spanish),
            null
        ),
        Triple(
            AppLanguage.DE,
            stringResource(R.string.language_german),
            null
        ),
        Triple(
            AppLanguage.AR,
            stringResource(R.string.language_arabic),
            null
        ),
        Triple(
            AppLanguage.ZH_HANT,
            stringResource(R.string.language_chinese_traditional),
            null
        ),
        Triple(
            AppLanguage.KO,
            stringResource(R.string.language_korean),
            null
        ),
        Triple(
            AppLanguage.JA,
            stringResource(R.string.language_japanese),
            null
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                options.forEach { (language, title, subtitle) ->
                    val isSelected = language == currentLanguage
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onDismiss()
                                onSelect(language)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    onDismiss()
                                    onSelect(language)
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                )
                                if (!subtitle.isNullOrBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
