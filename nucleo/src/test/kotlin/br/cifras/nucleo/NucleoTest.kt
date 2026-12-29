package br.cifras.nucleo

import kotlin.test.*

class AcordesTest {
    @Test fun reconheceAcordesUsuais() {
        for (a in listOf("C", "F#m7", "Bb", "C7M", "Dm7(b5)", "Em7(5-)", "E4", "A7/9", "G/B", "D°", "Abº", "C9", "Cadd9", "Gsus4", "(Em", "D7+", "F#m7(11)", "Bm7/F#"))
            assertTrue(Acordes.ehAcorde(a), a)
        for (a in listOf("Deus", "Bom", "Ave", "Eu", "Da", "Do", "Amém", "Cantai", "Fé", "H7")) assertFalse(Acordes.ehAcorde(a), a)
    }

    @Test fun transpoeDeMeioEmMeioTom() {
        assertEquals("C#", Acordes.transpor("C", 1, false))
        assertEquals("Db", Acordes.transpor("C", 1, true))
        assertEquals("A/C#", Acordes.transpor("G/B", 2, false))
        assertEquals("(Bm7(5-)", Acordes.transpor("(Am7(5-)", 2, false))
        assertEquals("B7/9", Acordes.transpor("C7/9", -1, false))
        assertEquals("A#", Acordes.transpor("A#", 0, true)) // no original não reescreve nada
        var a = "F#m7/C#"
        repeat(12) { a = Acordes.transpor(a, 1, false) }
        assertEquals("F#m7/C#", a)
    }

    @Test fun detectaTom() {
        assertEquals("G", Acordes.detectarTom("G D Em C G D C G".split(" "))?.nome)
        assertEquals("Am", Acordes.detectarTom("Am F C G Am E7 Am".split(" "))?.nome)
        assertEquals("Dm", Acordes.detectarTom("Dm Gm C7 F A7 Dm".split(" "))?.nome)
        assertNull(Acordes.detectarTom(emptyList()))
    }
}

class LeitorCifraTest {
    @Test fun naoConfundeLetraComAcorde() {
        assertNull(LeitorCifra.acordesDaLinha("A Deus eu canto"))
        assertNull(LeitorCifra.acordesDaLinha("E a noite vem"))
        assertEquals(listOf("C", "G/B", "Am"), LeitorCifra.acordesDaLinha("Intro: C  G/B  Am (2x)")!!.map { it.texto })
        assertEquals(listOf("B7", "Em", "A7"), LeitorCifra.acordesDaLinha("B7    Em A      7")!!.map { it.texto })
    }

    @Test fun leTomSecoesEChordPro() {
        val c = LeitorCifra.ler("Tom: A\n[Intro] A E\n\n[Refrão]\nA      E\nCanto assim\n{c: Ponte}\n[D]Vem ca[A]ntar")
        assertEquals("A", c.tomOriginal?.nome)
        assertEquals(listOf(TipoLinha.ACORDES, TipoLinha.VAZIA, TipoLinha.SECAO, TipoLinha.LETRA, TipoLinha.SECAO, TipoLinha.LETRA), c.linhas.map { it.tipo })
        assertEquals(Linha(TipoLinha.LETRA, "Vem cantar", listOf(AcordePos(0, "D"), AcordePos(6, "A"))), c.linhas.last())
        assertEquals("F", LeitorCifra.ler("Tom: G (forma dos acordes no tom de F)\nF\nLa la").tomOriginal?.nome)
        assertEquals("Bm", LeitorCifra.ler("so letra", "Canto (Bm)").tomOriginal?.nome)
    }

    @Test fun repeteORefraoSoQuandoSabeQualE() {
        val c = LeitorCifra.ler("REF\nG\nVem luz\n\n1. Primeira\nREF\n\n2. Segunda\nREF")
        assertEquals(3, c.linhas.count { it.texto == "Vem luz" })
        // Refrão sem texto rotulado: não pode copiar a estrofe seguinte
        val d = LeitorCifra.ler("Primeira estrofe\n\nParte forte\n\nRefrão\n\nOutra estrofe\n\nRefrão")
        assertEquals(1, d.linhas.count { it.texto == "Outra estrofe" })
    }

