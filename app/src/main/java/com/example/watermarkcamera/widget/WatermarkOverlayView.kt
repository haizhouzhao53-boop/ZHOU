package com.example.watermarkcamera.widget

import android.content.Context
import android.graphics.*
import android.text.TextPaint
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

data class WatermarkData(
    val logoBitmap: Bitmap? = null,
    val projectTitle: String = "珠光产业新空间",
    val projectSubTitle: String = "（富山5.0）",
    val logoSubText: String = "世联资管",
    val timeText: String = "2026.12.09 09:25",
    val remarkText: String = "D公服东南侧水管井插销坏",
    val footerLocation: String = "富山工业城",
    val footerBadge: String = "团队专属",
    val antiFakeCode: String = "GB9Y1Y61H22ENG"
)

class WatermarkOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var watermarkData: WatermarkData = WatermarkData()
        set(value) {
            field = value
            invalidate()
        }

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        WatermarkCoreDrawer.drawOnCanvas(canvas, width.toFloat(), height.toFloat(), watermarkData)
    }
}

object WatermarkCoreDrawer {

    fun drawToBitmap(source: Bitmap, data: WatermarkData): Bitmap {
        val result = if (source.isMutable) source else source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        drawOnCanvas(canvas, result.width.toFloat(), result.height.toFloat(), data)
        return result
    }

    fun drawOnCanvas(canvas: Canvas, canvasW: Float, canvasH: Float, data: WatermarkData) {
        val baseScale = max(canvasW, canvasH) / 1920f
        drawBottomRightBrand(canvas, canvasW, canvasH, baseScale, data.antiFakeCode)
        drawBottomLeftCard(canvas, canvasW, canvasH, baseScale, data)
    }

    private fun drawBottomRightBrand(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        scale: Float,
        antiFakeCode: String
    ) {
        val marginRight = 28f * scale
        val marginBottom = 22f * scale

        fun applyNaturalShadow(paint: Paint) {
            paint.setShadowLayer(2.5f * scale, 0f, 1.2f * scale, Color.argb(115, 0, 0, 0))
        }

        // 1. 第三行：防伪 GB9Y1Y61H22ENG (斜体白色)
        val codePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.argb(242, 255, 255, 255)
            textSize = 18.5f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            letterSpacing = 0.03f
            applyNaturalShadow(this)
        }
        val codeFullText = "防伪 $antiFakeCode"
        val codeWidth = codePaint.measureText(codeFullText)
        val codeBaselineY = canvasH - marginBottom
        val codeStartX = canvasW - marginRight - codeWidth
        canvas.drawText(codeFullText, codeStartX, codeBaselineY, codePaint)

