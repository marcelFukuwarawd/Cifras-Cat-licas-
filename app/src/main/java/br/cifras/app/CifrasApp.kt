package br.cifras.app

import android.app.Application
import br.cifras.app.dados.Biblioteca
import br.cifras.nucleo.PastaPublica
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class CifrasApp : Application() {
    val biblioteca by lazy {
        val trocas = BuildConfig.TROCAS.split(';').filter { ' ' in it }.associate { it.substringBefore(' ') to it.substringAfter(' ') }
        Biblioteca(this, pastaInicial = PastaPublica.idDoLink(BuildConfig.PASTA_INICIAL), trocas = trocas)
    }

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
    }
}
