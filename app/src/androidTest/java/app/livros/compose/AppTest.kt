package app.livros.compose

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.File

class AppTest {
    @get:Rule val tela = createAndroidComposeRule<MainActivity>()
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val tinta = Paint().apply { textSize = 48f; color = -16777216 }

    private fun pdf(): File {
        val f = File(ctx.cacheDir, "teste.pdf")
        val d = PdfDocument()
        val p = d.startPage(PdfDocument.PageInfo.Builder(600, 800, 1).create())
        p.canvas.drawText("O gato dorme na sala.", 40f, 100f, tinta)
        d.finishPage(p); f.outputStream().use { d.writeTo(it) }; d.close()
        return f
    }

    @Test fun lePdfEResponde() = runBlocking<Unit> {
        PDFBoxResourceLoader.init(ctx)
        val l = importar(ctx, Uri.fromFile(pdf())) {}
        assertTrue(l.paginas.toString(), l.paginas[0].contains("gato"))
        assertTrue(responder("onde dorme o gato", listOf(l)).isNotEmpty())
        salvar(ctx, l); assertTrue(carregar(ctx).any { it.id == l.id }); apagar(ctx, l)
    }

    @Test fun leFoto() = runBlocking<Unit> {
        val b = Bitmap.createBitmap(800, 300, Bitmap.Config.ARGB_8888)
        b.eraseColor(-1); Canvas(b).drawText("BIBLIOTECA", 100f, 170f, Paint(tinta).apply { textSize = 90f })
        val f = File(ctx.cacheDir, "foto.png"); f.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val l = importar(ctx, Uri.fromFile(f)) {}
        assertTrue(l.paginas.toString(), l.paginas[0].uppercase().contains("BIBLIOTECA"))
        apagar(ctx, l)
    }

    @Test fun navegaPeloApp() {
        tela.mainClock.autoAdvance = false // há animações sem fim
        fun passa() = tela.mainClock.advanceTimeBy(5000)
        fun toca(t: String) { tela.onNodeWithText(t).performClick(); passa() }
        passa(); toca("Entrar"); toca("Fechar"); tela.onNodeWithText("Meus Livros").assertExists()
        tela.onNode(hasScrollAction() and hasAnyDescendant(hasText("Meus Livros"))).performScrollToNode(hasText("Perguntar")); passa()
        toca("Perguntar"); toca("Ler"); toca("★ Favoritos"); toca("Aa"); toca("✨ Resumir")
        toca("‹ Biblioteca")
    }
}
