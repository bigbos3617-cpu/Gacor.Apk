package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DiffEngine
import com.example.data.DiffLineType
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStudioColors

@Composable
fun DiffViewer(
    original: String,
    modified: String,
    label: String? = null,
    modifier: Modifier = Modifier
) {
    val studio = LocalStudioColors.current
    val diff = remember(original, modified) {
        DiffEngine.computeLineDiff(original, modified)
    }

    if (original == modified) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Tidak ada perubahan antara versi GitHub dan editor saat ini.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label ?: "Perbandingan perubahan",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 12.dp)
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "+${diff.additions}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = studio.statusCreated
                )
                Text(
                    text = "-${diff.deletions}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = studio.statusDeleted
                )
                if (diff.truncated) {
                    Text(
                        text = "Ringkasan cepat",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = studio.statusModified
                    )
                }
            }
        }
        HorizontalDivider(color = studio.border)

        val hScroll = rememberScrollState()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(hScroll)
        ) {
            itemsIndexed(diff.lines, key = { idx, _ -> idx }) { _, line ->
                val rowBg: Color
                val textColor: Color
                val gutterColor: Color
                val marker: String
                when (line.type) {
                    DiffLineType.ADD -> {
                        rowBg = studio.diffAddBg
                        textColor = studio.diffAddText
                        gutterColor = studio.diffAddGutter
                        marker = "+"
                    }
                    DiffLineType.REMOVE -> {
                        rowBg = studio.diffRemoveBg
                        textColor = studio.diffRemoveText
                        gutterColor = studio.diffRemoveGutter
                        marker = "-"
                    }
                    DiffLineType.CONTEXT -> {
                        rowBg = Color.Transparent
                        textColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                        gutterColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        marker = " "
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = line.oldLine?.toString().orEmpty(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = gutterColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .width(42.dp)
                            .padding(end = 6.dp)
                    )
                    Text(
                        text = line.newLine?.toString().orEmpty(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = gutterColor,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .width(42.dp)
                            .padding(end = 6.dp)
                    )
                    Text(
                        text = marker,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = gutterColor,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(20.dp)
                    )
                    Text(
                        text = line.text.ifEmpty { " " },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 20.sp,
                        color = textColor,
                        softWrap = false,
                        modifier = Modifier.padding(end = 24.dp)
                    )
                }
            }
        }
    }
}
