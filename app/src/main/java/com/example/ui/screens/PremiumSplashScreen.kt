package com.example.ui.screens

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun PremiumSplashScreen(
    onSplashFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    
    // Accessibility animation scale check
    val animatorScale = remember {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1.0f
            )
        } catch (e: Exception) {
            1.0f
        }
    }

    // If animations are globally disabled, skip splash immediately to respect user accessibility
    if (animatorScale == 0f) {
        LaunchedEffect(Unit) {
            onSplashFinished()
        }
        return
    }

    // Animatable parameters
    val timeMillis = remember { Animatable(0f) }
    
    // Continuous Breathing Pulse for the Logo (after it appears)
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    // Run primary timer sequence
    LaunchedEffect(Unit) {
        timeMillis.animateTo(
            targetValue = 2500f,
            animationSpec = tween(
                durationMillis = 2500,
                easing = LinearEasing
            )
        )
        onSplashFinished()
    }

    val currentTime = timeMillis.value

    // Interactive Stages derived from currentTime
    // 1. Lightning flashes
    val showLightning1 = currentTime in 150f..280f
    val showLightning2 = currentTime in 350f..480f
    
    // 2. Converging Particle Progress: 0.0 to 1.0 (between 300ms and 1500ms)
    val particleProgress = remember(currentTime) {
        val start = 300f
        val end = 1400f
        if (currentTime < start) 0f
        else if (currentTime > end) 1f
        else (currentTime - start) / (end - start)
    }

    // 3. Logo entrance scaling & alpha
    val logoScale = remember(currentTime) {
        val start = 700f
        val end = 1300f
        if (currentTime < start) 0f
        else if (currentTime > end) 1f
        else {
            val progress = (currentTime - start) / (end - start)
            // Beautiful overshoot spring curve
            val overshoot = 0.15f
            val base = progress
            base + sin(progress * Math.PI.toFloat()) * overshoot
        }
    }
    
    val logoAlpha = remember(currentTime) {
        val start = 700f
        val end = 1100f
        if (currentTime < start) 0f
        else if (currentTime > end) 1f
        else (currentTime - start) / (end - start)
    }

    // 4. Text label fade-in (between 1100ms and 1800ms)
    val textAlpha = remember(currentTime) {
        val start = 1100f
        val end = 1800f
        if (currentTime < start) 0f
        else if (currentTime > end) 1f
        else (currentTime - start) / (end - start)
    }

    // Pre-calculated particle parameters
    val particles = remember {
        List(40) {
            val angle = Random.nextFloat() * 2f * Math.PI.toFloat()
            val startRadius = 350f + Random.nextFloat() * 250f
            val innerOffsetAngle = Random.nextFloat() * 1.5f - 0.75f
            SplashParticle(
                angle = angle,
                startRadius = startRadius,
                speedOffset = 0.8f + Random.nextFloat() * 0.4f,
                size = (3f + Random.nextFloat() * 5f).dp,
                color = if (Random.nextBoolean()) Color(0xFF00E676) else Color(0xFF22EEFF),
                offsetAngle = innerOffsetAngle
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF06070B)), // Premium deep dark background
        contentAlignment = Alignment.Center
    ) {
        // Dynamic Ambient Glow behind the logo/center
        Box(
            modifier = Modifier
                .size(400.dp)
                .graphicsLayer { alpha = logoAlpha * glowAlpha * 0.5f }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF00E676).copy(alpha = 0.25f),
                            Color(0xFF22EEFF).copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Lightning and Particle Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centerX = size.width / 2f
            val centerY = size.height / 2f

            // Draw Lightning Bolts if in that phase
            if (showLightning1) {
                drawLightning(
                    randomSeed = 101,
                    startX = centerX * 0.1f,
                    startY = 0f,
                    endX = centerX,
                    endY = centerY,
                    color = Color(0xFF22EEFF),
                    strokeWidth = 6f
                )
            }
            if (showLightning2) {
                drawLightning(
                    randomSeed = 202,
                    startX = size.width * 0.9f,
                    startY = 0f,
                    endX = centerX,
                    endY = centerY,
                    color = Color(0xFF00E676),
                    strokeWidth = 7f
                )
            }

            // Draw Electric Energy Particles converging toward center
            if (particleProgress > 0f && particleProgress < 1f) {
                particles.forEach { particle ->
                    val progress = particleProgress * particle.speedOffset
                    if (progress in 0f..1f) {
                        // Move inward from outer radius to center with slight swirl
                        val currentRadius = particle.startRadius * (1f - progress)
                        val angle = particle.angle + (particle.offsetAngle * progress)
                        val x = centerX + cos(angle) * currentRadius
                        val y = centerY + sin(angle) * currentRadius
                        
                        drawCircle(
                            color = particle.color.copy(alpha = (1f - progress) * 0.8f),
                            radius = particle.size.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }

        // Animated Battery Monitor Logo and Text Layout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(140.dp)
                    .graphicsLayer {
                        val currentScale = logoScale * if (logoAlpha >= 1f) pulseScale else 1f
                        scaleX = currentScale
                        scaleY = currentScale
                        alpha = logoAlpha
                    }
            ) {
                // Outer electric glowing outline
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF22EEFF).copy(alpha = 0.2f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // High-fidelity scalable foreground logo painter
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_foreground),
                    contentDescription = "Battery Monitor Logo",
                    modifier = Modifier.size(130.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Subtitle and Brand Display
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer { alpha = textAlpha }
            ) {
                Text(
                    text = "Battery Monitor",
                    color = Color.White,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp,
                    fontFamily = FontFamily.SansSerif
                )
                
                Spacer(modifier = Modifier.height(10.dp))
                
                Text(
                    text = "Powered by AutoPrime Studios",
                    color = Color(0xFF22EEFF).copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 2.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

// Data class modeling custom electric particles
private data class SplashParticle(
    val angle: Float,
    val startRadius: Float,
    val speedOffset: Float,
    val size: androidx.compose.ui.unit.Dp,
    val color: Color,
    val offsetAngle: Float
)

// Clean procedural lightning generator
private fun DrawScope.drawLightning(
    randomSeed: Long,
    startX: Float,
    startY: Float,
    endX: Float,
    endY: Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    path.moveTo(startX, startY)
    
    val segments = 10
    val dx = (endX - startX) / segments
    val dy = (endY - startY) / segments
    
    val random = java.util.Random(randomSeed)
    var currentX = startX
    var currentY = startY
    
    for (i in 1 until segments) {
        val midX = startX + dx * i
        val midY = startY + dy * i
        
        // Displace perpendicular offset for jagged paths
        val perpX = -dy
        val perpY = dx
        val length = kotlin.math.sqrt(perpX * perpX + perpY * perpY)
        val unitX = if (length > 0) perpX / length else 0f
        val unitY = if (length > 0) perpY / length else 0f
        
        val displace = (random.nextFloat() - 0.5f) * 80f
        currentX = midX + unitX * displace
        currentY = midY + unitY * displace
        
        path.lineTo(currentX, currentY)
    }
    
    path.lineTo(endX, endY)
    
    // Draw outer glow
    drawPath(
        path = path,
        color = color.copy(alpha = 0.35f),
        style = Stroke(
            width = strokeWidth * 3.5f,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
    
    // Draw neon core
    drawPath(
        path = path,
        color = Color.White,
        style = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
