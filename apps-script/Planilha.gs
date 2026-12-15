/**
 * @OnlyCurrentDoc
 *
 * Minhas Finanças → Google Planilhas
 * Recebe os dados do app e (re)escreve as abas desta planilha:
 * info, Despesas do Mês, uma aba por cartão/grupo e Lançamentos.
 *
 * "@OnlyCurrentDoc" faz o Google liberar acesso SÓ a esta planilha.
 * Abas que você criar à mão não são tocadas; só as que o app criou.
 */
const TOKEN = '__TOKEN__';

function doPost(e) {
  let body;
  try {
    body = JSON.parse((e && e.postData && e.postData.contents) || '{}');
  } catch (err) {
    return json_({ ok: false, error: 'Dados inválidos.' });
  }
  if (!body.token || body.token !== TOKEN) return json_({ ok: false, error: 'Senha (token) não confere.' });
  if (!Array.isArray(body.abas)) return json_({ ok: false, error: 'Nenhuma aba recebida.' });

  const lock = LockService.getDocumentLock();
  if (!lock.tryLock(25000)) return json_({ ok: false, error: 'Planilha ocupada, tente de novo.' });
  try {
    escrever_(body.abas);
    return json_({ ok: true, abas: body.abas.length, em: new Date().toISOString() });
  } catch (err) {
    return json_({ ok: false, error: String(err) });
  } finally {
    lock.releaseLock();
  }
}

/** Testar conexão (o app chama com ?token=...). */
function doGet(e) {
  const p = (e && e.parameter) || {};
  if (!p.token || p.token !== TOKEN) return json_({ ok: false, error: 'Senha (token) não confere.' });
  return json_({ ok: true, planilha: SpreadsheetApp.getActiveSpreadsheet().getName() });
}

function escrever_(abas) {
  const ss = SpreadsheetApp.getActiveSpreadsheet();
  const props = PropertiesService.getDocumentProperties();
  const antigas = JSON.parse(props.getProperty('abasDoApp') || '[]');
  const nomes = abas.map(function (a) { return a.nome; });

  abas.forEach(function (aba, i) {
    let sh = ss.getSheetByName(aba.nome);
    if (!sh) sh = ss.insertSheet(aba.nome, i);
    desenhar_(sh, aba);
    if (sh.getIndex() !== i + 1) {
      ss.setActiveSheet(sh);
      ss.moveActiveSheet(i + 1);
    }
  });

  // Remove abas que o app criou antes e não existem mais (ex.: cartão excluído).
  antigas.forEach(function (n) {
    if (nomes.indexOf(n) >= 0) return;
    const sh = ss.getSheetByName(n);
    if (sh && ss.getSheets().length > 1) ss.deleteSheet(sh);
  });
  // Remove a "Página1" vazia da planilha nova.
  ss.getSheets().forEach(function (sh) {
    const n = sh.getName();
    if (nomes.indexOf(n) < 0 && /^(Página|Pagina|Sheet|Planilha)\s?\d+$/i.test(n) &&
        sh.getLastRow() === 0 && ss.getSheets().length > 1) ss.deleteSheet(sh);
  });
  props.setProperty('abasDoApp', JSON.stringify(nomes));
  ss.setActiveSheet(ss.getSheets()[0]);
}

function desenhar_(sh, aba) {
  const valores = aba.valores && aba.valores.length ? aba.valores : [['']];
  const linhas = valores.length;
  let colunas = 1;
  valores.forEach(function (l) { if (l.length > colunas) colunas = l.length; });

  // Limpa tudo (valores, formatos, mesclagens e regras de cor).
  sh.clear();
  sh.clearConditionalFormatRules();
  sh.getRange(1, 1, sh.getMaxRows(), sh.getMaxColumns()).breakApart();
  if (sh.getMaxRows() < linhas + 5) sh.insertRowsAfter(sh.getMaxRows(), linhas + 5 - sh.getMaxRows());
  if (sh.getMaxColumns() < colunas + 1) sh.insertColumnsAfter(sh.getMaxColumns(), colunas + 1 - sh.getMaxColumns());

  const matriz = valores.map(function (l) {
    const out = [];
    for (let c = 0; c < colunas; c++) {
      const v = l[c];
      out.push(v === null || v === undefined ? '' : v);
    }
    return out;
  });
  sh.getRange(1, 1, linhas, colunas).setValues(matriz);
  sh.getRange(1, 1, linhas, colunas).setFontFamily('Roboto').setVerticalAlignment('middle');

  const regras = [];
  (aba.estilos || []).forEach(function (e) {
    const r = sh.getRange(e.a1);
    if (e.merge) r.merge();
    if (e.bg) r.setBackground(e.bg);
    if (e.fg) r.setFontColor(e.fg);
    if (e.bold) r.setFontWeight('bold');
    if (e.italic) r.setFontStyle('italic');
    if (e.size) r.setFontSize(e.size);
    if (e.fmt) r.setNumberFormat(e.fmt);
    if (e.align) r.setHorizontalAlignment(e.align);
    if (e.wrap) r.setWrap(true);
    if (e.border === 'top') r.setBorder(true, null, null, null, null, null, '#9AA0A6', SpreadsheetApp.BorderStyle.SOLID);
    if (e.border === 'bottom') r.setBorder(null, null, true, null, null, null, '#9AA0A6', SpreadsheetApp.BorderStyle.SOLID);
    if (e.border === 'box') r.setBorder(true, true, true, true, null, null, '#BDC1C6', SpreadsheetApp.BorderStyle.SOLID);
    if (e.sinal) {
      regras.push(SpreadsheetApp.newConditionalFormatRule().whenNumberLessThan(0)
        .setFontColor('#C62828').setRanges([r]).build());
      regras.push(SpreadsheetApp.newConditionalFormatRule().whenNumberGreaterThan(0)
        .setFontColor('#1E8E3E').setRanges([r]).build());
    }
  });
  if (regras.length) sh.setConditionalFormatRules(regras);

  Object.keys(aba.larguras || {}).forEach(function (c) {
    sh.setColumnWidth(Number(c), aba.larguras[c]);
  });
  sh.setRowHeights(1, linhas, 24);
  sh.setFrozenRows(aba.congelar || 0);
  sh.setHiddenGridlines(true);
}

function json_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}

/** Rode esta função uma vez no editor para autorizar o script. */
function autorizar() {
  Logger.log('Planilha: ' + SpreadsheetApp.getActiveSpreadsheet().getName() + ' — tudo certo.');
}
