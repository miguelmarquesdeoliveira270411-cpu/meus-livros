package app.livros.compose

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush

private const val AGSL = """
uniform float2 tam;
uniform float t;
half4 main(float2 p) {
    float2 u = p / tam.x;
    float a = smoothstep(0.9, 0.0, distance(u, float2(0.1 + 0.15 * sin(t), 0.1)));
    float b = smoothstep(0.8, 0.0, distance(u, float2(0.95, 0.35 + 0.15 * cos(t))));
    float c = smoothstep(0.9, 0.0, distance(u, float2(0.4 + 0.2 * cos(t), 1.4)));
    half3 cor = half3(0.36, 0.13, 0.71) * a + half3(0.01, 0.41, 0.63) * b + half3(0.62, 0.09, 0.3) * c * 0.6;
    return half4(cor * 0.75, 1.0);
}
"""

/** Aurora animada. A animação só invalida o desenho, não recompõe a tela. */
@Composable
fun Aurora() {
    val t = rememberInfiniteTransition(label = "aurora").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "t"
    )
    if (Build.VERSION.SDK_INT >= 33) Shader(t) else Box(
        Modifier.fillMaxSize().background(Color.Black).drawBehind {
            drawRect(Brush.radialGradient(listOf(Color(0x995B21B6), Color.Transparent),
                Offset(size.width * (0.1f + 0.15f * kotlin.math.sin(t.value)), size.width * 0.1f), size.width))
        }
    )
}

@RequiresApi(33)
@Composable
private fun Shader(t: State<Float>) {
    val s = remember { RuntimeShader(AGSL) }
    val pincel = remember { ShaderBrush(s) }
    Box(Modifier.fillMaxSize().drawBehind {
        s.setFloatUniform("tam", size.width, size.height)
        s.setFloatUniform("t", t.value)
        drawRect(pincel)
    })
}
