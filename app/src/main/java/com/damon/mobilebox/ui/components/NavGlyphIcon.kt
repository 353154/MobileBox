package com.damon.mobilebox.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 统一线宽与光学重量的底部导航图标族 (NavGlyph)
 *
 * 设计规范：
 * 1. 全部图标在同一套 24x24 网格上自绘，统一圆头圆角（StrokeCap.Round / StrokeJoin.Round），
 *    外框视觉跨度统一控制在 3.4 ~ 20.4 之间，保证五枚图标光学等大、灰度均衡。
 * 2. 空心态与实心态共享同一套外轮廓几何，180ms 交叉淡入时边缘严丝合缝。
 * 3. 所有实心镂空（首页门洞、直播播放三角、设置中心圆孔）一律使用 PathOperation.Difference
 *    做真透明布尔挖空，绝不绘制假底色补丁（适配浅灰底、深色底及首页沉浸式海报背景）。
 */
enum class NavGlyph { Home, Category, Search, Live, Settings, Profile }

private const val GRID = 24f

private fun DrawScope.px(value: Float) = value * (size.minDimension / GRID)

private fun DrawScope.pt(x: Float, y: Float) = Offset(px(x), px(y))

@Composable
fun NavGlyphIcon(
    type: NavGlyph,
    filled: Boolean,
    tint: Color,
    @Suppress("UNUSED_PARAMETER")
    knockout: Color = Color.Transparent,
    modifier: Modifier = Modifier,
    glyphSize: Dp = 23.dp,
    strokeWidth: Dp = 1.8.dp
) {
    Canvas(modifier = modifier.size(glyphSize)) {
        // 对外层传入的 2.1dp 线宽做温和收敛，避免多线条图标在小尺寸下拥挤糊连
        val baseStroke = (strokeWidth.toPx() * 0.88f).coerceAtLeast(1.65.dp.toPx())
        when (type) {
            NavGlyph.Home -> drawHomeGlyph(tint, filled, baseStroke)
            NavGlyph.Category -> drawCategoryGlyph(tint, filled, baseStroke * 0.95f)
            NavGlyph.Search -> drawSearchGlyph(tint, filled, baseStroke)
            NavGlyph.Live -> drawLiveGlyph(tint, filled, baseStroke)
            NavGlyph.Settings -> drawSettingsGlyph(tint, filled, baseStroke * 0.94f)
            NavGlyph.Profile -> drawProfileGlyph(tint, filled, baseStroke * 1.02f)
        }
    }
}

