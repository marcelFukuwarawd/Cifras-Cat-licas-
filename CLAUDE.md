# Documentos das músicas (Google Docs)

- Ao criar ou corrigir uma música, deixar o título centralizado na página, mantendo a diagramação das outras folhas: título azul com linha em cima e embaixo, letra preta, cifras em vermelho escuro.
- Se já houver na pasta uma música de nome igual ou parecido, pôr o autor entre parênteses depois do nome, no arquivo e no título da folha, para diferenciar: "Perdão, Senhor (Pe. Nereu) (227)".
- Se um arquivo já criado antes não estiver mais na pasta, não repor: muito provavelmente o usuário o editou, trocou o nome ou apagou por haver música parecida.

# Alterações no aplicativo

- Quando o usuário pedir alguma alteração no app, fazer somente no APK para Android. Não mexer na versão para iPhone (`docs/`, nem rodar `./gradlew :web:publicar`), a não ser que ele peça.

# Classificação das músicas novas

- Ao criar uma música, já classificá-la sem gerar versão nova do app: acrescentar ao fim do nome do arquivo no Drive (antes de `.pdf`, se houver) o código invisível de `esconder(...)`, em `app/src/main/java/br/cifras/app/dados/Sugestoes.kt`. A classificação não deve aparecer no nome nem no documento.
