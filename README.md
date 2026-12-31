# Cifras Católicas

Aplicativo Android para ler e tocar as cifras de uma pasta do Google Drive.

- **Sempre online:** a lista e as letras vêm da pasta. O conteúdo das músicas não é gravado no aparelho.
- **Biblioteca:** ordem alfabética, lupa, filtro por letra, data de edição e formato.
- **Leitura:** Google Docs, PDF, Word (`.doc`/`.docx`), ODT, RTF e TXT. Cada acorde fica sobre a mesma sílaba do arquivo.
- **Tom:** sobe e desce de meio em meio tom. O tom original aparece em dourado.
- **Seguir o canto:** reconhece a voz no próprio aparelho e rola a tela até o verso cantado.
- **Karaokê:** toca os acordes da cifra no compasso e no tom escolhidos, com som de violino, violão ou órgão calculado no aparelho. A cifra não traz o ritmo: a duração de cada acorde vem das sílabas (`Karaoke.kt`), e o compasso e a velocidade se ajustam em cada música. Uma linha "Compasso: 3/4" no arquivo já deixa escolhido.
- **Rolagem automática:** a letra sobe sozinha, sem microfone, na velocidade escolhida para cada música.
- **Só a letra:** chave na tela inicial que esconde as cifras de todas as músicas, para quem só canta.
- **Playlists** com nome livre e músicas que mudam de lugar arrastando a alça. Podem ir pelo WhatsApp: o link leva a lista e os tons dentro dele (`Convite.kt`), sem servidor, e vale entre Android e iPhone.
- **Folheto em PDF:** a playlist inteira num arquivo só, uma música por folha A4, com as cifras ou só com a letra.

Arquivos com "terço" no nome ficam de fora.

## Escolher a pasta

No Google Drive, compartilhe a pasta com "Qualquer pessoa com o link" (Leitor) e cole o link no app.
O app só lê: usa a página pública da pasta e o download dos arquivos, sem conta nem chave.
O Google não informa ali o tamanho nem a data de envio, só o dia da última edição.

## Gerar o APK

Requer JDK 17+ e Android SDK 35.

```sh
./baixar-modelo.sh             # modelo de voz em português (~31 MB)
./gradlew :app:assembleRelease # app/build/outputs/apk/release/app-release.apk
```

Para que atualizações instalem por cima da versão anterior, use sempre a mesma chave. Crie `assinatura.properties`
na raiz (fora do Git) com `arquivo`, `senha` e `apelido`. Sem ele, o APK usa a chave de depuração.

Para o app já vir com uma pasta escolhida, acrescente `pasta=<link da pasta>` a `local.properties` (também fora do Git).
Ela pode ser trocada depois em "Pasta das músicas". Sem essa linha, o app pede o link ao abrir.

A classificação de uma música pode vir escondida no nome do arquivo no Drive, em caracteres invisíveis (`esconder` em `Sugestoes.kt`). Sem ela, vale a lista de `Sugestoes.kt`.

Se as músicas mudarem de pasta, `trocas.txt` (também fora do Git) diz `código-antigo código-novo` por linha, da pasta e de cada arquivo: na primeira abertura, o app leva playlists, tons e classificações para os arquivos novos.

Testes: `./gradlew :nucleo:test :app:testDebugUnitTest`

## Organização

- `nucleo/`: Kotlin puro. Leitura dos formatos, acordes, transposição, desenho e som dos acordes no violão e o seguidor da letra.
- `app/`: telas em Jetpack Compose, acesso ao Drive e reconhecimento de voz ([Vosk](https://alphacephei.com/vosk/), Apache 2.0).
- Fonte Lora, licença OFL (`licencas/`).

## Versão para iPhone (navegador)

A pasta `docs/` é o mesmo aplicativo feito para o navegador: abre no Safari e vai para a tela de início como um app.
Exige iOS 16.4 ou mais novo. A leitura das cifras, os tons e o acompanhamento da voz são o código de `nucleo/`, compilado para o navegador
pelo módulo `web/`; a voz é o mesmo modelo do Vosk, e o som não sai do aparelho.

**Publicar:** em Settings › Pages, escolha "Deploy from a branch", o ramo e a pasta `/docs`.

**Chave do Google:** o Google só mostra a lista de uma pasta a um site que tenha uma chave de API (gratuita). No Google Cloud, crie um projeto,
ative a "Google Drive API" e crie uma chave de API restrita a essa API e ao endereço do site (`https://<usuário>.github.io/*`).

**Pasta e chave não ficam no repositório.** Elas vão no próprio endereço do aplicativo, `…/#pasta=<código>&chave=<chave>`, que se monta sozinho
depois de preenchidas uma vez em "Pasta das músicas". Ao trocar de pasta, playlists, tons e classificações passam para as músicas de mesmo nome. Quem ainda está na pasta antiga passa sozinho para a nova: o código dela está cifrado em `MUDANCA` (`docs/dados.js`), e a chave é o código da antiga. Quem adiciona esse endereço à tela de início já recebe o app com a pasta.

Depois de mudar `nucleo/`, o calendário ou as regras em `app/…/dados` (`Tipos.kt`, `Sugestoes.kt`, `CantosDoDia.kt`, `Temas.kt`, `YouTube.kt`), rode `./gradlew :web:publicar` para atualizar `docs/nucleo` e `docs/liturgia`. `docs/modelo-pt.tar.gz` é o modelo baixado por `baixar-modelo.sh`.
As telas ficam em `docs/app.js`, a folha A4 em `docs/folha.js`, o desenho dos acordes em `docs/acorde.js`, o karaokê em `docs/karaoke.js`, o acesso ao Drive em `docs/dados.js` e as leituras em `docs/liturgia.js`.

## Liturgia

O calendário (`app/src/main/assets/liturgia`, 2026 a 2035) foi gerado com o [romcal](https://github.com/romcal/romcal) (licença MIT), calendário do Brasil: só datas, nomes, cores e ciclos. As leituras não ficam no aplicativo; são lidas na hora do serviço comunitário [Liturgia Diária](https://github.com/Dancrf/liturgia-diaria). As sugestões de músicas seguem as regras de `dados/CantosDoDia.kt`.
