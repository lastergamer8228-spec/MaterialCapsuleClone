package com.yourname.capsule.overlay

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import org.intellij.lang.annotations.Language
import kotlin.math.cos
import kotlin.math.sin

@Language("AGSL")
const val GLOW_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    half4 c = content.eval(coord);
    float pulse = 0.03 + 0.02 * sin(time * 3.0 + coord.x * 0.02);
    return half4(c.rgb + half3(pulse * 0.6, pulse * 0.4, pulse * 1.0), c.a);
}
"""

@Language("AGSL")
const val HOLOGRAM_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    half4 c = content.eval(coord);
    float wave = sin(coord.y * 0.08 + time * 4.0) * 0.03;
    half r = content.eval(coord + float2(wave * 8.0, 0.0)).r;
    half b = content.eval(coord - float2(wave * 8.0, 0.0)).b;
    return half4(r, c.g, b, c.a);
}
"""

@Language("AGSL")
const val WAVES_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    float dx = sin(coord.y * 0.05 + time * 3.0) * 1.5;
    return content.eval(coord + float2(dx, 0.0));
}
"""

@Language("AGSL")
const val PIXELATE_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    float block = 4.0;
    float2 q = floor(coord / block) * block + block * 0.5;
    return content.eval(q);
}
"""

@Language("AGSL")
const val DITHER_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    half4 c = content.eval(coord);
    float noise = fract(sin(dot(floor(coord), float2(12.9898, 78.233))) * 43758.5453);
    float d = (noise - 0.5) * 0.05;
    return half4(c.rgb + half3(d), c.a);
}
"""

@Language("AGSL")
const val PARTICLES_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    half4 c = content.eval(coord);
    float g = sin(coord.x * 0.12 + time * 2.5) * cos(coord.y * 0.12 - time * 2.0);
    float spark = smoothstep(0.92, 1.0, g) * 0.18;
    return half4(c.rgb + half3(spark, spark * 0.9, spark * 1.2), c.a);
}
"""