    @Test fun tiraMolduraETitulo() {
        val c = LeitorCifra.ler("Comunhão\n   ________\n   Meu Canto (12)\n   ________\n\nG\nVem luz", "Meu Canto ( 12 )")
        assertEquals(listOf("Comunhão", "", "Vem luz"), c.linhas.map { it.texto })
        assertEquals(TipoLinha.NOTA, c.linhas[0].tipo)
    }
}

class BibliotecaTest {
    @Test fun deixaOTercoDeFora() {
        for (n in listOf("Musicas do terço - 04 (adoração)", " MÚSICAS_DO_TERCO.pdf", "Terço")) assertFalse(entraNaBiblioteca(n), n)
        for (n in listOf("Terceiro canto", "Canto (D)")) assertTrue(entraNaBiblioteca(n), n)
    }

    @Test fun divideEmPalavrasSemPerderPosicao() {
        val l = Linha(TipoLinha.LETRA, "Vem cantar", listOf(AcordePos(0, "D"), AcordePos(6, "A"), AcordePos(14, "G")))
        assertEquals(listOf(listOf(Pedaco("D", "Vem ")), listOf(Pedaco(null, "ca"), Pedaco("A", "ntar    ")), listOf(Pedaco("G", " "))), l.palavras())
        assertEquals("ramos sao", listOf("ra…mos", "são").flatMap(::palavrasDe).joinToString(" ").semAcentos())
        assertEquals(listOf("nasceu", "nos"), palavrasDe("Nasceu-nos"))
        assertEquals("vem, o", chaveAlfabetica("04 - Vem, ó"))
    }
}

class VersoIgualAoTituloTest {
    @Test fun primeiroVersoNaoSomeComOTitulo() {
        fun versos(t: String) = LeitorCifra.ler(t, "Vem luz do dia (D)").linhas.filter { it.tipo == TipoLinha.LETRA }.map { it.texto }
        assertEquals(listOf("Vem luz do dia", "Clareia"), versos("Vem luz do dia\nTom: D\nREF\nD    A\nVem luz do dia\nG\nClareia"))
        assertEquals(listOf("Vem luz do dia", "Clareia"), versos("D    A\nVem luz do dia\nG\nClareia"))
        assertEquals(listOf("Vem luz do dia", "Clareia"), versos("Vem luz do dia\nClareia")) // só letra, sem título
        assertEquals(listOf("Vem luz do dia", "Clareia"), versos("  Vem luz do dia\n\nVem luz do dia\nClareia"))
    }
}

class ExtratoresTest {
    @Test fun leTodosOsFormatosDeTexto() {
        for (ext in listOf("doc", "docx", "rtf", "odt")) {
            val c = LeitorCifra.ler(Extratores.extrair("ex.$ext", javaClass.getResourceAsStream("/ex.$ext")!!.readBytes()), "Exemplo")
            assertEquals("D", c.tomOriginal?.nome, ext)
            val l = c.linhas.filter { it.tipo == TipoLinha.LETRA }
            assertEquals(listOf(Linha(TipoLinha.LETRA, "Canto a canção da manhã", listOf(AcordePos(0, "D"), AcordePos(14, "A7"))),
                Linha(TipoLinha.LETRA, "Luz que não se apaga", listOf(AcordePos(0, "Bm"), AcordePos(11, "G")))), l, ext)
        }
        assertEquals("ação", Extratores.extrair("a.txt", "ação".toByteArray(charset("windows-1252"))))
    }
}

