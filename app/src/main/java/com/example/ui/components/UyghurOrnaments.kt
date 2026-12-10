package com.example.ui.components

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.qr.QrCodeGenerator
import com.example.ui.theme.AtlasCrimson
import com.example.ui.theme.AtlasGold
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldOffline
import com.example.ui.theme.UyghurDeepLapis
import com.example.ui.theme.UyghurSkyBlue
import com.example.ui.theme.UyghurSkyBright
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient atmospheric canvas giving every screen subtle cobalt-sky & warm saffron depth
 * instead of a flat single-tone background.
 */
@Composable
fun UchqurAtmosphericBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val baseBg = MaterialTheme.colorScheme.background
    val primaryGlow = MaterialTheme.colorScheme.primary.copy(alpha = 0.085f)
    val goldGlow = AtlasGold.copy(alpha = 0.065f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.minDimension * 0.85f
                    ),
                    radius = size.minDimension * 0.85f,
                    center = Offset(size.width * 0.85f, size.height * 0.08f)
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(goldGlow, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.65f),
                        radius = size.minDimension * 0.72f
                    ),
                    radius = size.minDimension * 0.72f,
                    center = Offset(size.width * 0.12f, size.height * 0.65f)
                )
            }
    ) {
        content()
    }
}

/**
 * Modern elevated surface container with crisp hairline border and generous corner radius.
 */
@Composable
fun ModernCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    // Always composite translucent tints over the opaque surface so Android hardware shadows
    // never bleed through as muddy gray rectangles on MIUI/HyperOS or OneUI.
    val resolvedContainer = if (containerColor.alpha < 1f) {
        containerColor.compositeOver(MaterialTheme.colorScheme.surface)
    } else {
        containerColor
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        color = resolvedContainer,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/**
 * Live status badge with gentle breathing indicator dot.
 */
@Composable
fun ModernStatusPill(
    label: String,
    active: Boolean,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    val dotColor = if (active) EmeraldOffline else AtlasCrimson
    val bgColor = if (active) {
        EmeraldOffline.copy(alpha = 0.14f)
    } else {
        AtlasCrimson.copy(alpha = 0.14f)
    }
    val transition = rememberInfiniteTransition(label = "status_pulse")
    val dotAlpha by transition.animateFloat(
        initialValue = if (active) 0.45f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )

    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bgColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.4f)),
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = dotAlpha))
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = dotColor
            )
        }
    }
}

/**
 * Refined minimalist Uyghur Atlas Ikat / geometric diamond border accent strip.
 */
@Composable
fun UyghurAtlasRibbon(
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val sky = UyghurSkyBlue
    val cyan = UyghurSkyBright
    val gold = AtlasGold
    val crimson = AtlasCrimson
    val lapis = UyghurDeepLapis

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(99.dp))
    ) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(lapis, sky, lapis))
        )
        val unit = size.height * 2.6f
        val count = (size.width / unit).toInt() + 2
        for (i in -1..count) {
            val startX = i * unit
            val midX = startX + unit / 2f
            val midY = size.height / 2f
            val diamond = Path().apply {
                moveTo(midX, 0f)
                lineTo(startX + unit, midY)
                lineTo(midX, size.height)
                lineTo(startX, midY)
                close()
            }
            val color = when (Math.floorMod(i, 3)) {
                0 -> cyan
                1 -> gold
                else -> crimson
            }
            drawPath(diamond, color = color.copy(alpha = 0.9f))
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = size.height * 0.14f,
                center = Offset(midX, midY)
            )
        }
    }
}

/**
 * Subtle tiled Uyghur 8-pointed Seljuk star geometric lattice background.
 */