// ---------------------------------------------------------------------------
// 首页：现代圆角小屋（空心/实心同外框 + 圆拱门洞真镂空）
// ---------------------------------------------------------------------------
private fun DrawScope.drawHomeGlyph(tint: Color, filled: Boolean, stroke: Float) {
    val house = Path().apply {
        // 屋顶顶点圆角过渡
        moveTo(px(10.8f), px(4.1f))
        quadraticTo(px(12.0f), px(3.1f), px(13.2f), px(4.1f))
        // 右侧斜屋顶 -> 右墙圆角过渡
        lineTo(px(19.0f), px(9.1f))
        quadraticTo(px(20.0f), px(10.0f), px(20.0f), px(11.3f))
        // 右墙 -> 右下圆角
        lineTo(px(20.0f), px(18.0f))
        quadraticTo(px(20.0f), px(20.2f), px(17.8f), px(20.2f))
        // 底边右侧 -> 圆拱门洞 -> 底边左侧
        lineTo(px(14.3f), px(20.2f))
        lineTo(px(14.3f), px(15.8f))
        quadraticTo(px(14.3f), px(13.5f), px(12.0f), px(13.5f))
        quadraticTo(px(9.7f), px(13.5f), px(9.7f), px(15.8f))
        lineTo(px(9.7f), px(20.2f))
        lineTo(px(6.2f), px(20.2f))
        // 左下圆角 -> 左墙
        quadraticTo(px(4.0f), px(20.2f), px(4.0f), px(18.0f))
        lineTo(px(4.0f), px(11.3f))
        // 左墙 -> 左侧斜屋顶圆角过渡
        quadraticTo(px(4.0f), px(10.0f), px(5.0f), px(9.1f))
        close()
    }

    if (filled) {
        drawPath(house, tint, style = Fill)
    } else {
        drawPath(
            path = house,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

// ---------------------------------------------------------------------------
// 分类：2x2 等距圆角方格（收敛外框与内缝比例，保持轻盈透气）
// ---------------------------------------------------------------------------
private fun DrawScope.drawCategoryGlyph(tint: Color, filled: Boolean, stroke: Float) {
    val side = 6.5f
    val radius = 2.2f
    val corners = listOf(
        3.8f to 3.8f,
        13.7f to 3.8f,
        3.8f to 13.7f,
        13.7f to 13.7f
    )
    corners.forEach { (x, y) ->
        drawRoundRect(
            color = tint,
            topLeft = pt(x, y),
            size = Size(px(side), px(side)),
            cornerRadius = CornerRadius(px(radius), px(radius)),
            style = if (filled) Fill else Stroke(stroke)
        )
    }
}

// ---------------------------------------------------------------------------
// 搜索：圆环放大镜 + 圆头斜柄（选中态为厚壁实心环 + 粗圆柄，兼顾识别度与实心视觉份量）
// ---------------------------------------------------------------------------
private fun DrawScope.drawSearchGlyph(tint: Color, filled: Boolean, stroke: Float) {
    val cx = px(10.5f)
    val cy = px(10.5f)
    if (filled) {
        val rOuter = px(6.7f)
        val rInner = px(2.9f)
        val outerLens = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(cx - rOuter, cy - rOuter, cx + rOuter, cy + rOuter))
        }
        val innerHole = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(cx - rInner, cy - rInner, cx + rInner, cy + rInner))
        }
        val ring = Path.combine(PathOperation.Difference, outerLens, innerHole)
        drawPath(ring, tint, style = Fill)
        drawLine(
            color = tint,
            start = pt(15.0f, 15.0f),
            end = pt(19.8f, 19.8f),
            strokeWidth = stroke * 1.48f,
            cap = StrokeCap.Round
        )
    } else {
        drawCircle(
            color = tint,
            radius = px(6.1f),
            center = Offset(cx, cy),
            style = Stroke(width = stroke)
        )
        drawLine(
            color = tint,
            start = pt(15.0f, 15.0f),
            end = pt(19.8f, 19.8f),
            strokeWidth = stroke * 1.08f,
            cap = StrokeCap.Round
        )
    }
}