class SeguidorTest {
    private val letra = """
        Quando a manhã clareia o monte
        Eu levanto a minha voz
        Canta comigo toda a terra
        Canta comigo toda a terra
        A alegria mora em nós

        Refrão
        Luz da estrela, vem guiar
        Nosso barco sobre o mar

        Quando a tarde cobre a serra
        Eu descanso o coração
        Canta comigo toda a terra
        A alegria é uma canção

        Refrão
    """.trimIndent()
    private val linhas = LeitorCifra.ler(letra).linhas
    private fun linha(t: String, n: Int = 0) = linhas.withIndex().filter { it.value.texto.startsWith(t) }[n].index

    /** Canta aos poucos, como o reconhecedor entrega: hipóteses parciais e depois a definitiva. */
    private fun Seguidor.cantar(frase: String): Int {
        val p = frase.split(" ")
        for (i in 1 until p.size) ouvir(p.take(i).joinToString(" "), false)
        ouvir(frase, true)
        return linhaCantada
    }

    @Test fun acompanhaDoComecoAoFimComRepeticoes() {
        val s = Seguidor(linhas)
        assertEquals(-1, s.linhaAtual)
        assertEquals(linha("Quando a manhã"), s.cantar("quando a manhã clareia o monte"))
        assertEquals(linha("Eu levanto"), s.linhaAtual) // verso terminado: destaca o próximo
        assertEquals(linha("Eu levanto"), s.cantar("eu levanto a minha voz"))
        assertEquals(linha("Canta comigo", 0), s.cantar("canta comigo toda a terra"))
        assertEquals(linha("Canta comigo", 1), s.cantar("canta comigo toda a terra"))
        assertEquals(linha("A alegria mora"), s.cantar("a alegria mora em nós"))
    }

    @Test fun toleraErrosEPalavrasPerdidas() {
        val s = Seguidor(linhas)
        s.cantar("quando manhã clareia monte")
        assertEquals(linha("Eu levanto"), s.cantar("levanta minha [unk] voz"))
        assertEquals(linha("Canta comigo", 0), s.cantar("canta migo toda"))
    }

    @Test fun ruidoNaoMoveATela() {
        val s = Seguidor(linhas)
        s.cantar("quando a manhã clareia o monte")
        val antes = s.linhaAtual
        s.cantar("[unk]"); s.cantar("a"); s.cantar("o que é isso rapaz")
        assertEquals(antes, s.linhaAtual)
    }

    @Test fun voltaAoRefraoEContinuaDeOndeTocou() {
        val s = Seguidor(linhas)
        // Sem o "Refrão" final por extenso, cantar o refrão de novo é voltar na folha.
        val semRepeticao = linhas.take(linha("A alegria é") + 1)
        val v = Seguidor(semRepeticao)
        for (x in listOf(s, v)) {
            x.irPara(linha("Quando a tarde"))
            x.cantar("quando a tarde cobre a serra")
            x.cantar("eu descanso o coração")
            x.cantar("canta comigo toda a terra")
            assertEquals(linha("A alegria é"), x.cantar("a alegria é uma canção"))
            x.cantar("luz da estrela vem guiar")
        }
        assertEquals(linha("Nosso barco", 1), s.cantar("nosso barco sobre o mar"))
        assertEquals(linha("Nosso barco", 0), v.cantar("nosso barco sobre o mar"))
    }

    @Test fun linkDaPasta() {
        val id = "1AbC-dEf_GhIjKlMnOpQrStUv"
        for (l in listOf("https://drive.google.com/drive/folders/$id", " Veja: https://drive.google.com/drive/u/0/folders/$id?usp=drive_link\n", "https://drive.google.com/drive/mobile/folders/$id?usp=sharing", "https://drive.google.com/open?id=$id&usp=drive_fs"))
            assertEquals(id, PastaPublica.idDoLink(l))
        for (l in listOf("", "https://drive.google.com/file/d/$id/view", "https://exemplo.com/drive/folders/$id", "https://drive.google.com/drive/my-drive")) assertEquals(null, PastaPublica.idDoLink(l))
    }