        // 2. 第二行：相机 + [真实可验]
        val line2BottomY = codeBaselineY - 24f * scale
        val badgeText = "真实可验"
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.argb(245, 255, 255, 255)
            textSize = 23f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.04f
            applyNaturalShadow(this)
        }
        val badgeTextWidth = badgeTextPaint.measureText(badgeText)
        val badgePadH = 7f * scale
        val badgeW = badgeTextWidth + badgePadH * 2
        val badgeH = 29f * scale

        val rightAlignX = canvasW - marginRight - 2f * scale
        val badgeRight = rightAlignX
        val badgeLeft = badgeRight - badgeW
        val badgeBottom = line2BottomY + 4f * scale
        val badgeTop = badgeBottom - badgeH

        val badgeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(115, 255, 255, 255)
            style = Paint.Style.FILL
        }
        val badgeRect = RectF(badgeLeft, badgeTop, badgeRight, badgeBottom)
        canvas.drawRoundRect(badgeRect, 3.5f * scale, 3.5f * scale, badgeBgPaint)

        val badgeTextMetrics = badgeTextPaint.fontMetrics
        val badgeTextY = badgeRect.centerY() - (badgeTextMetrics.ascent + badgeTextMetrics.descent) / 2f
        canvas.drawText(badgeText, badgeLeft + badgePadH, badgeTextY, badgeTextPaint)

        val cameraText = "相机"
        val cameraPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.argb(242, 255, 255, 255)
            textSize = 25f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.05f
            applyNaturalShadow(this)
        }
        val cameraWidth = cameraPaint.measureText(cameraText)
        val cameraX = badgeLeft - 8f * scale - cameraWidth
        canvas.drawText(cameraText, cameraX, badgeTextY, cameraPaint)

        // 3. 第一行：今日水印（“今”字黄色短横）
        val line1BaselineY = badgeTop - 10f * scale
        val titleText = "今日水印"
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.argb(245, 255, 255, 255)
            textSize = 42f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.06f
            applyNaturalShadow(this)
        }
        val titleWidth = titlePaint.measureText(titleText)
        val titleX = rightAlignX - titleWidth
        canvas.drawText(titleText, titleX, line1BaselineY, titlePaint)

        val singleCharW = titlePaint.measureText("今")
        val yellowDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5C342")
            style = Paint.Style.FILL
        }
        val dotCenterX = titleX + singleCharW * 0.50f
        val dotCenterY = line1BaselineY - titlePaint.textSize * 0.44f
        val dotHalfW = singleCharW * 0.13f
        val dotHalfH = titlePaint.textSize * 0.042f
        val dotRect = RectF(
            dotCenterX - dotHalfW,
            dotCenterY - dotHalfH,
            dotCenterX + dotHalfW,
            dotCenterY + dotHalfH
        )
        canvas.drawRoundRect(dotRect, dotHalfH, dotHalfH, yellowDotPaint)
    }

    private fun drawBottomLeftCard(
        canvas: Canvas,
        canvasW: Float,
        canvasH: Float,
        scale: Float,
        data: WatermarkData
    ) {
        val marginLeft = 26f * scale
        val marginBottom = 26f * scale
        val cardWidth = 530f * scale
        val cornerRadius = 10f * scale

        val headerHeight = 112f * scale
        val bodyHeight = 84f * scale
        val footerHeight = 36f * scale
        val totalHeight = headerHeight + bodyHeight + footerHeight

        val cardLeft = marginLeft
        val cardBottom = canvasH - marginBottom
        val cardTop = cardBottom - totalHeight
        val cardRight = cardLeft + cardWidth

        val cardRect = RectF(cardLeft, cardTop, cardRight, cardBottom)
        val clipPath = Path().apply {
            addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW)
        }

        val saveCount = canvas.save()
        canvas.clipPath(clipPath)

        // 顶部区域
        val logoBoxWidth = 114f * scale
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawRect(cardLeft, cardTop, cardLeft + logoBoxWidth, cardTop + headerHeight, whitePaint)

        val coralRedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D96262")
            style = Paint.Style.FILL
        }
        canvas.drawRect(cardLeft + logoBoxWidth, cardTop, cardRight, cardTop + headerHeight, coralRedPaint)

        // 如果传入外部 Logo 则画外部图，否则程序化高精矢量绘制“世联资管”红椭圆双竖线标志
        if (data.logoBitmap != null) {
            val iconSize = 54f * scale
            val iconLeft = cardLeft + (logoBoxWidth - iconSize) / 2f
            val iconTop = cardTop + 16f * scale
            val dstRect = RectF(iconLeft, iconTop, iconLeft + iconSize, iconTop + iconSize)
            canvas.drawBitmap(data.logoBitmap, null, dstRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        } else {
            drawDefaultCorporateLogo(canvas, cardLeft + logoBoxWidth / 2f, cardTop + 43f * scale, 26f * scale)
        }

        val logoSubPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4A4A4A")
            textSize = 15f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(data.logoSubText, cardLeft + logoBoxWidth / 2f, cardTop + headerHeight - 14f * scale, logoSubPaint)

        val headerTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 27f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleStartX = cardLeft + logoBoxWidth + 24f * scale
        canvas.drawText(data.projectTitle, titleStartX, cardTop + 48f * scale, headerTitlePaint)
        canvas.drawText(data.projectSubTitle, titleStartX, cardTop + 86f * scale, headerTitlePaint)

        // 中间半透明磨砂信息区
        val bodyTop = cardTop + headerHeight
        val bodyBottom = bodyTop + bodyHeight
        val frostedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(198, 255, 255, 255)
            style = Paint.Style.FILL
        }
        canvas.drawRect(cardLeft, bodyTop, cardRight, bodyBottom, frostedBgPaint)

        val infoTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            color = Color.parseColor("#1E1E1E")
            textSize = 20.5f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val infoStartX = cardLeft + 18f * scale
        val labelWidth = infoTextPaint.measureText("拍摄时间")

        val row1Y = bodyTop + 32f * scale
        canvas.drawText("拍摄时间：${data.timeText}", infoStartX, row1Y, infoTextPaint)

        val row2Y = bodyTop + 66f * scale
        val zhuWidth = infoTextPaint.measureText("注")
        canvas.drawText("备", infoStartX, row2Y, infoTextPaint)
        canvas.drawText("注", infoStartX + labelWidth - zhuWidth, row2Y, infoTextPaint)
        canvas.drawText("：${data.remarkText}", infoStartX + labelWidth, row2Y, infoTextPaint)

        // 底部红色通栏
        val footerTop = bodyBottom
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D55A5A")
            style = Paint.Style.FILL
        }
        canvas.drawRect(cardLeft, footerTop, cardRight, cardBottom, footerPaint)

        val footerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18.5f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val badgeSmallPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 13.5f * scale
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val iconW = 18f * scale
        val locW = footerTextPaint.measureText(data.footerLocation)
        val smallBadgeTextW = badgeSmallPaint.measureText(data.footerBadge)
        val smallBadgeW = smallBadgeTextW + 10f * scale
        val smallBadgeH = 20f * scale
        val totalFooterContentW = iconW + 6f * scale + locW + 8f * scale + smallBadgeW

        var curX = cardRect.centerX() - totalFooterContentW / 2f
        val footerCenterY = (footerTop + cardBottom) / 2f

        drawShieldCheckIcon(canvas, curX + iconW / 2f, footerCenterY, iconW / 2f)
        curX += iconW + 6f * scale

        val fMetrics = footerTextPaint.fontMetrics
        val footerTextY = footerCenterY - (fMetrics.ascent + fMetrics.descent) / 2f
        canvas.drawText(data.footerLocation, curX, footerTextY, footerTextPaint)
        curX += locW + 8f * scale

        val sbRect = RectF(curX, footerCenterY - smallBadgeH / 2f, curX + smallBadgeW, footerCenterY + smallBadgeH / 2f)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * scale
        }
        canvas.drawRoundRect(sbRect, 3f * scale, 3f * scale, borderPaint)
        val sbMetrics = badgeSmallPaint.fontMetrics
        val sbTextY = sbRect.centerY() - (sbMetrics.ascent + sbMetrics.descent) / 2f
        canvas.drawText(data.footerBadge, curX + 5f * scale, sbTextY, badgeSmallPaint)

        canvas.restoreToCount(saveCount)
    }

    /**
     * 1:1 矢量还原世联资管红色圆角方框 + 白色双竖线椭圆 Logo
     */
    private fun drawDefaultCorporateLogo(canvas: Canvas, cx: Float, cy: Float, halfSize: Float) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#C93B3B")
            style = Paint.Style.FILL
        }
        val rect = RectF(cx - halfSize, cy - halfSize, cx + halfSize, cy + halfSize)
        canvas.drawRoundRect(rect, halfSize * 0.16f, halfSize * 0.16f, bgPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = halfSize * 0.11f
        }
        // 中间横向椭圆环
        val ovalRect = RectF(cx - halfSize * 0.68f, cy - halfSize * 0.34f, cx + halfSize * 0.68f, cy + halfSize * 0.34f)
        canvas.drawOval(ovalRect, strokePaint)

        // 左右两道贯穿竖线
        val lineOffset = halfSize * 0.24f
        val lineHalfH = halfSize * 0.56f
        canvas.drawLine(cx - lineOffset, cy - lineHalfH, cx - lineOffset, cy + lineHalfH, strokePaint)
        canvas.drawLine(cx + lineOffset, cy - lineHalfH, cx + lineOffset, cy + lineHalfH, strokePaint)
    }

    private fun drawShieldCheckIcon(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFD13B")
            style = Paint.Style.FILL
        }
        val path = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + r * 0.85f, cy - r * 0.65f)
            lineTo(cx + r * 0.85f, cy + r * 0.1f)
            quadTo(cx + r * 0.7f, cy + r * 0.75f, cx, cy + r)
            quadTo(cx - r * 0.7f, cy + r * 0.75f, cx - r * 0.85f, cy + r * 0.1f)
            lineTo(cx - r * 0.85f, cy - r * 0.65f)
            close()
        }
        canvas.drawPath(path, shieldPaint)

        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D55A5A")
            style = Paint.Style.STROKE
            strokeWidth = r * 0.25f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val checkPath = Path().apply {
            moveTo(cx - r * 0.38f, cy)
            lineTo(cx - r * 0.1f, cy + r * 0.3f)
            lineTo(cx + r * 0.42f, cy - r * 0.28f)
        }
        canvas.drawPath(checkPath, checkPaint)
    }
}
