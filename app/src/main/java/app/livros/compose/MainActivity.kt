package app.livros.compose

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.saveable.rememberSaveable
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
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0))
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

@Composable
private fun App(falar: (String) -> Unit, parar: () -> Unit) {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val livros = remember { mutableStateListOf<Livro>() }
    var aberto by remember { mutableStateOf<Livro?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var abertura by rememberSaveable { mutableStateOf(true) }
    var festa by remember { mutableIntStateOf(0) }
    var parabens by remember { mutableStateOf(false) }
    var todos by remember { mutableStateOf(false) }
    var busca by rememberSaveable { mutableStateOf("") }
    var filtro by rememberSaveable { mutableStateOf("Todos") }
    val estadoGrade = rememberLazyGridState()
    fun comemorar() { festa++; parabens = true }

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
            }.onSuccess { livros.add(it); if (it.paginas.all(String::isBlank)) falhas += "sem texto em ${it.nome}" }.onFailure { falhas += it.message ?: "erro" }
            status = if (falhas.isEmpty()) null else "Não consegui ler: ${falhas.joinToString()}"
            ocupado = false
        }
    }

    if (abertura) { Abertura { abertura = false; comemorar() }; return }
    val visiveis = livros.filter { filtro == "Todos" || it.foto == (filtro == "Foto") }
    val achados by produceState(emptyList<Trecho>(), busca, visiveis) {
        value = if (busca.isBlank()) emptyList() else withContext(Dispatchers.Default) { buscar(busca, visiveis).take(20) }
    }
    fun fechar() { parar(); aberto = null; todos = false }

    BackHandler(aberto != null || todos) { fechar() }
    AnimatedContent(
        targetState = if (todos) Livro("", "Todos os livros", emptyList()) else aberto,
        transitionSpec = {
            val dir = if (targetState != null) 1 else -1
            (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { dir * it / 3 } + fadeIn()) togetherWith
                (slideOutHorizontally { -dir * it / 4 } + fadeOut())
        },
        label = "tela",
        contentKey = { it?.id },
    ) { livro ->
        if (livro == null) Box(Modifier.fillMaxSize()) {
            Aurora()
            LazyVerticalGrid(
                GridCells.Fixed(2), Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp), estadoGrade,
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(vertical = 20.dp),
            ) {
                item(span = { GridItemSpan(2) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Meus Livros", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                        Text("Sua biblioteca. Responde pelos seus arquivos, sem anúncios.", color = Color.Gray)
                        Leque(livros.map { it.nome })
                        Card(onClick = { comemorar() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Feliz aniversário, Rodrigo! 🎉\nToque para comemorar", Modifier.padding(16.dp))
                        }
                        OutlinedTextField(busca, { busca = it }, Modifier.fillMaxWidth(), singleLine = true,
                            placeholder = { Text("Pesquisar nos seus livros") }, shape = RoundedCornerShape(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Todos", "PDF", "Foto").forEach { c -> FilterChip(filtro == c, { filtro = c }, { Text(c) }) }
                        }
                        status?.let { Text(it) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button({ escolher.launch(arrayOf("application/pdf", "image/*")) }, Modifier.weight(1f), enabled = !ocupado) { Text("Adicionar") }
                            OutlinedButton({ todos = true }, Modifier.weight(1f)) { Text("Perguntar") }
                        }
                    }
                }
                items(achados, span = { GridItemSpan(2) }) { h ->
                    Card(onClick = { aberto = livros.firstOrNull { it.id == h.id } }, modifier = Modifier.fillMaxWidth()) {
                        Text("${h.livro}, página ${h.pagina}\n${h.texto.take(200)}", Modifier.padding(14.dp))
                    }
                }
                val capas = if (busca.isBlank()) visiveis else visiveis.filter { normal(busca) in normal(it.nome) }
                if (busca.isNotBlank() && capas.isEmpty() && achados.isEmpty())
                    item(span = { GridItemSpan(2) }) { Text("Nada encontrado nos seus arquivos.", color = Color.Gray) }
                items(capas, key = { it.id }) { l -> Capa(l, CORES[(l.id.hashCode() and 0x7fffffff) % CORES.size]) { aberto = l } }
            }
        } else {
            val geral = livro.id.isEmpty()
            Conversa(livro, if (geral) livros.toList() else listOf(livro), falar, parar, voltar = { fechar() },
                renomear = { nome ->
                    val novo = livro.copy(nome = nome); salvar(ctx, novo)
                    livros[livros.indexOfFirst { it.id == livro.id }] = novo; aberto = novo
                },
                excluir = { apagar(ctx, livro); livros.removeAll { it.id == livro.id }; fechar() })
        }
    }
    if (festa > 0) key(festa) { Confete { festa = 0 } }
    if (parabens) AlertDialog({ parabens = false },
        confirmButton = { TextButton({ parabens = false }) { Text("Fechar") } },
        title = { Text("Parabéns, Rodrigo! 🎂") },
        text = { Text("Que o seu novo ano venha cheio de saúde, alegria e boas leituras.") })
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

private data class Msg(val texto: String, val minha: Boolean = false, val ver: Pair<Livro, Int>? = null, val favorito: Boolean = false, val leitura: Boolean = false)

@Composable
private fun Conversa(
    l: Livro, fontes: List<Livro>, falar: (String) -> Unit, parar: () -> Unit, voltar: () -> Unit,
    renomear: (String) -> Unit, excluir: () -> Unit,
) {
    val geral = l.id.isEmpty()
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("app", 0) }
    var chave by remember { mutableStateOf(prefs.getString("chave", "")!!) }
    var pedirChave by remember { mutableStateOf(false) }
    var confirmar by remember { mutableStateOf(false) }
    var renomeando by remember { mutableStateOf(false) }
    var grande by remember { mutableStateOf(prefs.getBoolean("grande", false)) }
    fun favoritos(): Set<String> = prefs.getStringSet("fav", emptySet())!!.toSet()
    val foto = remember(l.id) {
        if (!l.foto) null else runCatching {
            miniatura(arquivoFoto(ctx, l))?.asImageBitmap()
        }.getOrNull()
    }
    var texto by remember { mutableStateOf("") }
    var pensando by remember { mutableStateOf(false) }
    val msgs = remember { mutableStateListOf(Msg("Pergunte algo. Respondo com frases dos seus arquivos e mostro a página.")) }
    val lista = rememberLazyListState()
    LaunchedEffect(msgs.size) { lista.animateScrollToItem(msgs.lastIndex + if (foto != null) 1 else 0) }

    fun enviar(pedido: String, resumo: Boolean = false) {
        if (pedido.isBlank() || pensando) return
        msgs.add(Msg(pedido, true))
        if (fontes.isEmpty()) { msgs.add(Msg("Adicione um livro primeiro.")); return }
        if (chave.isEmpty()) {
            pensando = true
            escopo.launch {
                val r = withContext(Dispatchers.Default) {
                    if (resumo) resumir(fontes) else responder(pedido, fontes).ifEmpty { responder(ampliar(pedido), fontes) }
                }
                if (r.isEmpty()) msgs.add(Msg("Não encontrei nos seus arquivos."))
                else r.forEach { msgs.add(Msg("${it.texto}\n— ${it.livro.nome}, página ${it.pagina}", ver = it.livro to it.pagina - 1)) }
                pensando = false
            }
            return
        }
        val achados = if (resumo) emptyList() else buscar(ampliar(pedido), fontes)
        val trechos = if (achados.isNotEmpty())
            achados.take(8).joinToString("\n\n") { "[${it.livro}, página ${it.pagina}]\n${it.texto.take(3500)}" }
        else fontes.flatMap { f -> f.paginas.mapIndexed { i, p -> "[${f.nome}, página ${i + 1}]\n$p" } }.joinToString("\n\n").take(60000)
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
            if (!geral) TextButton({ confirmar = true }) { Text("Excluir", color = Color(0xFFFF6B6B)) }
        }
        Text(l.nome, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), lista, verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)) {
            foto?.let { item { Image(it, l.nome, Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(14.dp))) } }
            items(msgs) { m ->
                Box(Modifier.fillMaxWidth(), contentAlignment = if (m.minha) Alignment.CenterEnd else Alignment.CenterStart) {
                    Column(Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(20.dp))
                        .background(if (m.minha) Color(0xFF0A84FF) else Color(0xFF262628)).padding(14.dp, 10.dp)) {
                        Text(m.texto, fontSize = if (grande) 21.sp else 16.sp, lineHeight = if (grande) 28.sp else 22.sp)
                        m.ver?.let { (livro, i) ->
                            TextButton({ msgs.add(pagina(livro, i)) }) { Text(if (m.leitura) "Próxima página →" else "📖 Ver página") }
                        }
                        if (m.favorito) TextButton({
                            prefs.edit().putStringSet("fav", favoritos() - m.texto).apply(); msgs.remove(m)
                        }) { Text("Remover dos favoritos") }
                        if (!m.minha) Row {
                            TextButton({ falar(m.texto) }) { Text("Ouvir") }
                            TextButton(parar) { Text("Parar") }
                            TextButton({ prefs.edit().putStringSet("fav", favoritos() + m.texto).apply() }) { Text("☆") }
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
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            TextButton({ enviar("Faça um resumo curto.", true) }) { Text("✨ Resumir") }
            TextButton({
                val d = if (!geral) l else fontes.singleOrNull()
                if (d != null && d.paginas.isNotEmpty()) msgs.add(pagina(d, 0)) else msgs.add(Msg("Abra um livro da biblioteca para ler."))
            }) { Text("Ler") }
            TextButton({
                val f = favoritos()
                if (f.isEmpty()) msgs.add(Msg("Você ainda não salvou favoritos.")) else f.forEach { msgs.add(Msg(it, favorito = true)) }
            }) { Text("★ Favoritos") }
            if (!geral) TextButton({ renomeando = true }) { Text("Renomear") }
            TextButton({ grande = !grande; prefs.edit().putBoolean("grande", grande).apply() }) { Text("Aa") }
        }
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
    if (renomeando) {
        var nome by remember { mutableStateOf(l.nome) }
        AlertDialog({ renomeando = false },
            confirmButton = { TextButton({ if (nome.isNotBlank()) renomear(nome.trim()); renomeando = false }) { Text("Salvar") } },
            title = { Text("Novo nome") }, text = { OutlinedTextField(nome, { nome = it }, singleLine = true) })
    }
    if (confirmar) AlertDialog({ confirmar = false },
        confirmButton = { TextButton(excluir) { Text("Excluir") } },
        dismissButton = { TextButton({ confirmar = false }) { Text("Cancelar") } },
        title = { Text("Excluir \"${l.nome}\"?") })
}

private fun pagina(d: Livro, i: Int) = Msg(
    "${d.nome} · página ${i + 1} de ${d.paginas.size}\n\n${d.paginas[i].ifBlank { "(sem texto)" }}",
    ver = if (i + 1 < d.paginas.size) d to i + 1 else null,
    leitura = true,
)

private fun miniatura(f: java.io.File): Bitmap? =
    if (Build.VERSION.SDK_INT >= 28) ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { d, info, _ ->
        d.setTargetSampleSize(maxOf(1, maxOf(info.size.width, info.size.height) / 1200))
    } else BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = 4 })