    @Test fun paginaDaPasta() {
        fun entrada(id: String, link: String, nome: String, data: String, mime: String = "") = """<div class="flip-entry" id="entry-$id" tabindex="0" role="link"><div class="flip-entry-info"><a href="$link" target="_blank"><div class="flip-entry-list-icon"><img src="https://drive-thirdparty.googleusercontent.com/16/type/$mime" alt=""/></div><div class="flip-entry-title">$nome</div></a></div><div class="flip-entry-last-modified"><div>$data</div></div></div>"""
        val hoje = java.time.LocalDate.of(2026, 1, 10)
        val itens = PastaPublica.ler("<html><div class=\"flip-entries\">" +
            entrada("a", "https://docs.google.com/document/d/a/edit?usp=drive_web", "M&atilde;e &amp; Filho &#39;C&#39;".replace("&atilde;", "ã"), "6/25/22") +
            entrada("b", "https://drive.google.com/file/d/b/view?usp=drive_web", "Glória", "Dec 3", "application/pdf") +
            entrada("c", "https://drive.google.com/drive/folders/c", "Natal", "3:15 pm") +
            entrada("d", "https://docs.google.com/spreadsheets/d/d/edit", "Escala", "?"), hoje)!!
        assertEquals(listOf("Mãe & Filho 'C'", "Glória", "Natal", "Escala"), itens.map { it.nome })
        assertEquals(listOf(ItemPasta.Tipo.DOCUMENTO, ItemPasta.Tipo.ARQUIVO, ItemPasta.Tipo.PASTA, ItemPasta.Tipo.OUTRO), itens.map { it.tipo })
        assertEquals(listOf("2022-06-25", "2025-12-03", "2026-01-10", "1970-01-01"), itens.map { java.time.Instant.ofEpochMilli(it.modificado).toString().take(10) })
        assertEquals("application/pdf", itens[1].mime)
        assertEquals(null, PastaPublica.ler("<!DOCTYPE html><title>Sign in</title>"))
        assertEquals(emptyList<ItemPasta>(), PastaPublica.ler("<div class=\"flip-entries\"></div>"))
    }

    @Test fun linhaSoDeAcordesComRecuo() {
        val l = LeitorCifra.ler("          G        A7   D\n\nSem letra colada").linhas.first()
        assertEquals(TipoLinha.ACORDES, l.tipo)
        for (a in l.acordes) assertEquals(a.texto, l.texto.substring(a.coluna, a.coluna + a.texto.length))
    }

    /** Quebra de linha no começo do parágrafo da letra: os acordes de cima continuam sendo dela. */
    @Test fun quebraSoltaEntreAcordesELetra() {
        fun p(vararg partes: String) = "<w:p><w:r>" + partes.joinToString("<w:br/>") { "<w:t xml:space=\"preserve\">$it</w:t>" } + "</w:r></w:p>"
        fun ler(corpo: String): List<Linha> {
            val zip = java.io.ByteArrayOutputStream()
            java.util.zip.ZipOutputStream(zip).use { z -> z.putNextEntry(java.util.zip.ZipEntry("word/document.xml")); z.write("<w:document xmlns:w=\"w\"><w:body>$corpo</w:body></w:document>".toByteArray()) }
            return LeitorCifra.ler(Extratores.extrair("a.docx", zip.toByteArray())).linhas
        }
        val esperado = ler(p("     G       D") + p("Canta minha voz"))
        assertEquals(TipoLinha.LETRA, esperado.single().tipo)
        assertEquals(listOf("G", "D"), esperado.single().acordes.map { it.texto })
        assertEquals(esperado, ler(p("     G       D") + p("", "Canta minha voz")))
        assertEquals(esperado, ler(p("     G       D", "") + p("Canta minha voz")))
        // Parágrafo vazio de verdade: introdução separada da letra
        assertEquals(listOf(TipoLinha.ACORDES, TipoLinha.VAZIA, TipoLinha.LETRA), ler(p("G   D") + p("") + p("Canta minha voz")).map { it.tipo })
    }

