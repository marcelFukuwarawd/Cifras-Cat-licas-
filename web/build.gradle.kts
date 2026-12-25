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
        kotlin.exclude("**/PastaPublica.kt") // no navegador a lista vem pela API do Drive
        languageSettings.optIn("kotlin.js.ExperimentalJsExport")
    }
}

/** ./gradlew :web:publicar atualiza docs/nucleo, a parte gerada do site. */
tasks.register<Sync>("publicar") {
    dependsOn("compileProductionExecutableKotlinJs")
    from(layout.buildDirectory.dir("compileSync/js/main/productionExecutable/kotlin")) { include("*.mjs") }
    into(rootProject.file("docs/nucleo"))
}
