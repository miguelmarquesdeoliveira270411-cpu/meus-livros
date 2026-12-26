package app.livros.compose

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var voz: TextToSpeech? = null

    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        enableEdgeToEdge()
        PDFBoxResourceLoader.init(applicationContext)
        voz = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) voz?.language = Locale("pt", "BR") }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF8B5CF6), background = Color.Black)) {
                Surface(color = Color.Black, contentColor = Color.White) {
                    App(falar = { voz?.speak(it.take(3900), TextToSpeech.QUEUE_FLUSH, null, "f") },
                        parar = { voz?.stop() })
                }
            }
        }
    }

    override fun onDestroy() { voz?.shutdown(); super.onDestroy() }
}

private val CORES = listOf(
    listOf(Color(0xFF6D28D9), Color(0xFFDB2777)), listOf(Color(0xFF0369A1), Color(0xFF22D3EE)),
    listOf(Color(0xFFB45309), Color(0xFFF43F5E)), listOf(Color(0xFF047857), Color(0xFF84CC16)),
)

@Composable
private fun App(falar: (String) -> Unit, parar: () -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val livros = remember { mutableStateListOf<Livro>() }
    var aberto by remember { mutableStateOf<Livro?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val salvos = withContext(Dispatchers.IO) { carregar(ctx) }
        livros.addAll(salvos.filter { s -> livros.none { it.id == s.id } })
    }
    val escolher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty() && !ocupado) escopo.launch {
            ocupado = true
            val falhas = mutableListOf<String>()
            for (u in uris) runCatching {
                withContext(Dispatchers.IO) { importar(ctx, u) { status = it }.also { salvar(ctx, it) } }
            }.onSuccess { livros.add(it) }.onFailure { falhas += it.message ?: "erro" }
            status = if (falhas.isEmpty()) null else "Não consegui ler: ${falhas.joinToString()}"
            ocupado = false
        }
    }

    BackHandler(aberto != null) { aberto = null }
    AnimatedContent(
        targetState = aberto,
        transitionSpec = {
            val dir = if (targetState != null) 1 else -1
            (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { dir * it / 3 } + fadeIn()) togetherWith
                (slideOutHorizontally { -dir * it / 4 } + fadeOut())
        },
        label = "tela",
    ) { livro ->
        if (livro == null) Box(Modifier.fillMaxSize()) {
            Aurora()
            LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 20.dp),
            ) {
                item(span = { GridItemSpan(2) }) {
                    Column {
                        Text("Meus Livros", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Sua biblioteca, sem anúncios.", color = Color.Gray)
                        status?.let { Text(it, Modifier.padding(top = 8.dp)) }
                        Button({ escolher.launch(arrayOf("application/pdf", "image/*")) },
                            Modifier.fillMaxWidth().padding(top = 16.dp), enabled = !ocupado) { Text("Adicionar PDF ou foto") }
                    }
                }
                items(livros, key = { it.id }) { l -> Capa(l, CORES[(l.id.hashCode() and 0x7fffffff) % CORES.size]) { aberto = l } }
            }
        } else Conversa(livro, falar, parar, voltar = { parar(); aberto = null }, excluir = {
            apagar(ctx, livro); livros.remove(livro); aberto = null
        })
    }
}

@Composable
private fun Capa(l: Livro, cores: List<Color>, abrir: () -> Unit) {
    val toque = remember { MutableInteractionSource() }
    val apertado by toque.collectIsPressedAsState()
    val escala = animateFloatAsState(if (apertado) 0.94f else 1f, spring(Spring.DampingRatioMediumBouncy), label = "escala")
    val brilho = rememberInfiniteTransition(label = "brilho").animateFloat(
        -1f, 3f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "x"
    )
    Column(Modifier.graphicsLayer { scaleX = escala.value; scaleY = escala.value }.clickable(toque, null, onClick = abrir)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(cores))
                .drawWithContent {
                    drawContent()
                    val x = size.width * brilho.value
                    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x40FFFFFF), Color.Transparent),
                        Offset(x, 0f), Offset(x + size.width * 0.6f, size.height * 0.4f)))
                }.padding(14.dp),
            contentAlignment = Alignment.BottomStart,
        ) { Text(l.nome.take(40), fontWeight = FontWeight.Bold) }
        Text("${l.paginas.size} página(s)", color = Color.Gray, fontSize = 13.sp)
    }
}