    private fun docx(corpo: String): List<Linha> {
        val zip = java.io.ByteArrayOutputStream()
        java.util.zip.ZipOutputStream(zip).use { z -> z.putNextEntry(java.util.zip.ZipEntry("word/document.xml")); z.write("<w:document xmlns:w=\"w\"><w:body>$corpo</w:body></w:document>".toByteArray()) }
        return LeitorCifra.ler(Extratores.extrair("a.docx", zip.toByteArray())).linhas
    }
    private fun par(t: String, pPr: String = "", rPr: String = "") = "<w:p><w:pPr>$pPr</w:pPr><w:r><w:rPr>$rPr</w:rPr><w:t xml:space=\"preserve\">$t</w:t></w:r></w:p>"

    @Test fun caracteresInvisiveisNaoEscondemAcordes() {
        val normal = docx(par("     G       D") + par("Canta minha voz"))
        assertEquals(normal, docx(par("\u200B     G    \u200B   D") + par("Canta\u200B minha voz")))
        assertEquals(TipoLinha.LETRA, LeitorCifra.ler("\u200B  G\u00A0\u00A0\u00A0D\u200B\nCanta minha voz").linhas.single().tipo)
        assertEquals(2, LeitorCifra.ler("\u200B  G   D\nCanta minha voz").linhas.single().acordes.size)
    }

    @Test fun recuoDoParagrafoMoveOAcorde() {
        val recuo = "<w:ind w:left=\"720\"/>" // 36 pontos
        val juntos = docx(par("        G", recuo) + par("Canta minha voz", recuo)).single()
        assertEquals(docx(par("        G") + par("Canta minha voz")).single(), juntos)
        val soALetra = docx(par("                   G") + par("Canta minha voz", recuo)).single()
        assertTrue(soALetra.acordes.single().coluna < docx(par("                   G") + par("Canta minha voz")).single().acordes.single().coluna)
    }

    @Test fun autorADireitaFicaDiscreto() {
        fun autor(nome: String) = "<w:p><w:pPr><w:jc w:val=\"right\"/></w:pPr><w:r><w:t>$nome</w:t></w:r></w:p>"
        // Nome comprido, colado na música, continua sendo o autor e não vira letra
        val l = docx(autor("Waldeci Farias / Dom Navarro") + par("G      D") + par("Canta minha voz"))
        assertEquals(listOf(TipoLinha.AUTOR, TipoLinha.VAZIA, TipoLinha.LETRA), l.map { it.tipo })
        assertEquals("Waldeci Farias / Dom Navarro", l.first().texto)
        assertEquals(TipoLinha.LETRA, docx(par("Canta minha voz")).single().tipo)
        assertEquals(listOf("Pe. José", "Comunhão", "", "Vem luz"), docx(par("Comunhão") + par("") + autor("Pe. José") + par("Vem luz")).map { it.texto })
    }

    @Test fun fonteLargaEntraNaMedida() {
        fun coluna(fonte: String) = docx(par("                    G") + par("Perdão Senhor pelos males", rPr = "<w:rFonts w:ascii=\"$fonte\"/>")).single().acordes.single().coluna
        assertTrue(coluna("Comfortaa") < coluna("Arial"))
    }

    @Test fun avisosEPontoNaLinhaDeAcordes() {
        val l = LeitorCifra.ler("A       E.       B   2x\nVossos sete dons, vossos dons").linhas.single()
        assertEquals(listOf("A", "E.", "B", "2x"), l.acordes.map { it.texto })
        assertEquals(listOf("B", "F#.", "C#", "2x"), l.acordes.map { Acordes.transpor(it.texto, 2, false) })
    }

