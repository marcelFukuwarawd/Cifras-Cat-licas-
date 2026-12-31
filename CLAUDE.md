# Documentos das músicas (Google Docs)

- Ao criar ou corrigir uma música, deixar o título centralizado na página, mantendo a diagramação das outras folhas: título azul com linha em cima e embaixo, letra preta, cifras em vermelho escuro.
- Pôr o autor da música logo abaixo do título, alinhado à direita, em letra preta 11, só dentro da folha (nunca no nome do arquivo, fora a exceção abaixo). Manter a linha em branco bem pequena entre o título e o autor, que o app usa para reconhecer o título. Se não achar o autor em fonte confiável, deixar sem e avisar.
- Nunca deixar a letra toda em caixa alta: maiúscula só no começo de cada verso ou frase, em nomes próprios (Deus, Senhor, Jesus, Espírito, Maria, Igreja...) e nos pronomes e artigos que se referem a Deus ("para Ti", "Vossa bondade", "quem O recebe", "para O Senhor"). Os que se referem a Nossa Senhora ficam em minúscula.
- Indicar sempre o refrão: linha "Refrão:" (preta, negrito, do tamanho da letra) logo acima da primeira linha de cifras dele. Conferir se a folha continua com uma página só.
- Se já houver na pasta uma música de nome igual ou parecido, pôr o autor entre parênteses depois do nome, no arquivo e no título da folha, para diferenciar: "Perdão, Senhor (Pe. Nereu) (227)".
- Se um arquivo já criado antes não estiver mais na pasta, não repor: muito provavelmente o usuário o editou, trocou o nome ou apagou por haver música parecida.

# Alterações no aplicativo

- Quando o usuário pedir alguma alteração no app, fazer somente no APK para Android. Não mexer na versão para iPhone (`docs/`, nem rodar `./gradlew :web:publicar`), a não ser que ele peça.

# Classificação das músicas novas

- Ao criar uma música, já classificá-la sem gerar versão nova do app: acrescentar ao fim do nome do arquivo no Drive (antes de `.pdf`, se houver) o código invisível de `esconder(...)`, em `app/src/main/java/br/cifras/app/dados/Sugestoes.kt`. A classificação não deve aparecer no nome nem no documento.
- Logo depois desse código, acrescentar também o de `esconderEtiquetas(...)`, em `app/src/main/java/br/cifras/app/dados/Temas.kt`: os tempos ou dias da liturgia em que a música cabe e os temas da letra. É com eles que a aba Liturgia combina a música com as leituras do dia.
