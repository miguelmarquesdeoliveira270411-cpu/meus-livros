package app.livros.compose

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

val CORES = listOf(
    listOf(Color(0xFF6D28D9), Color(0xFFDB2777)), listOf(Color(0xFF0369A1), Color(0xFF22D3EE)),
    listOf(Color(0xFFB45309), Color(0xFFF43F5E)), listOf(Color(0xFF047857), Color(0xFF84CC16)),
)

private fun aparelho(c: Context): List<Pair<String, String>> {
    val m = ActivityManager.MemoryInfo()
    (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(m)
    val gb = 1_000_000_000.0
    return listOf(
        "Marca" to Build.MANUFACTURER, "Modelo" to Build.MODEL, "Sistema" to "Android ${Build.VERSION.RELEASE}",
        "Memória RAM" to "%.1f GB".format(m.totalMem / gb),
        "Espaço livre" to "%.1f GB".format(StatFs(c.filesDir.path).availableBytes / gb),
    )
}

@Composable
fun Abertura(entrar: () -> Unit) {
    val ctx = LocalContext.current
    val info = remember { aparelho(ctx) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Aurora()
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(28.dp), verticalArrangement = Arrangement.Center) {
            Text("Olá, Rodrigo! 🎂", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
            Text("Feliz aniversário. Este é o seu celular:", color = Color.LightGray)
            Column(Modifier.padding(vertical = 20.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Color(0xE61C1C1E)).padding(16.dp)) {
                info.forEach { (k, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.SpaceBetween) {
                    Text(k); Text(v, color = Color.Gray)
                } }
            }
            Button(entrar, Modifier.fillMaxWidth()) { Text("Entrar") }
        }
    }
}

/** Três capas: arraste para cima. */
@Composable
fun Leque(nomes: List<String>) {
    var alvo by remember { mutableFloatStateOf(0f) }
    val subida by animateFloatAsState(alvo, spring(Spring.DampingRatioMediumBouncy), label = "leque")
    Box(Modifier.fillMaxWidth().height(240.dp).pointerInput(Unit) {
        detectVerticalDragGestures(onDragEnd = { alvo = 0f }, onDragCancel = { alvo = 0f }) { toque, d ->
            toque.consume(); alvo = (alvo - d / 250f).coerceIn(0f, 1f)
        }
    }, contentAlignment = Alignment.Center) {
        listOf(0, 2, 1).forEach { i ->
            val k = i - 1
            Box(Modifier.size(132.dp, 186.dp).graphicsLayer {
                translationX = k * (78 + subida * 30) * density
                translationY = ((if (k != 0) 18 else 0) - subida * (if (k != 0) 14 else 26)) * density
                rotationY = -k * (26 - subida * 14)
                val e = if (k != 0) 0.9f + subida * 0.07f else 1f + subida * 0.04f
                scaleX = e; scaleY = e
            }.clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(CORES[i])).padding(12.dp),
                contentAlignment = Alignment.BottomStart) {
                Text(nomes.getOrNull(i)?.take(30) ?: listOf("Seus PDFs", "Suas fotos", "Suas perguntas")[i], fontWeight = FontWeight.Bold)
            }
        }
    }
}

private class Papel(val x: Float, val desvio: Float, val atraso: Float, val vel: Float, val giro: Float, val cor: Color)

@Composable
fun Confete(fim: () -> Unit) {
    val papeis = remember { List(60) {
        Papel(Random.nextFloat(), Random.nextFloat() - .5f, Random.nextFloat() * .3f, 1f + Random.nextFloat() * .6f,
            Random.nextFloat() * 900, Color.hsv(Random.nextFloat() * 360, .8f, 1f))
    } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1.3f, tween(3600, easing = LinearEasing)); fim() }
    Canvas(Modifier.fillMaxSize()) {
        papeis.forEach { p ->
            val a = ((t.value - p.atraso) * p.vel).coerceAtLeast(0f)
            val pos = Offset((p.x + p.desvio * a * .3f) * size.width, a * size.height * 1.1f - 30f)
            rotate(p.giro * a, pos) { drawRect(p.cor, pos, Size(9.dp.toPx(), 14.dp.toPx())) }
        }
    }
}