private data class Msg(val texto: String, val minha: Boolean = false)

@Composable
private fun Conversa(l: Livro, falar: (String) -> Unit, parar: () -> Unit, voltar: () -> Unit, excluir: () -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("app", 0) }
    var chave by remember { mutableStateOf(prefs.getString("chave", "")!!) }
    var pedirChave by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    var texto by remember { mutableStateOf("") }
    var pensando by remember { mutableStateOf(false) }
    val msgs = remember { mutableStateListOf(Msg("Pergunte sobre este livro.")) }
    val lista = rememberLazyListState()
    LaunchedEffect(msgs.size) { lista.animateScrollToItem(msgs.lastIndex) }

    fun enviar(pedido: String, resumo: Boolean = false) {
        if (pedido.isBlank() || pensando) return
        msgs.add(Msg(pedido, true))
        val achados = if (resumo) emptyList() else buscar(pedido, listOf(l))
        if (chave.isEmpty()) {
            if (resumo) msgs.add(Msg("O resumo precisa da IA. Toque em IA e cole sua chave."))
            else if (achados.isEmpty()) msgs.add(Msg("Não encontrei no livro."))
            else achados.take(3).forEach { msgs.add(Msg("Página ${it.pagina}: ${it.texto.take(400)}")) }
            return
        }
        val trechos = if (achados.isNotEmpty())
            achados.take(8).joinToString("\n\n") { "[${it.livro}, página ${it.pagina}]\n${it.texto.take(3500)}" }
        else l.paginas.mapIndexed { i, p -> "[${l.nome}, página ${i + 1}]\n$p" }.joinToString("\n\n").take(60000)
        pensando = true
        escopo.launch {
            val r = runCatching { withContext(Dispatchers.IO) { gemini(chave, pedido, trechos) } }
            msgs.add(Msg(r.getOrElse { "A IA não respondeu: ${it.message}" }))
            pensando = false
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(horizontal = 14.dp)) {
        Row {
            TextButton(voltar) { Text("‹ Biblioteca") }
            Spacer(Modifier.weight(1f))
            TextButton({ pedirChave = true }) { Text("IA") }
            TextButton({ confirmar = true }) { Text("Excluir", color = Color(0xFFFF6B6B)) }
        }
        Text(l.nome, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), lista, verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)) {
            items(msgs) { m ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.minha) Alignment.CenterEnd else Alignment.CenterStart) {
                    Column(Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (m.minha) Color(0xFF0A84FF) else Color(0xFF262628)).padding(14.dp, 10.dp)) {
                        Text(m.texto)
                        if (!m.minha) Row {
                            TextButton({ falar(m.texto) }) { Text("Ouvir") }
                            TextButton(parar) { Text("Parar") }
                            TextButton({
                                val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m.texto)
                                ctx.startActivity(Intent.createChooser(i, "Compartilhar"))
                            }) { Text("Enviar") }
                        }
                    }
                }
            }
        }
        if (pensando) LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton({ enviar("Faça um resumo curto deste livro.", true) }) { Text("✨ Resumir") }
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(texto, { texto = it }, Modifier.weight(1f), placeholder = { Text("Pergunte ao livro") },
                shape = RoundedCornerShape(24.dp), maxLines = 3)
            TextButton({ val p = texto; if (!pensando) { texto = ""; enviar(p) } }) { Text("↑", fontSize = 24.sp) }
        }
    }

    if (pedirChave) {
        var nova by remember { mutableStateOf(chave) }
        AlertDialog({ pedirChave = false },
            confirmButton = { TextButton({
                chave = nova.trim(); prefs.edit().putString("chave", chave).apply(); pedirChave = false
            }) { Text("Salvar") } },
            title = { Text("Chave do Gemini") },
            text = { Column {
                Text("Crie em aistudio.google.com. Com a IA ligada, trechos do livro são enviados ao Google. Vazio desliga.")
                OutlinedTextField(nova, { nova = it }, singleLine = true, visualTransformation = PasswordVisualTransformation())
            } })
    }
    if (confirmar) AlertDialog({ confirmar = false },
        confirmButton = { TextButton(excluir) { Text("Excluir") } },
        dismissButton = { TextButton({ confirmar = false }) { Text("Cancelar") } },
        title = { Text("Excluir \"${l.nome}\"?") })
}