// ---------------------------------------------------------------------------
// 直播：圆角电视机身 + 对称 V 形天线 + 圆角播放三角（实心态真镂空）
// ---------------------------------------------------------------------------
private fun DrawScope.drawLiveGlyph(tint: Color, filled: Boolean, stroke: Float) {
    // 顶部对称 V 形天线，汇聚于机身顶边中心
    val antenna = Path().apply {
        moveTo(px(8.2f), px(3.3f))
        lineTo(px(12.0f), px(6.7f))
        lineTo(px(15.8f), px(3.3f))
    }
    drawPath(
        path = antenna,
        color = tint,
        style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    val body = Path().apply {
        addRoundRect(
            RoundRect(
                left = px(3.0f),
                top = px(6.7f),
                right = px(21.0f),
                bottom = px(20.1f),
                cornerRadius = CornerRadius(px(3.2f), px(3.2f))
            )
        )
    }

    // 光学居中的圆角播放三角
    val play = buildRoundedPlayTriangle(
        leftX = px(10.1f),
        topY = px(10.3f),
        bottomY = px(16.5f),
        rightX = px(15.3f),
        cornerRadius = px(0.75f)
    )

    if (filled) {
        val cutoutBody = Path.combine(PathOperation.Difference, body, play)
        drawPath(cutoutBody, tint, style = Fill)
    } else {
        drawPath(body, tint, style = Stroke(stroke, join = StrokeJoin.Round))
        drawPath(play, tint, style = Fill)
    }
}

private fun buildRoundedPlayTriangle(
    leftX: Float,
    topY: Float,
    bottomY: Float,
    rightX: Float,
    cornerRadius: Float
): Path {
    val midY = (topY + bottomY) * 0.5f
    val r = cornerRadius
    val dx = rightX - leftX
    val dy = midY - topY
    val hyp = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
    val ux = dx / hyp
    val uy = dy / hyp

    return Path().apply {
        // 顶部左角 (leftX, topY)
        moveTo(leftX, topY + r)
        quadraticTo(leftX, topY, leftX + ux * r, topY + uy * r)
        // 右侧顶点 (rightX, midY)
        lineTo(rightX - ux * r, midY - uy * r)
        quadraticTo(rightX, midY, rightX - ux * r, midY + uy * r)
        // 底部左角 (leftX, bottomY)
        lineTo(leftX + ux * r, bottomY - uy * r)
        quadraticTo(leftX, bottomY, leftX, bottomY - r)
        close()
    }
}

// ---------------------------------------------------------------------------
// 设置：单轮廓连续 6 齿齿轮 + 中心圆孔（消除双层套娃线与假挖空色块）
// ---------------------------------------------------------------------------
private fun DrawScope.drawSettingsGlyph(tint: Color, filled: Boolean, stroke: Float) {
    val cx = px(12f)
    val cy = px(12f)
    val rOuter = px(8.8f)
    val rRoot = px(6.7f)
    val rHole = px(3.0f)

    // 使用极坐标平滑阶跃函数生成单一闭合外轮廓，齿顶与齿谷自然圆润过渡，无内部割线
    val outerGear = Path().apply {
        val teeth = 6
        val steps = 144
        for (i in 0 until steps) {
            val theta = (i.toDouble() / steps) * 2.0 * PI - PI / 2.0
            val wave = cos(teeth * theta).toFloat()
            val clamped = (wave / 0.52f).coerceIn(-1f, 1f)
            val smooth = 0.5f + 0.5f * clamped * (1.5f - 0.5f * clamped * clamped)
            val r = rRoot + (rOuter - rRoot) * smooth
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    val centerHole = Path().apply {
        addOval(
            androidx.compose.ui.geometry.Rect(
                left = cx - rHole,
                top = cy - rHole,
                right = cx + rHole,
                bottom = cy + rHole
            )
        )
    }

    if (filled) {
        val gearWithHole = Path.combine(PathOperation.Difference, outerGear, centerHole)
        drawPath(gearWithHole, tint, style = Fill)
    } else {
        drawPath(outerGear, tint, style = Stroke(stroke, join = StrokeJoin.Round))
        drawPath(centerHole, tint, style = Stroke(stroke))
    }
}

// ---------------------------------------------------------------------------
// 我的：头部圆 + 圆润肩部轮廓
// ---------------------------------------------------------------------------
private fun DrawScope.drawProfileGlyph(tint: Color, filled: Boolean, stroke: Float) {
    val headCenter = Offset(px(12f), px(7.9f))
    val headRadius = px(3.85f)

    if (filled) {
        drawCircle(tint, radius = headRadius, center = headCenter, style = Fill)
        val shoulders = Path().apply {
            moveTo(px(4.4f), px(18.5f))
            cubicTo(px(4.4f), px(15.3f), px(7.6f), px(13.7f), px(12.0f), px(13.7f))
            cubicTo(px(16.4f), px(13.7f), px(19.6f), px(15.3f), px(19.6f), px(18.5f))
            quadraticTo(px(19.6f), px(20.2f), px(17.8f), px(20.2f))
            lineTo(px(6.2f), px(20.2f))
            quadraticTo(px(4.4f), px(20.2f), px(4.4f), px(18.5f))
            close()
        }
        drawPath(shoulders, tint, style = Fill)
    } else {
        drawCircle(tint, radius = headRadius, center = headCenter, style = Stroke(stroke))
        val shoulders = Path().apply {
            moveTo(px(4.6f), px(19.9f))
            cubicTo(px(4.6f), px(15.8f), px(7.7f), px(13.9f), px(12.0f), px(13.9f))
            cubicTo(px(16.3f), px(13.9f), px(19.4f), px(15.8f), px(19.4f), px(19.9f))
        }
        drawPath(shoulders, tint, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

