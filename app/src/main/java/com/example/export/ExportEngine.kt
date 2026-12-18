package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.editor.FlowchartGeometry
import com.example.model.FlowchartDiagram
import com.example.model.FlowchartNode
import com.example.model.NodeTextAlign
import com.example.model.ShapeType
import com.example.ui.theme.DarkFlowchartColors
import com.example.ui.theme.FlowchartExtendedColors
import com.example.ui.theme.LightFlowchartColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ExportEngine {

    suspend fun exportPngToStream(
        context: Context,
        diagram: FlowchartDiagram,
        useLightPaper: Boolean,
        outputStream: OutputStream,
    ) = withContext(Dispatchers.IO) {
        val bitmap = renderDiagramToBitmap(context, diagram, useLightPaper)
        try {
            outputStream.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun exportPdfToStream(
        context: Context,
        diagram: FlowchartDiagram,
        useLightPaper: Boolean,
        outputStream: OutputStream,
    ) = withContext(Dispatchers.IO) {
        val document = renderDiagramToPdf(context, diagram, useLightPaper)
        try {
            outputStream.use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
    }

    suspend fun createShareUriForPng(
        context: Context,
        diagram: FlowchartDiagram,
        title: String,
        useLightPaper: Boolean,
    ): Uri = withContext(Dispatchers.IO) {
        val file = createExportCacheFile(context, sanitizeFilename(title) + ".png")
        FileOutputStream(file).use { out ->
            val bitmap = renderDiagramToBitmap(context, diagram, useLightPaper)
            try {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            } finally {
                bitmap.recycle()
            }
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun createShareUriForPdf(
        context: Context,
        diagram: FlowchartDiagram,
        title: String,
        useLightPaper: Boolean,
    ): Uri = withContext(Dispatchers.IO) {
        val file = createExportCacheFile(context, sanitizeFilename(title) + ".pdf")
        val document = renderDiagramToPdf(context, diagram, useLightPaper)
        try {
            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun buildShareIntent(uri: Uri, mimeType: String, title: String): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun sanitizeFilename(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._-]+"), "_").trim('_')
        return cleaned.ifEmpty { "flowchart" }
    }

    private fun createExportCacheFile(context: Context, filename: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        return File(dir, filename)
    }

    private fun renderDiagramToBitmap(
        context: Context,
        diagram: FlowchartDiagram,
        useLightPaper: Boolean,
    ): Bitmap {
        val bounds = FlowchartGeometry.computeDiagramBounds(diagram)
        val padding = 56f
        val contentW = max(360f, (bounds?.width ?: 480f) + padding * 2f)
        val contentH = max(280f, (bounds?.height ?: 320f) + padding * 2f)

        val maxSide = 2400f
        val baseScale = 2.5f
        val scale = min(baseScale, min(maxSide / contentW, maxSide / contentH)).coerceAtLeast(1f)

        val bmpW = (contentW * scale).roundToInt().coerceAtLeast(1)
        val bmpH = (contentH * scale).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val colors = if (useLightPaper) LightFlowchartColors else DarkFlowchartColors

        canvas.drawColor(if (useLightPaper) android.graphics.Color.WHITE else colors.canvasBackground.toArgb())
        canvas.save()
        canvas.scale(scale, scale)
        val offsetX = padding - (bounds?.left ?: 0f)
        val offsetY = padding - (bounds?.top ?: 0f)
        canvas.translate(offsetX, offsetY)

        drawDiagramToNativeCanvas(context, canvas, diagram, colors)
        canvas.restore()
        return bitmap
    }

    private fun renderDiagramToPdf(
        context: Context,
        diagram: FlowchartDiagram,
        useLightPaper: Boolean,
    ): PdfDocument {
        val bounds = FlowchartGeometry.computeDiagramBounds(diagram)
        val padding = 48f
        val contentW = max(320f, (bounds?.width ?: 480f) + padding * 2f)
        val contentH = max(240f, (bounds?.height ?: 320f) + padding * 2f)

        // A4 proportions (landscape if diagram is wide, portrait if tall)
        val isLandscape = contentW > contentH
        val pageWidth = if (isLandscape) 842 else 595
        val pageHeight = if (isLandscape) 595 else 842
        val margin = 32f

        val scaleX = (pageWidth - margin * 2f) / contentW
        val scaleY = (pageHeight - margin * 2f) / contentH
        val fitScale = min(scaleX, scaleY).coerceAtMost(1.5f)

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = document.startPage(pageInfo)
        val canvas = page.canvas
        val colors = if (useLightPaper) LightFlowchartColors else DarkFlowchartColors

        canvas.drawColor(if (useLightPaper) android.graphics.Color.WHITE else colors.canvasBackground.toArgb())

        val drawnW = contentW * fitScale
        val drawnH = contentH * fitScale
        val centerOffsetX = (pageWidth - drawnW) / 2f
        val centerOffsetY = (pageHeight - drawnH) / 2f

        canvas.save()
        canvas.translate(centerOffsetX, centerOffsetY)
        canvas.scale(fitScale, fitScale)
        canvas.translate(padding - (bounds?.left ?: 0f), padding - (bounds?.top ?: 0f))

        drawDiagramToNativeCanvas(context, canvas, diagram, colors)
        canvas.restore()

        document.finishPage(page)
        return document
    }

    private fun drawDiagramToNativeCanvas(
        context: Context,
        canvas: Canvas,
        diagram: FlowchartDiagram,
        colors: FlowchartExtendedColors,
    ) {
        val bodyTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.SANS_SERIF

        val monoTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.jetbrains_mono)
        }.getOrNull() ?: Typeface.MONOSPACE

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.connectorStroke.toArgb()
            strokeWidth = 2.4f
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }

        val arrowFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.connectorStroke.toArgb()
            style = Paint.Style.FILL
        }

        val edgeLabelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.edgeLabelBackground.toArgb()
            style = Paint.Style.FILL
        }

        val edgeLabelBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.chromeBorder.toArgb()
            strokeWidth = 1.4f
            style = Paint.Style.STROKE
        }

        val edgeLabelTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.inkPrimary.toArgb()
            textSize = 11.5f
            typeface = Typeface.create(monoTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        val nodeMap = diagram.nodes.associateBy { it.id }

        // Draw edges
        diagram.edges.forEach { edge ->
            val source = nodeMap[edge.sourceNodeId] ?: return@forEach
            val target = nodeMap[edge.targetNodeId] ?: return@forEach
            val hasReverse = diagram.edges.any {
                it.sourceNodeId == edge.targetNodeId && it.targetNodeId == edge.sourceNodeId
            }
            val geom = FlowchartGeometry.computeEdgeGeometry(source, target, hasReverse)
            canvas.drawLine(geom.start.x, geom.start.y, geom.end.x, geom.end.y, linePaint)

            val (p1, p2) = FlowchartGeometry.computeArrowHeadPoints(geom.start, geom.end, 15f)
            val headPath = Path().apply {
                moveTo(geom.end.x, geom.end.y)
                lineTo(p1.x, p1.y)
                lineTo(p2.x, p2.y)
                close()
            }
            canvas.drawPath(headPath, arrowFillPaint)

            if (edge.label.isNotBlank()) {
                val textWidth = edgeLabelTextPaint.measureText(edge.label)
                val fm = edgeLabelTextPaint.fontMetrics
                val textHeight = fm.descent - fm.ascent
                val padH = 9f
                val padV = 4f
                val rect = RectF(
                    geom.midpoint.x - textWidth / 2f - padH,
                    geom.midpoint.y - textHeight / 2f - padV,
                    geom.midpoint.x + textWidth / 2f + padH,
                    geom.midpoint.y + textHeight / 2f + padV,
                )
                canvas.drawRoundRect(rect, 8f, 8f, edgeLabelBgPaint)
                canvas.drawRoundRect(rect, 8f, 8f, edgeLabelBorderPaint)
                val baseline = geom.midpoint.y - (fm.ascent + fm.descent) / 2f
                canvas.drawText(edge.label, geom.midpoint.x, baseline, edgeLabelTextPaint)
            }
        }

        // Draw nodes
        val nodeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.inkPrimary.toArgb()
            textSize = 14f
            typeface = Typeface.create(bodyTypeface, Typeface.NORMAL)
        }

        diagram.nodes.forEach { node ->
            drawNodeToNativeCanvas(canvas, node, colors, nodeTextPaint)
        }
    }

    private fun drawNodeToNativeCanvas(
        canvas: Canvas,
        node: FlowchartNode,
        colors: FlowchartExtendedColors,
        textPaint: TextPaint,
    ) {
        val pair = colors.colorsForShape(node.shapeType)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pair.fill.toArgb()
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = pair.border.toArgb()
            strokeWidth = 2.2f
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
        }

        val left = node.x
        val top = node.y
        val right = node.x + node.width
        val bottom = node.y + node.height

        when (node.shapeType) {
            ShapeType.OVAL -> {
                val rect = RectF(left, top, right, bottom)
                val r = node.height / 2f
                canvas.drawRoundRect(rect, r, r, fillPaint)
                canvas.drawRoundRect(rect, r, r, strokePaint)
            }
            ShapeType.RECTANGLE -> {
                val rect = RectF(left, top, right, bottom)
                canvas.drawRoundRect(rect, 12f, 12f, fillPaint)
                canvas.drawRoundRect(rect, 12f, 12f, strokePaint)
            }
            ShapeType.DIAMOND -> {
                val path = Path().apply {
                    moveTo(left + node.width / 2f, top)
                    lineTo(right, top + node.height / 2f)
                    lineTo(left + node.width / 2f, bottom)
                    lineTo(left, top + node.height / 2f)
                    close()
                }
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }
            ShapeType.PARALLELOGRAM -> {
                val skew = min(22f, node.width * 0.14f)
                val path = Path().apply {
                    moveTo(left + skew, top)
                    lineTo(right, top)
                    lineTo(right - skew, bottom)
                    lineTo(left, bottom)
                    close()
                }
                canvas.drawPath(path, fillPaint)
                canvas.drawPath(path, strokePaint)
            }
            ShapeType.CIRCLE -> {
                val r = min(node.width, node.height) / 2f
                val cx = node.centerX
                val cy = node.centerY
                canvas.drawCircle(cx, cy, r, fillPaint)
                canvas.drawCircle(cx, cy, r, strokePaint)
            }
        }

        if (node.text.isNotBlank()) {
            val horizInset = when (node.shapeType) {
                ShapeType.DIAMOND -> node.width * 0.24f
                ShapeType.PARALLELOGRAM -> node.width * 0.18f
                ShapeType.CIRCLE -> node.width * 0.14f
                else -> 14f
            }
            val availWidth = (node.width - horizInset * 2f).roundToInt().coerceAtLeast(24)
            val alignment = when (node.textAlign) {
                NodeTextAlign.START -> Layout.Alignment.ALIGN_NORMAL
                NodeTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                NodeTextAlign.END -> Layout.Alignment.ALIGN_OPPOSITE
            }
            val staticLayout = StaticLayout.Builder
                .obtain(node.text, 0, node.text.length, textPaint, availWidth)
                .setAlignment(alignment)
                .setIncludePad(false)
                .build()

            canvas.save()
            val textX = left + horizInset
            val textY = top + (node.height - staticLayout.height) / 2f
            canvas.translate(textX, textY)
            staticLayout.draw(canvas)
            canvas.restore()
        }
    }
}