@Language("AGSL")
const val CUTOUT_GRADIENT_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    half4 c = content.eval(coord);
    float sheen = 0.04 * (0.5 + 0.5 * sin(coord.x * 0.015 - time * 2.2));
    return half4(c.rgb + half3(sheen * 0.8, sheen * 0.5, sheen), c.a);
}
"""

@Language("AGSL")
const val SOFT_LIGHT_SHADER = """
uniform shader content;
uniform float time;
half4 main(float2 coord) {
    half4 c = content.eval(coord);
    float l = 0.025 + 0.015 * cos(coord.y * 0.02 + time * 1.5);
    return half4(c.rgb + half3(l), c.a);
}
"""

object CapsuleShaders {
    // Note: Never apply blur RenderEffect directly on container with text/icons;
    // blurWholeScreen uses WindowManager FLAG_BLUR_BEHIND instead.
    fun needsTicker(effect: String): Boolean = effect in listOf(
        "GLOW", "HOLOGRAM", "COLOR_SHIFT", "WAVES", "RAIN",
        "PARTICLES", "CUTOUT_GRADIENT", "SOFT_LIGHT"
    )

    private val shaderCache = HashMap<String, RuntimeShader>()

    fun apply(modifier: Modifier, effect: String, timeProvider: () -> Float): Modifier {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return modifier
        val src = when (effect) {
            "GLOW" -> GLOW_SHADER
            "HOLOGRAM", "COLOR_SHIFT" -> HOLOGRAM_SHADER
            "WAVES", "RAIN" -> WAVES_SHADER
            "PIXELATE" -> PIXELATE_SHADER
            "DITHER", "MATTE" -> DITHER_SHADER
            "PARTICLES" -> PARTICLES_SHADER
            "CUTOUT_GRADIENT" -> CUTOUT_GRADIENT_SHADER
            "SOFT_LIGHT", "SOFT_GLASS" -> SOFT_LIGHT_SHADER
            else -> return modifier
        }
        return modifier.graphicsLayer {
            val shader = shaderCache.getOrPut(effect) { RuntimeShader(src) }
            shader.setFloatUniform("time", timeProvider())
            renderEffect = RenderEffect.createRuntimeShaderEffect(shader, "content").asComposeRenderEffect()
        }
    }

    fun apply(modifier: Modifier, effect: String, timeSec: Float): Modifier =
        apply(modifier, effect) { timeSec }
}

@Composable
fun CapsuleEffectCanvas(
    lottieEffect: String,
    rippleStyle: String,
    rippleProgress: Float,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "lottie")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f

        // 1. Mini Capsule Animated Overlay (Glyph, Halftone, Halo, Pixels, Radar, Sprinkles, Vice, Wavy)
        when (lottieEffect) {
            "GLYPH" -> {
                val r = (h * 0.42f) * (0.7f + 0.3f * sin(phase * 6.28f))
                drawCircle(Color.White.copy(alpha = 0.25f), radius = r, center = Offset(cx, cy), style = Stroke(2f))
                drawCircle(Color.White.copy(alpha = 0.15f), radius = r * 1.4f, center = Offset(cx, cy), style = Stroke(1.5f))
            }
            "HALFTONE" -> {
                val cols = 10
                for (i in 0 until cols) {
                    val x = (i + 0.5f) * (w / cols)
                    val pulse = 1.5f + 2f * sin(phase * 6.28f + i * 0.7f)
                    drawCircle(accentColor.copy(alpha = 0.22f), radius = pulse.coerceAtLeast(1f), center = Offset(x, cy))
                }
            }
            "HALO" -> {
                drawCircle(
                    brush = Brush.radialGradient(listOf(accentColor.copy(alpha = 0.25f), Color.Transparent), Offset(cx, cy), w * 0.5f),
                    radius = w * 0.48f,
                    center = Offset(cx, cy)
                )
            }
            "PIXELS" -> {
                for (i in 0..7) {
                    val px = ((i * 37 + phase * w) % w)
                    val py = ((i * 19) % h.coerceAtLeast(1f))
                    drawRect(accentColor.copy(alpha = 0.22f), topLeft = Offset(px, py), size = androidx.compose.ui.geometry.Size(5f, 5f))
                }
            }
            "RADAR" -> {
                val rad = (w * 0.5f) * phase
                drawCircle(accentColor.copy(alpha = (1f - phase) * 0.35f), radius = rad, center = Offset(cx, cy), style = Stroke(2.5f))
            }
            "SPRINKLES" -> {
                for (i in 0..9) {
                    val a = i * 0.628f + phase * 3.14f
                    val px = cx + cos(a) * (w * 0.35f)
                    val py = cy + sin(a * 1.5f) * (h * 0.3f)
                    drawCircle(accentColor.copy(alpha = 0.3f), radius = 2.5f, center = Offset(px, py))
                }
            }
            "VICE" -> {
                drawRect(
                    brush = Brush.horizontalGradient(listOf(Color(0x66FF4081), Color(0x6600E5FF))),
                    alpha = 0.22f + 0.1f * sin(phase * 6.28f)
                )
            }
            "WAVY" -> {
                val yOff = sin(phase * 6.28f) * (h * 0.15f)
                drawLine(accentColor.copy(alpha = 0.25f), Offset(0f, cy + yOff), Offset(w, cy - yOff), strokeWidth = 3f)
            }
        }

        // 2. Touch Ripple Effect (Ring, Prism, Sparkles, Gradient, Distortion)
        if (rippleProgress > 0f && rippleProgress < 1f && rippleStyle != "NONE") {
            val alpha = (1f - rippleProgress) * 0.65f
            val rad = (w * 0.6f) * rippleProgress
            when (rippleStyle) {
                "PRISM" -> {
                    drawCircle(Color(0xFF80D8FF).copy(alpha = alpha), radius = rad, center = Offset(cx, cy), style = Stroke(4f))
                    drawCircle(Color(0xFFFF80AB).copy(alpha = alpha * 0.8f), radius = rad * 0.82f, center = Offset(cx, cy), style = Stroke(3f))
                }
                "SPARKLES" -> {
                    for (i in 0..7) {
                        val ang = i * 0.785f + rippleProgress * 2f
                        drawCircle(
                            Color(0xFFFFD54F).copy(alpha = alpha),
                            radius = 3.5f * (1f - rippleProgress),
                            center = Offset(cx + cos(ang) * rad, cy + sin(ang) * rad * 0.5f)
                        )
                    }
                }
                "GRADIENT" -> {
                    drawCircle(
                        brush = Brush.radialGradient(listOf(accentColor.copy(alpha = alpha), Color.Transparent), Offset(cx, cy), rad.coerceAtLeast(1f)),
                        radius = rad,
                        center = Offset(cx, cy)
                    )
                }
                "DISTORTION" -> {
                    drawCircle(Color.White.copy(alpha = alpha), radius = rad, center = Offset(cx, cy), style = Stroke(5f))
                    drawCircle(accentColor.copy(alpha = alpha * 0.6f), radius = rad * 0.65f, center = Offset(cx, cy), style = Stroke(2f))
                }
                else -> {
                    drawCircle(accentColor.copy(alpha = alpha), radius = rad, center = Offset(cx, cy), style = Stroke(3f))
                }
            }
        }
    }
}
