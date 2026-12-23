package br.cifras.app

import android.app.Application
import br.cifras.app.dados.Biblioteca
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class CifrasApp : Application() {
    val biblioteca by lazy { Biblioteca(this) }

    override fun onCreate() {
        super.onCreate()
        PDFBoxResourceLoader.init(this)
    }
}