    @Test fun molduraETituloDoTopo() {
        for (nome in listOf("Noite Feliz", "D - Noite Feliz (1562)", "Cópia de Noite Feliz", "Noite Felis")) {
            val c = LeitorCifra.ler("Final      ______________\n\n   Noite Feliz                     _            ____________\n\nD       A\nDorme em pa____z", nome)
            assertEquals(listOf("Final", "Dorme em pa____z"), c.linhas.map { it.texto }.filter { it.isNotEmpty() }, nome)
            assertEquals(TipoLinha.NOTA, c.linhas.first().tipo)
        }
    }

    @Test fun tituloComErroDeDigitacao() {
        fun topo(titulo: String, texto: String) = LeitorCifra.ler(texto, titulo).linhas.first { it.texto.isNotBlank() }.texto
        assertEquals("Um verso", topo("Eis o Tempo de Converção (2022)", "Eis O Tempo de Conversão (2022)\n\nD\nUm verso"))
        assertEquals("Eis o tempo de cantar", topo("Eis o Tempo de Conversão", "Eis o tempo de cantar\n\nD\nUm verso"))
    }

    @Test fun paragrafosVaziosNaoSoltamAcordesEspalhados() {
        assertEquals(TipoLinha.LETRA, docx(par("C                          G") + par("") + par("Cantar a beleza da vida")).single().tipo)
    }

    @Test fun pdfComEspacosEspeciais() {
        fun linha(t: String, y: Double) = t.mapIndexed { i, c -> MontadorPdf.Glifo(c.toString(), 10.0 + i * 5, y, 5.0, 10.0) }
        fun ler(e: Char) = LeitorCifra.ler(MontadorPdf.montar(listOf(linha("     G    D".replace(' ', e), 10.0) + linha("Canta minha voz".replace(' ', e), 22.0))))
        assertEquals(ler(' '), ler('\u00A0'))
        assertEquals(listOf(5, 10), ler('\u00A0').linhas.single().acordes.map { it.coluna })
    }

    @Test fun playlistPeloLink() {
        val a = "1AbC_defGhiJklMnoPqrStuVwx-YzA0123"; val b = "1zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz-"
        for (tom in -5..6) assertEquals(tom, Convite.ler(Convite("x", listOf(a to tom)).link())!!.musicas.single().second)
        val c = Convite("Missa de Páscoa – 10h", listOf(b to 2, a to 0))
        val m = c.mensagem { mapOf(a to "Santo", b to "Glória (C)")[it] }
        assertEquals("*Missa de Páscoa – 10h*\n1. Glória (D)\n2. Santo\n", m.substringBefore("\nToque"))
        assertEquals(c, Convite.ler(m)); assertEquals(c, Convite.ler("Fulano: $m\n\nenviado hoje."))
        assertTrue(Regex("https://\\S+#lista=[\\w.-]+[a-l]").matches(c.link()))
        for (ruim in listOf("", "oi", "https://x/#pasta=abc", "lista=TQ", "lista=TQ.curto", "lista=TQ.<b>", "lista=TQ.$a")) assertEquals(null, Convite.ler(ruim), ruim)
        assertEquals("Playlist", Convite.ler("lista=.${a}f")!!.nome)
    }

    @Test fun soLetraTiraAsCifrasSemMudarAsPosicoes() {
        val c = LeitorCifra.ler("Introdução: \nC  G  Am\n\nC        G\nCanta   a minha voz\n\nSolo\nC G\n\nRefrão\nAm     F\nAleluia, aleluia\n\nE|---0---2---|\nB|---1---3---|\n\nAmém")
        val l = c.linhasSoLetra()
        assertEquals(c.linhas.size, l.size)
        val s = c.soLetra()
        assertEquals(listOf("Canta a minha voz", "", "Refrão", "Aleluia, aleluia", "", "Amém"), s.linhas.map { it.texto })
        assertTrue(!s.temAcordes)
        assertEquals(c.linhas.indexOfFirst { it.texto.startsWith("Aleluia") }, l.indexOfFirst { it?.texto?.startsWith("Aleluia") == true })
    }
}
