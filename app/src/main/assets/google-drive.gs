// Cifras Católicas: entrega ao aplicativo as músicas da sua pasta do Google Drive.
// Este código só LÊ os arquivos. Ele nunca altera, move ou apaga nada.
// O link gerado na implantação funciona como uma senha: não compartilhe.

var NOME_DA_PASTA = 'Musica_Catolicas';

function doGet(e) {
  var resposta;
  try {
    var p = (e && e.parameter) || {};
    resposta = p.acao === 'arquivo' ? arquivo(p.id) : { arquivos: listar(pasta(), []) };
  } catch (erro) {
    resposta = { erro: String((erro && erro.message) || erro) };
  }
  return ContentService.createTextOutput(JSON.stringify(resposta)).setMimeType(ContentService.MimeType.JSON);
}

function pasta() {
  var achadas = DriveApp.getFoldersByName(NOME_DA_PASTA);
  while (achadas.hasNext()) {
    var p = achadas.next();
    if (!p.isTrashed()) return p;
  }
  throw new Error('Não encontrei a pasta "' + NOME_DA_PASTA + '" no seu Google Drive.');
}

function aceito(nome, tipo) {
  var simples = nome.normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/_/g, ' ').toLowerCase();
  if (/\bterco\b/.test(simples)) return false;
  return tipo === 'application/vnd.google-apps.document' ||
    /\.(pdf|docx?|odt|rtf|txt|cho|chordpro|pro|crd)$/i.test(nome) ||
    /^(text\/plain|text\/rtf|application\/(pdf|rtf|msword|vnd\.openxmlformats-officedocument\.wordprocessingml\.document|vnd\.oasis\.opendocument\.text))$/.test(tipo);
}

function listar(p, lista) {
  var arquivos = p.getFiles();
  while (arquivos.hasNext()) {
    var a = arquivos.next();
    var nome = a.getName(), tipo = a.getMimeType();
    if (a.isTrashed() || !aceito(nome, tipo)) continue;
    lista.push({ id: a.getId(), nome: nome, tipo: tipo, tamanho: a.getSize(),
      enviado: a.getDateCreated().getTime(), modificado: a.getLastUpdated().getTime() });
  }
  var pastas = p.getFolders();
  while (pastas.hasNext()) listar(pastas.next(), lista);
  return lista;
}

// Só entrega arquivos que estão dentro da pasta de músicas.
function dentroDaPasta(item, raiz, nivel) {
  var pais = item.getParents();
  while (pais.hasNext()) {
    var pai = pais.next();
    if (pai.getId() === raiz || (nivel < 10 && dentroDaPasta(pai, raiz, nivel + 1))) return true;
  }
  return false;
}

function arquivo(id) {
  var a = DriveApp.getFileById(id);
  if (!aceito(a.getName(), a.getMimeType()) || !dentroDaPasta(a, pasta().getId(), 0)) throw new Error('Arquivo fora da pasta de músicas.');
  var blob;
  if (a.getMimeType() === 'application/vnd.google-apps.document') {
    var r = UrlFetchApp.fetch('https://docs.google.com/document/d/' + id + '/export?format=docx', {
      headers: { Authorization: 'Bearer ' + ScriptApp.getOAuthToken() }, muteHttpExceptions: true });
    blob = r.getResponseCode() === 200 ? r.getBlob() : a.getAs('application/pdf');
  } else {
    blob = a.getBlob();
  }
  return { dados: Utilities.base64Encode(blob.getBytes()) };
}

// Execute esta função uma vez no editor para autorizar o acesso e testar.
function testar() {
  Logger.log('Tudo certo! Músicas encontradas: ' + listar(pasta(), []).length);
}
