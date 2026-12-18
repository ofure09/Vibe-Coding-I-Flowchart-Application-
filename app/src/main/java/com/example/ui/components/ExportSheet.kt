package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalFlowchartColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportBottomSheet(
    projectTitle: String,
    isDarkMode: Boolean,
    onDismiss: () -> Unit,
    onSavePng: (useLightPaper: Boolean) -> Unit,
    onSharePng: (useLightPaper: Boolean) -> Unit,
    onSavePdf: (useLightPaper: Boolean) -> Unit,
    onSharePdf: (useLightPaper: Boolean) -> Unit,
) {
    val extColors = LocalFlowchartColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var useLightPaper by remember(isDarkMode) { mutableStateOf(true) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extColors.chromeSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.export_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = extColors.inkPrimary,
                )
                Text(
                    text = projectTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = extColors.inkSecondary,
                )
            }

            if (isDarkMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, extColors.chromeBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Clean white paper background",
                                style = MaterialTheme.typography.labelLarge,
                                color = extColors.inkPrimary,
                            )
                            Text(
                                text = "Recommended for printing and assignments",
                                style = MaterialTheme.typography.bodySmall,
                                color = extColors.inkSecondary,
                            )
                        }
                        Switch(
                            checked = useLightPaper,
                            onCheckedChange = { useLightPaper = it },
                        )
                    }
                }
            }

            ExportOptionCard(
                icon = Icons.Outlined.Image,
                title = stringResource(R.string.export_png),
                subtitle = "High-resolution crisp image for slides & documents",
                saveTag = "export_save_png_button",
                shareTag = "export_share_png_button",
                onSave = { onSavePng(useLightPaper) },
                onShare = { onSharePng(useLightPaper) },
            )

            ExportOptionCard(
                icon = Icons.Outlined.PictureAsPdf,
                title = stringResource(R.string.export_pdf),
                subtitle = "Print-ready vector PDF page scaled cleanly",
                saveTag = "export_save_pdf_button",
                shareTag = "export_share_pdf_button",
                onSave = { onSavePdf(useLightPaper) },
                onShare = { onSharePdf(useLightPaper) },
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ExportOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    saveTag: String,
    shareTag: String,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    val extColors = LocalFlowchartColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, extColors.chromeBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = extColors.selectionAccent,
                    modifier = Modifier.size(24.dp),
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = extColors.inkPrimary,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = extColors.inkSecondary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onSave,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(saveTag),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SaveAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.export_save_device))
                }
                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag(shareTag),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.export_share))
                }
            }
        }
    }
}