@Composable
fun UyghurGeometricBackdrop(
    modifier: Modifier = Modifier,
    lineColor: Color = Color.White.copy(alpha = 0.08f),
    accentColor: Color = AtlasGold.copy(alpha = 0.13f)
) {
    Canvas(modifier = modifier) {
        val step = 66.dp.toPx()
        val cols = (size.width / step).toInt() + 2
        val rows = (size.height / step).toInt() + 2
        for (row in 0..rows) {
            for (col in 0..cols) {
                val cx = col * step + if (row % 2 == 1) step / 2f else 0f
                val cy = row * step
                drawEightPointStar(
                    center = Offset(cx, cy),
                    outerRadius = step * 0.32f,
                    innerRadius = step * 0.15f,
                    color = if ((row + col) % 2 == 0) lineColor else accentColor,
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
    }
}

/**
 * Official custom Uchqur app logo badge used consistently across internal screens,
 * headers, dialogs, and empty states.
 */
@Composable
fun UyghurStarEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 72.dp
) {
    val squircle = RoundedCornerShape(percent = 26)
    Surface(
        modifier = modifier
            .size(size)
            .testTag("uchqur_brand_logo"),
        shape = squircle,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 5.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(squircle)
                .border(
                    width = 1.4.dp,
                    brush = Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.7f), AtlasGold.copy(alpha = 0.8f))
                    ),
                    shape = squircle
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.uchqur_logo),
                contentDescription = stringResource(R.string.app_name),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * Modern Uyghur-patterned Send / Receive hero button with frosted glass 8-pointed
 * Seljuk star medallion, luminous gradient depth, and crisp directional arrow.
 */
@Composable
fun UyghurDirectionalActionButton(
    title: String,
    subtitle: String,
    isSend: Boolean,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradientColors = if (isSend) {
        listOf(Color(0xFF062666), UyghurSkyBlue, Color(0xFF28B5FF))
    } else {
        listOf(Color(0xFF043B34), EmeraldDeep, Color(0xFF1CC992))
    }
    val borderBrush = if (isActive) {
        Brush.linearGradient(listOf(AtlasGold, Color.White, AtlasGold))
    } else {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.35f), AtlasGold.copy(alpha = 0.45f))
        )
    }
    val borderWidth = if (isActive) 2.4.dp else 1.2.dp

    Surface(
        shape = RoundedCornerShape(28.dp),
        shadowElevation = if (isActive) 12.dp else 6.dp,
        modifier = modifier
            .height(158.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(28.dp))
            .border(borderWidth, borderBrush, RoundedCornerShape(28.dp))
            .semantics { contentDescription = "$title — $subtitle" }
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.linearGradient(gradientColors))
        ) {
            // Soft luminous glass highlight + subtle Uyghur filigree
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(w * 0.25f, h * 0.12f),
                        radius = w * 0.65f
                    ),
                    radius = w * 0.65f,
                    center = Offset(w * 0.25f, h * 0.12f)
                )
                drawEightPointStar(
                    center = Offset(w * 0.14f, h * 0.18f),
                    outerRadius = 22.dp.toPx(),
                    innerRadius = 10.dp.toPx(),
                    color = Color.White.copy(alpha = 0.12f),
                    strokeWidth = 1.dp.toPx()
                )
                drawEightPointStar(
                    center = Offset(w * 0.88f, h * 0.84f),
                    outerRadius = 26.dp.toPx(),
                    innerRadius = 12.dp.toPx(),
                    color = AtlasGold.copy(alpha = 0.22f),
                    strokeWidth = 1.1.dp.toPx()
                )
                // Minimal modern golden corner ticks
                val inset = 10.dp.toPx()
                val arm = 12.dp.toPx()
                val strokeW = 1.5.dp.toPx()
                val cornerColor = AtlasGold.copy(alpha = 0.70f)
                drawLine(cornerColor, Offset(inset, inset), Offset(inset + arm, inset), strokeW, cap = StrokeCap.Round)
                drawLine(cornerColor, Offset(inset, inset), Offset(inset, inset + arm), strokeW, cap = StrokeCap.Round)
                drawLine(cornerColor, Offset(w - inset, inset), Offset(w - inset - arm, inset), strokeW, cap = StrokeCap.Round)
                drawLine(cornerColor, Offset(w - inset, inset), Offset(w - inset, inset + arm), strokeW, cap = StrokeCap.Round)
                drawLine(cornerColor, Offset(inset, h - inset), Offset(inset + arm, h - inset), strokeW, cap = StrokeCap.Round)
                drawLine(cornerColor, Offset(inset, h - inset), Offset(inset, h - inset - arm), strokeW, cap = StrokeCap.Round)
                drawLine(cornerColor, Offset(w - inset, h - inset), Offset(w - inset - arm, h - inset), strokeW, cap = StrokeCap.Round)
                drawLine(cornerColor, Offset(w - inset, h - inset), Offset(w - inset, h - inset - arm), strokeW, cap = StrokeCap.Round)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Frosted Glass 8-Pointed Uyghur Star Medallion with Bold Directional Arrow
                Canvas(modifier = Modifier.size(68.dp)) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val outer = size.minDimension * 0.48f
                    val inner = outer * 0.74f
                    val star = buildEightPointStarPath(Offset(cx, cy), outer, inner)
                    drawPath(star, color = Color.White.copy(alpha = 0.16f))
                    drawPath(star, color = AtlasGold.copy(alpha = 0.92f), style = Stroke(width = 1.7.dp.toPx()))
                    drawCircle(
                        color = Color.White.copy(alpha = 0.22f),
                        radius = inner * 0.84f,
                        center = Offset(cx, cy)
                    )

                    val arrowStroke = Stroke(
                        width = 3.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                    val shaftTop = cy - outer * 0.34f
                    val shaftBottom = cy + outer * 0.34f
                    val wingSpan = outer * 0.30f

                    val arrowPath = Path().apply {
                        if (isSend) {
                            moveTo(cx, shaftBottom)
                            lineTo(cx, shaftTop)
                            moveTo(cx - wingSpan, shaftTop + wingSpan * 0.95f)
                            lineTo(cx, shaftTop)
                            lineTo(cx + wingSpan, shaftTop + wingSpan * 0.95f)
                        } else {
                            moveTo(cx, shaftTop)
                            lineTo(cx, shaftBottom)
                            moveTo(cx - wingSpan, shaftBottom - wingSpan * 0.95f)
                            lineTo(cx, shaftBottom)
                            lineTo(cx + wingSpan, shaftBottom - wingSpan * 0.95f)
                        }
                    }
                    drawPath(arrowPath, color = Color.White, style = arrowStroke)
                    val accentY = if (isSend) shaftBottom + 5.dp.toPx() else shaftTop - 5.dp.toPx()
                    drawCircle(
                        color = AtlasGold,
                        radius = 2.6.dp.toPx(),
                        center = Offset(cx, accentY)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = if (isActive) AtlasGold.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (isActive) "ئىزدەلمەكتە…" else subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) AtlasGold else Color.White.copy(alpha = 0.92f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * Live animated Uyghur 8-pointed Star Radar pulse shown while Send/Receive searching is active.
 */
@Composable
fun UyghurRadarPulse(
    isSendMode: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 118.dp
) {
    val transition = rememberInfiniteTransition(label = "uchqur_radar")
    val phase1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1"
    )
    val phase2 by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2"
    )

    val ringColor = if (isSendMode) UyghurSkyBlue else EmeraldOffline

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val maxR = this.size.minDimension * 0.48f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ringColor.copy(alpha = 0.18f), Color.Transparent),
                center = center,
                radius = maxR
            ),
            radius = maxR,
            center = center
        )

        for (rawPhase in listOf(phase1, phase2 % 1f)) {
            val radius = maxR * (0.28f + 0.72f * rawPhase)
            val alpha = (1f - rawPhase).coerceIn(0f, 1f) * 0.68f
            drawCircle(
                color = ringColor.copy(alpha = alpha),
                radius = radius,
                center = center,
                style = Stroke(width = 2.2.dp.toPx())
            )
            drawEightPointStar(
                center = center,
                outerRadius = radius * 0.88f,
                innerRadius = radius * 0.64f,
                color = AtlasGold.copy(alpha = alpha * 0.70f),
                strokeWidth = 1.1.dp.toPx()
            )
        }

        val coreOuter = maxR * 0.42f
        val coreStar = buildEightPointStarPath(center, coreOuter, coreOuter * 0.72f)
        drawPath(coreStar, color = ringColor)
        drawPath(coreStar, color = AtlasGold, style = Stroke(width = 1.8.dp.toPx()))

        val arrowSpan = coreOuter * 0.34f
        val arrowStroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val path = Path().apply {
            if (isSendMode) {
                moveTo(center.x, center.y + arrowSpan)
                lineTo(center.x, center.y - arrowSpan)
                moveTo(center.x - arrowSpan * 0.85f, center.y - arrowSpan * 0.15f)
                lineTo(center.x, center.y - arrowSpan)
                lineTo(center.x + arrowSpan * 0.85f, center.y - arrowSpan * 0.15f)
            } else {
                moveTo(center.x, center.y - arrowSpan)
                lineTo(center.x, center.y + arrowSpan)
                moveTo(center.x - arrowSpan * 0.85f, center.y + arrowSpan * 0.15f)
                lineTo(center.x, center.y + arrowSpan)
                lineTo(center.x + arrowSpan * 0.85f, center.y + arrowSpan * 0.15f)
            }
        }
        drawPath(path, color = Color.White, style = arrowStroke)
    }
}

