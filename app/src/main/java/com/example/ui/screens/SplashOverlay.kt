package com.example.ui.screens

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.components.UyghurAtlasRibbon
import com.example.ui.components.UyghurGeometricBackdrop
import com.example.ui.theme.AtlasGold
import com.example.ui.theme.UyghurDeepLapis
import com.example.ui.theme.UyghurSkyBlue
import kotlinx.coroutines.delay

/**
 * Modern gently floating Welcome / Splash overlay featuring the custom Uchqur logo
 * suspended in a frosted glassmorphic halo with smooth vertical levitation,
 * breathing luminous aura, and responsive floating ground shadow.
 */
@Composable
fun UchqurSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    var appeared by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        appeared = true
        delay(2_100)
        onFinished()
    }

    val entranceScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.80f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_scale"
    )
    val entranceAlpha by animateFloatAsState(
        targetValue = if (appeared) 1f else 0f,
        animationSpec = tween(durationMillis = 520),
        label = "splash_alpha"
    )

    val floatTransition = rememberInfiniteTransition(label = "splash_float")
    // Normalized levitation progress: 0f = highest point, 1f = lowest point
    val levitationPhase by floatTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "levitation_phase"
    )
    val floatOffsetY = -12f + (levitationPhase * 22f)
    val logoBreathScale = 1.022f - (levitationPhase * 0.036f)
    val auraScale = 1.09f - (levitationPhase * 0.13f)
    val shadowScale = 0.78f + (levitationPhase * 0.24f)
    val shadowAlpha = 0.20f + (levitationPhase * 0.18f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF051D40),
                        UyghurDeepLapis,
                        Color(0xFF0057C2),
                        UyghurSkyBlue
                    )
                )
            )
            .clickable(onClick = onFinished)
            .testTag("splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        UyghurGeometricBackdrop(
            modifier = Modifier.fillMaxSize(),
            lineColor = Color.White.copy(alpha = 0.09f),
            accentColor = AtlasGold.copy(alpha = 0.14f)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            UyghurAtlasRibbon(
                modifier = Modifier.clip(RoundedCornerShape(99.dp)),
                height = 8.dp
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .alpha(entranceAlpha)
                    .scale(entranceScale)
            ) {
                // Gently Floating Modern Glassmorphic Logo Stage
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(216.dp)
                ) {
                    // Outer breathing luminous aura
                    Box(
                        modifier = Modifier
                            .size(204.dp)
                            .scale(auraScale)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF47C1FF).copy(alpha = 0.42f),
                                        AtlasGold.copy(alpha = 0.22f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    // Subtle orbital ring
                    Box(
                        modifier = Modifier
                            .size(174.dp)
                            .scale(0.97f + (1f - levitationPhase) * 0.05f)
                            .clip(CircleShape)
                            .border(
                                width = 1.2.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.36f),
                                        AtlasGold.copy(alpha = 0.55f),
                                        Color(0xFF38BDF8).copy(alpha = 0.25f)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )

                    // Floating Logo Card with frosted glass frame
                    val outerShape = RoundedCornerShape(38.dp)
                    val innerShape = RoundedCornerShape(32.dp)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .offset(y = floatOffsetY.dp)
                            .scale(logoBreathScale)
                            .size(152.dp)
                            .shadow(elevation = 18.dp, shape = outerShape, clip = false)
                            .clip(outerShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(
                                width = 1.8.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.80f),
                                        AtlasGold.copy(alpha = 0.85f),
                                        Color(0xFF38BDF8).copy(alpha = 0.65f)
                                    )
                                ),
                                shape = outerShape
                            )
                            .padding(7.dp)
                            .testTag("splash_floating_logo")
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.uchqur_logo),
                            contentDescription = stringResource(R.string.app_name),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(innerShape)
                        )
                    }

                    // Soft ground shadow beneath the levitating logo
                    Canvas(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 4.dp)
                            .width(106.dp)
                            .height(16.dp)
                            .scale(shadowScale)
                    ) {
                        drawOval(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = shadowAlpha),
                                    Color.Transparent
                                )
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.app_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.border(
                        1.dp,
                        AtlasGold.copy(alpha = 0.45f),
                        RoundedCornerShape(99.dp)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.wisdom_quote),
                        style = MaterialTheme.typography.bodySmall,
                        color = AtlasGold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                }
            }

            Text(
                text = "UyghurAI گۇرۇپپىسى • %100 تورسىز • v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}
