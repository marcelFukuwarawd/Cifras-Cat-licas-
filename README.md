# Cifras Católicas

Aplicativo Android para ler e tocar as cifras de uma pasta do Google Drive (`Musica_Catolicas`).

- **Sempre online:** a lista e as letras vêm da pasta. O conteúdo das músicas não é gravado no aparelho.
- **Biblioteca:** ordem alfabética, lupa, filtro por letra, data de envio, tamanho e formato.
- **Leitura:** Google Docs, PDF, Word (`.doc`/`.docx`), ODT, RTF e TXT. Cada acorde fica sobre a mesma sílaba do arquivo.
- **Tom:** sobe e desce de meio em meio tom. O tom original aparece em dourado.
- **Seguir o canto:** reconhece a voz no próprio aparelho e rola a tela até o verso cantado.
- **Playlists** com nome livre.

Arquivos com "terço" no nome ficam de fora.

## Conectar à pasta

No app: menu ⋮ > *Conexão com o Google Drive*. O leitor instalado na conta do dono da pasta está em
[`app/src/main/assets/google-drive.gs`](app/src/main/assets/google-drive.gs) e só lê arquivos.
O link gerado vale como senha da pasta: não o publique.

## Gerar o APK

Requer JDK 17+ e Android SDK 35.

```sh
./baixar-modelo.sh             # modelo de voz em português (~31 MB)
./gradlew :app:assembleRelease # app/build/outputs/apk/release/app-release.apk
```

Para que atualizações instalem por cima da versão anterior, use sempre a mesma chave. Crie `assinatura.properties`
na raiz (fora do Git) com `arquivo`, `senha` e `apelido`. Sem ele, o APK usa a chave de depuração.

Testes: `./gradlew :nucleo:test :app:testDebugUnitTest`

## Organização

- `nucleo/`: Kotlin puro. Leitura dos formatos, acordes, transposição e o seguidor da letra.
- `app/`: telas em Jetpack Compose, acesso ao Drive e reconhecimento de voz ([Vosk](https://alphacephei.com/vosk/), Apache 2.0).
- Fonte Lora, licença OFL (`licencas/`).