private fun DrawScope.drawEightPointStar(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    color: Color,
    strokeWidth: Float
) {
    val path = buildEightPointStarPath(center, outerRadius, innerRadius)
    drawPath(path = path, color = color, style = Stroke(width = strokeWidth))
}

private fun buildEightPointStarPath(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float
): Path {
    val path = Path()
    val points = 16
    for (i in 0 until points) {
        val angle = (i * PI / 8.0) - (PI / 2.0)
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

/**
 * Crisp, scannable ISO QR code framed in a modern elevated spotlight card with golden accents.
 */
@Composable
fun UyghurQrCodeCard(
    payload: String,
    caption: String,
    modifier: Modifier = Modifier,
    qrSize: Dp = 212.dp
) {
    val matrix = remember(payload) {
        runCatching { QrCodeGenerator.encode(payload) }.getOrNull()
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(28.dp),
        color = Color.White,
        tonalElevation = 0.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(
            width = 1.6.dp,
            brush = Brush.linearGradient(
                listOf(UyghurSkyBright.copy(alpha = 0.65f), AtlasGold.copy(alpha = 0.8f))
            )
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(qrSize)
                    .background(Color.White, RoundedCornerShape(18.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (matrix != null) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .aspectRatio(1f)
                    ) {
                        val quietModules = 4
                        val totalModules = matrix.size + quietModules * 2
                        val cell = size.minDimension / totalModules.toFloat()
                        drawRect(color = Color.White)
                        for (y in 0 until matrix.size) {
                            for (x in 0 until matrix.size) {
                                if (matrix.get(x, y)) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset((x + quietModules) * cell, (y + quietModules) * cell),
                                        size = Size(cell + 0.5f, cell + 0.5f)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = "QR كود ھاسىل قىلىنمىدى",
                        color = UyghurDeepLapis,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = Color(0xFFF1F6FE)
            ) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = UyghurDeepLapis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Consistent UyghurAI brand footer with Qutadghu Bilig proverb.
 */
@Composable
fun UyghurAiFooter(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        UyghurAtlasRibbon(
            modifier = Modifier.fillMaxWidth(0.46f),
            height = 5.dp
        )
        Text(
            text = stringResource(R.string.wisdom_quote),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.uyghurai_footer),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SectionHeading(
    title: String,
    trailing: @Composable (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 5.dp, height = 22.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(
                        Brush.verticalGradient(listOf(UyghurSkyBright, UyghurSkyBlue))
                    )
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        trailing?.invoke()
    }
}
