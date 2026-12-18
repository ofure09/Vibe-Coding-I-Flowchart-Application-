package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ShapeType
import com.example.ui.theme.LocalFlowchartColors

@Composable
fun LeftShapeRail(
    isArrowToolActive: Boolean,
    onAddShapeTap: (ShapeType) -> Unit,
    onDragStart: (ShapeType, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onToggleArrowTool: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current

    Surface(
        modifier = modifier
            .width(156.dp)
            .fillMaxHeight(),
        color = extColors.chromeSurface,
        tonalElevation = 1.dp,
    ) {
        Row(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "SYMBOLS",
                    style = MaterialTheme.typography.labelSmall,
                    color = extColors.inkSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                ShapeType.entries.forEach { shape ->
                    SidebarShapeItem(
                        shapeType = shape,
                        onTap = { onAddShapeTap(shape) },
                        onDragStart = { rootPos -> onDragStart(shape, rootPos) },
                        onDragMove = onDragMove,
                        onDragEnd = onDragEnd,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "CONNECT",
                    style = MaterialTheme.typography.labelSmall,
                    color = extColors.inkSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                SidebarArrowToolItem(
                    isActive = isArrowToolActive,
                    onClick = onToggleArrowTool,
                )

                Text(
                    text = "Tap to add or hold & drag to canvas",
                    style = MaterialTheme.typography.bodySmall,
                    color = extColors.inkSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(extColors.chromeBorder),
            )
        }
    }
}

@Composable
private fun SidebarShapeItem(
    shapeType: ShapeType,
    onTap: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    val extColors = LocalFlowchartColors.current
    var itemRootOffset by remember { mutableStateOf(Offset.Zero) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                itemRootOffset = coords.positionInRoot()
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onTap)
            .pointerInput(shapeType) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        onDragStart(itemRootOffset + localOffset)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        onDragMove(itemRootOffset + change.position)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                )
            }
            .testTag("palette_shape_${shapeType.name.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, extColors.chromeBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MiniShapeIcon(shapeType = shapeType, modifier = Modifier.size(28.dp))
            Text(
                text = shapeType.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = extColors.inkPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SidebarArrowToolItem(
    isActive: Boolean,
    onClick: () -> Unit,
) {
    val extColors = LocalFlowchartColors.current
    val bg = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    }
    val borderColor = if (isActive) extColors.selectionAccent else extColors.chromeBorder

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("palette_tool_arrow"),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(if (isActive) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = stringResource(R.string.tool_arrow),
                tint = if (isActive) extColors.selectionAccent else extColors.inkPrimary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.tool_arrow),
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) extColors.selectionAccent else extColors.inkPrimary,
            )
        }
    }
}

@Composable
fun BottomShapeDock(
    isArrowToolActive: Boolean,
    onAddShapeTap: (ShapeType) -> Unit,
    onToggleArrowTool: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .background(extColors.chromeSurface)
            .navigationBarsPadding(),
        color = extColors.chromeSurface,
        tonalElevation = 2.dp,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(extColors.chromeBorder),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShapeType.entries.forEach { shape ->
                    val shortLabel = when (shape) {
                        ShapeType.OVAL -> "Start"
                        ShapeType.RECTANGLE -> "Process"
                        ShapeType.DIAMOND -> "Decision"
                        ShapeType.PARALLELOGRAM -> "I / O"
                        ShapeType.CIRCLE -> "Link"
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onAddShapeTap(shape) }
                            .testTag("palette_shape_${shape.name.lowercase()}"),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, extColors.chromeBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            MiniShapeIcon(shapeType = shape, modifier = Modifier.size(22.dp))
                            Text(
                                text = shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = extColors.inkPrimary,
                            )
                        }
                    }
                }

                // Arrow connect tool
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleArrowTool)
                        .testTag("palette_tool_arrow"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isArrowToolActive) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    },
                    border = BorderStroke(
                        width = if (isArrowToolActive) 1.5.dp else 1.dp,
                        color = if (isArrowToolActive) extColors.selectionAccent else extColors.chromeBorder,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = stringResource(R.string.tool_arrow),
                            tint = if (isArrowToolActive) extColors.selectionAccent else extColors.inkPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.tool_arrow),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isArrowToolActive) extColors.selectionAccent else extColors.inkPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MiniShapeIcon(
    shapeType: ShapeType,
    modifier: Modifier = Modifier,
) {
    val extColors = LocalFlowchartColors.current
    val pair = extColors.colorsForShape(shapeType)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()

        when (shapeType) {
            ShapeType.OVAL -> {
                val top = h * 0.2f
                val boxH = h * 0.6f
                drawRoundRect(
                    color = pair.fill,
                    topLeft = Offset(1f, top),
                    size = Size(w - 2f, boxH),
                    cornerRadius = CornerRadius(boxH / 2f, boxH / 2f),
                )
                drawRoundRect(
                    color = pair.border,
                    topLeft = Offset(1f, top),
                    size = Size(w - 2f, boxH),
                    cornerRadius = CornerRadius(boxH / 2f, boxH / 2f),
                    style = Stroke(width = stroke),
                )
            }
            ShapeType.RECTANGLE -> {
                val top = h * 0.16f
                val boxH = h * 0.68f
                drawRoundRect(
                    color = pair.fill,
                    topLeft = Offset(1f, top),
                    size = Size(w - 2f, boxH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
                drawRoundRect(
                    color = pair.border,
                    topLeft = Offset(1f, top),
                    size = Size(w - 2f, boxH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(width = stroke),
                )
            }
            ShapeType.DIAMOND -> {
                val path = Path().apply {
                    moveTo(w / 2f, 1f)
                    lineTo(w - 1f, h / 2f)
                    lineTo(w / 2f, h - 1f)
                    lineTo(1f, h / 2f)
                    close()
                }
                drawPath(path = path, color = pair.fill)
                drawPath(path = path, color = pair.border, style = Stroke(width = stroke, join = StrokeJoin.Round))
            }
            ShapeType.PARALLELOGRAM -> {
                val skew = w * 0.2f
                val top = h * 0.18f
                val bottom = h * 0.82f
                val path = Path().apply {
                    moveTo(skew, top)
                    lineTo(w - 1f, top)
                    lineTo(w - skew, bottom)
                    lineTo(1f, bottom)
                    close()
                }
                drawPath(path = path, color = pair.fill)
                drawPath(path = path, color = pair.border, style = Stroke(width = stroke, join = StrokeJoin.Round))
            }
            ShapeType.CIRCLE -> {
                val r = minOf(w, h) * 0.42f
                val center = Offset(w / 2f, h / 2f)
                drawCircle(color = pair.fill, radius = r, center = center)
                drawCircle(color = pair.border, radius = r, center = center, style = Stroke(width = stroke))
            }
        }
    }
}
