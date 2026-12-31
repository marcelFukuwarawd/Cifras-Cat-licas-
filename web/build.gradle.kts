import org.jetbrains.kotlin.gradle.dsl.JsModuleKind

// O mesmo código do módulo :nucleo, compilado para o navegador. O que ele usa do Java está refeito em src/jsMain.
plugins { id("org.jetbrains.kotlin.multiplatform") }

kotlin {
    js(IR) {
        browser()
        binaries.executable()
        compilerOptions { moduleKind.set(JsModuleKind.MODULE_ES); sourceMap.set(false) }
    }
    sourceSets.jsMain {
        kotlin.srcDir("../nucleo/src/main/kotlin")
        // As regras que não dependem do Android: classificação, sugestões, busca no YouTube e os dias da liturgia.
        kotlin.srcDir(layout.buildDirectory.dir("regras"))
        kotlin.exclude("**/PastaPublica.kt") // no navegador a lista vem pela API do Drive
        languageSettings.optIn("kotlin.js.ExperimentalJsExport")
    }
}

val regras = tasks.register<Sync>("regras") {
    from("../app/src/main/java/br/cifras/app/dados") { include("Tipos.kt", "Sugestoes.kt", "CantosDoDia.kt", "Temas.kt", "YouTube.kt") }
    into(layout.buildDirectory.dir("regras"))
}
tasks.matching { it.name.startsWith("compile") && it.name.endsWith("KotlinJs") }.configureEach { dependsOn(regras) }

/** ./gradlew :web:publicar atualiza docs/nucleo e docs/liturgia, as partes geradas do site. */
tasks.register<Sync>("publicar") {
    dependsOn("compileProductionExecutableKotlinJs")
    from(layout.buildDirectory.dir("compileSync/js/main/productionExecutable/kotlin")) { include("*.mjs") }
    into(rootProject.file("docs/nucleo"))
    finalizedBy("calendario")
}
tasks.register<Sync>("calendario") {
    from("../app/src/main/assets/liturgia")
    into(rootProject.file("docs/liturgia"))
}
