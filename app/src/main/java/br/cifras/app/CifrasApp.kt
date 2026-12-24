package br.cifras.app

import android.app.Application
import br.cifras.app.dados.Biblioteca
import br.cifras.nucleo.PastaPublica
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class CifrasApp : Application() {
    val biblioteca by lazy { Biblioteca(this, pastaInicial = PastaPublica.idDoLink(BuildConfig.PASTA_INICIAL)) }

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
    }
}
