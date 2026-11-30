package com.studyguardian.ai.ui.components

import android.net.Uri
import android.view.TextureView
import android.view.ViewGroup
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.R
import com.example.ui.theme.NavyVoid
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class NatureFocusScene(
    val title: String,
    val subtitle: String,
    @param:DrawableRes val drawableRes: Int
) {
    POLAR_AURORA(
        title = "Polar Aurora",
        subtitle = "Arctic Lights & Snow",
        drawableRes = R.drawable.img_nature_polar
    ),
    WILDLIFE_FOREST(
        title = "Animal & Forest",
        subtitle = "Peaceful Deer & Stream",
        drawableRes = R.drawable.img_nature_wildlife
    ),
    MISTY_WATERFALL(
        title = "Waterfall Mist",
        subtitle = "Emerald Valley Cascade",
        drawableRes = R.drawable.img_nature_waterfall
    ),
    STARRY_ALPINE(
        title = "Night Alpine",
        subtitle = "Milky Way & Calm Lake",
        drawableRes = R.drawable.img_nature_alpine_night
    )
}

private data class SceneParticle(
    val seedX: Float,
    val seedY: Float,
    val speed: Float,
    val radius: Float,
    val phase: Float
)

@Composable
fun AnimatedNatureSceneBackdrop(
    scene: NatureFocusScene,
    customVideoUri: Uri?,
    modifier: Modifier = Modifier
) {
    if (customVideoUri != null) {
        LoopingNatureVideoSurface(videoUri = customVideoUri, modifier = modifier)
        return
    }

    val transition = rememberInfiniteTransition(label = "nature_motion")
    val zoom by transition.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nature_zoom"
    )
    val panX by transition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "nature_pan"
    )
    val particlePhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "nature_particles"
    )

    val particles = remember(scene) {
        List(28) { idx ->
            SceneParticle(
                seedX = ((idx * 37) % 100) / 100f,
                seedY = ((idx * 53) % 100) / 100f,
                speed = 0.6f + ((idx * 19) % 10) / 10f,
                radius = 1.8f + ((idx * 11) % 5),
                phase = (idx * 0.45f)
            )
        }
    }

    Box(modifier = modifier) {
        Image(
            painter = painterResource(id = scene.drawableRes),
            contentDescription = scene.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = panX
                }
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (scene) {
                NatureFocusScene.POLAR_AURORA -> {
                    // Drifting Arctic snowflakes + soft aurora glow wave
                    val glowShift = sin(particlePhase * 2f * PI.toFloat()) * w * 0.12f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x3300E5FF), Color.Transparent),
                            center = Offset(w * 0.5f + glowShift, h * 0.25f),
                            radius = w * 0.55f
                        ),
                        radius = w * 0.55f,
                        center = Offset(w * 0.5f + glowShift, h * 0.25f)
                    )
                    particles.forEach { p ->
                        val y = ((p.seedY + particlePhase * p.speed) % 1f) * h
                        val x = ((p.seedX + sin(particlePhase * 2f * PI.toFloat() + p.phase) * 0.03f + 1f) % 1f) * w
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = p.radius,
                            center = Offset(x, y)
                        )
                    }
                }

                NatureFocusScene.WILDLIFE_FOREST -> {
                    // Floating warm forest fireflies & sun-motes
                    particles.forEach { p ->
                        val y = ((p.seedY - particlePhase * 0.35f * p.speed + 1f) % 1f) * h
                        val x = ((p.seedX + cos(particlePhase * 2f * PI.toFloat() + p.phase) * 0.04f + 1f) % 1f) * w
                        val alpha = 0.35f + 0.45f * sin(particlePhase * 4f * PI.toFloat() + p.phase).coerceAtLeast(0f)
                        drawCircle(
                            color = Color(0xFFFFD54F).copy(alpha = alpha),
                            radius = p.radius * 1.25f,
                            center = Offset(x, y)
                        )
                    }
                }

                NatureFocusScene.MISTY_WATERFALL -> {
                    // Cascading mist droplets & gentle spray shimmer
                    particles.forEach { p ->
                        val y = ((p.seedY + particlePhase * 1.3f * p.speed) % 1f) * h
                        val x = p.seedX * w
                        drawCircle(
                            color = Color(0xAAFFFFFF).copy(alpha = 0.35f),
                            radius = p.radius * 0.9f,
                            center = Offset(x, y)
                        )
                    }
                }

                NatureFocusScene.STARRY_ALPINE -> {
                    // Twinkling Milky Way stars & serene water reflections
                    particles.forEach { p ->
                        val y = (p.seedY * 0.62f) * h
                        val x = p.seedX * w
                        val twinkle = 0.25f + 0.65f * ((sin(particlePhase * 4f * PI.toFloat() + p.phase) + 1f) / 2f)
                        drawCircle(
                            color = Color(0xFFE0F7FA).copy(alpha = twinkle),
                            radius = p.radius * 0.85f,
                            center = Offset(x, y)
                        )
                    }
                }
            }
        }

        // Crisp dark top-to-bottom readability scrim so timer stays sharp over bright highlights
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            NavyVoid.copy(alpha = 0.56f),
                            NavyVoid.copy(alpha = 0.28f),
                            NavyVoid.copy(alpha = 0.72f)
                        )
                    )
                )
        )
    }
}

@Composable
private fun LoopingNatureVideoSurface(
    videoUri: Uri,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val player = remember(videoUri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(videoUri))
            repeatMode = Player.REPEAT_MODE_ALL
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                TextureView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    var videoW = 0
                    var videoH = 0
                    fun updateCenterCropTransform() {
                        if (videoW <= 0 || videoH <= 0 || width <= 0 || height <= 0) return
                        val viewW = width.toFloat()
                        val viewH = height.toFloat()
                        val targetScale = maxOf(viewW / videoW.toFloat(), viewH / videoH.toFloat())
                        val sx = (targetScale * videoW.toFloat()) / viewW
                        val sy = (targetScale * videoH.toFloat()) / viewH
                        val matrix = android.graphics.Matrix()
                        matrix.setScale(sx, sy, viewW / 2f, viewH / 2f)
                        setTransform(matrix)
                    }
                    addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateCenterCropTransform() }
                    player.addListener(object : Player.Listener {
                        override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                            videoW = videoSize.width
                            videoH = videoSize.height
                            updateCenterCropTransform()
                        }
                    })
                    player.setVideoTextureView(this)
                }
            }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            NavyVoid.copy(alpha = 0.42f),
                            NavyVoid.copy(alpha = 0.18f),
                            NavyVoid.copy(alpha = 0.62f)
                        )
                    )
                )
        )
    }
}
