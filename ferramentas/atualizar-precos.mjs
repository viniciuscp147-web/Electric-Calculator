// Atualiza o precos.json da raiz do repositório com os preços da semana.
//
// Rodado toda segunda-feira pelo robô do GitHub (workflow agendado):
//   node ferramentas/atualizar-precos.mjs
//
// A chave do Gemini vem da variável de ambiente GEMINI_API_KEY (segredo do
// GitHub). O script pesquisa os preços atuais do rolo de 100 m de cabo
// flexível de cobre 750V por fornecedor e bitola, aplica as travas de
// sanidade contra o precos.json anterior e grava o arquivo novo.
// Se qualquer coisa falhar, sai com erro SEM apagar o precos.json anterior.

import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const RAIZ = join(dirname(fileURLToPath(import.meta.url)), '..');
const ARQUIVO = join(RAIZ, 'precos.json');
// Modelos tentados em ordem: o Google aposenta modelos para usuários novos
// (gemini-2.5-flash saiu em 2026), então o robô cai para o próximo se um
// responder 404, em vez de quebrar a atualização da semana.
// A busca no Google (grounding) só tem cota gratuita na família Gemini 2.5
// (1.5K/dia); na família 3+ a cota de busca é zero e responde 429 na hora.
// Por isso o 2.5 vem primeiro, mesmo com limite baixo de requisições/dia.
const MODELOS = ['gemini-2.5-flash-lite', 'gemini-3.5-flash-lite', 'gemini-3.5-flash'];
let modeloUsado = MODELOS[0];

const FORNECEDORES = ['Sil Fios e Cabos', 'Cobrecom Cabos Elétricos', 'Prysmian Group (Superastic)'];
const BITOLAS = [0.5, 0.75, 1.0, 1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0, 50.0, 70.0, 95.0, 120.0];

// Preços de referência iniciais (por metro), usados só se ainda não existir
// precos.json anterior para comparar e completar o que a pesquisa não trouxer.
const BASE = {
  'Sil Fios e Cabos': [1.45, 1.85, 2.20, 2.85, 4.55, 7.30, 11.10, 18.80, 29.50, 45.90, 63.50, 91.20, 130.50, 179.00, 228.00],
  'Cobrecom Cabos Elétricos': [1.42, 1.80, 2.15, 2.78, 4.48, 7.15, 10.90, 18.40, 28.90, 45.20, 62.10, 89.80, 128.00, 175.00, 224.00],
  'Prysmian Group (Superastic)': [1.55, 1.95, 2.35, 3.05, 4.85, 7.70, 11.65, 19.60, 30.80, 47.90, 66.00, 94.50, 135.00, 185.00, 235.00],
};

function falhar(mensagem) {
  console.error('ERRO:', mensagem);
  process.exit(1);
}

// Semana ISO (segunda a domingo) na data de São Paulo.
function semanaAtual() {
  const partes = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Sao_Paulo', year: 'numeric', month: '2-digit', day: '2-digit',
  }).formatToParts(new Date());
  const p = Object.fromEntries(partes.map(x => [x.type, Number(x.value)]));
  const hoje = new Date(Date.UTC(p.year, p.month - 1, p.day));
  const diaSemana = hoje.getUTCDay() || 7; // 1=segunda ... 7=domingo
  const segunda = new Date(hoje); segunda.setUTCDate(hoje.getUTCDate() - (diaSemana - 1));
  const domingo = new Date(segunda); domingo.setUTCDate(segunda.getUTCDate() + 6);
  const quinta = new Date(segunda); quinta.setUTCDate(segunda.getUTCDate() + 3);
  const ano = quinta.getUTCFullYear();
  const inicioAno = new Date(Date.UTC(ano, 0, 1));
  const semana = Math.ceil(((quinta - inicioAno) / 86400000 + 1) / 7);
  const fmt = d => d.toISOString().slice(0, 10);
  return { ano, semana, inicio: fmt(segunda), fim: fmt(domingo) };
}

function precosAnteriores() {
  // Devolve { fornecedor: { bitola: precoMetro } } do precos.json atual,
  // ou da base inicial se o arquivo ainda não existir.
  const resultado = {};
  let anterior = null;
  if (existsSync(ARQUIVO)) {
    try { anterior = JSON.parse(readFileSync(ARQUIVO, 'utf8')); } catch { anterior = null; }
  }
  for (const fornecedor of FORNECEDORES) {
    resultado[fornecedor] = {};
    const doArquivo = anterior?.fornecedores?.[fornecedor]?.precosMetro || {};
    BITOLAS.forEach((bitola, i) => {
      const v = Number(doArquivo[String(bitola)]);
      resultado[fornecedor][bitola] = Number.isFinite(v) && v > 0 ? v : BASE[fornecedor][i];
    });
  }
  return resultado;
}

async function pesquisarPrecos() {
  const chave = process.env.GEMINI_API_KEY;
  if (!chave) falhar('variável de ambiente GEMINI_API_KEY não definida.');

  const prompt = [
    'Pesquise na internet os preços atuais no Brasil do rolo de 100 metros de cabo flexível de cobre 750V (fio flexível),',
    'das marcas Sil, Cobrecom e Prysmian, para cada bitola em mm²: ' + BITOLAS.join(', ') + '.',
    'Use preços de lojas e distribuidores brasileiros atuais. Se não encontrar alguma bitola de uma marca,',
    'estime proporcionalmente às bitolas vizinhas da mesma marca.',
    'Responda SOMENTE com JSON válido, sem texto antes ou depois, neste formato exato',
    '(preço do rolo de 100 m em reais, número com ponto decimal):',
    '{"Sil Fios e Cabos":{"0.5":0.00},"Cobrecom Cabos Elétricos":{"0.5":0.00},"Prysmian Group (Superastic)":{"0.5":0.00}}',
    'incluindo todas as bitolas para os três fornecedores.',
  ].join(' ');

  let resposta = null;
  let ultimoErro = '';
  for (const modelo of MODELOS) {
    resposta = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${modelo}:generateContent`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', 'x-goog-api-key': chave },
        body: JSON.stringify({
          contents: [{ parts: [{ text: prompt }] }],
          tools: [{ google_search: {} }],
        }),
        signal: AbortSignal.timeout(180000),
      },
    );
    if (resposta.ok) { modeloUsado = modelo; break; }
    ultimoErro = `Gemini (${modelo}) respondeu ${resposta.status}: ${(await resposta.text()).slice(0, 500)}`;
    console.log('Tentativa falhou, tentando próximo modelo:', ultimoErro.slice(0, 200));
    // 404 = modelo aposentado; 429 = sem cota neste modelo (a busca no
    // Google tem cota separada por modelo). Nos dois casos tenta o próximo.
    if (resposta.status !== 404 && resposta.status !== 429) falhar(ultimoErro);
    resposta = null;
  }
  if (!resposta) falhar(ultimoErro || 'nenhum modelo do Gemini respondeu.');
  const dados = await resposta.json();
  const texto = (dados.candidates?.[0]?.content?.parts || [])
    .map(parte => parte.text || '').join('');
  const inicio = texto.indexOf('{');
  const fim = texto.lastIndexOf('}');
  if (inicio < 0 || fim <= inicio) falhar('resposta do Gemini sem JSON: ' + texto.slice(0, 300));
  try {
    return JSON.parse(texto.slice(inicio, fim + 1));
  } catch {
    falhar('JSON do Gemini inválido: ' + texto.slice(inicio, inicio + 300));
  }
}

// Travas de sanidade: preço fora de 0,3x–3x do anterior, mudança maior que
// 30% ou preço que não cresce com a bitola é ignorado e mantém o anterior.
function aplicarTravas(pesquisados, anteriores) {
  const resultado = {};
  let aceitos = 0;
  for (const fornecedor of FORNECEDORES) {
    resultado[fornecedor] = {};
    let ultimoAceito = 0;
    for (const bitola of BITOLAS) {
      const anteriorMetro = anteriores[fornecedor][bitola];
      const bruto = Number(pesquisados?.[fornecedor]?.[String(bitola)]);
      const pesquisadoMetro = Number.isFinite(bruto) && bruto > 0 ? bruto / 100 : NaN;
      const ok = Number.isFinite(pesquisadoMetro)
        && pesquisadoMetro >= anteriorMetro * 0.3
        && pesquisadoMetro <= anteriorMetro * 3
        && Math.abs(pesquisadoMetro - anteriorMetro) <= anteriorMetro * 0.30
        && pesquisadoMetro > ultimoAceito;
      const final = ok ? pesquisadoMetro : anteriorMetro;
      if (ok) aceitos++;
      resultado[fornecedor][bitola] = Math.round(final * 100) / 100;
      ultimoAceito = resultado[fornecedor][bitola];
    }
  }
  return { resultado, aceitos };
}

const { ano, semana, inicio, fim } = semanaAtual();
const anteriores = precosAnteriores();
const pesquisados = await pesquisarPrecos();
const { resultado, aceitos } = aplicarTravas(pesquisados, anteriores);
if (aceitos === 0) falhar('nenhum preço pesquisado passou nas travas; mantendo o precos.json anterior.');

const agora = new Date();
const dataBR = new Intl.DateTimeFormat('pt-BR', { timeZone: 'America/Sao_Paulo' }).format(agora);
const fornecedores = {};
for (const fornecedor of FORNECEDORES) {
  const precosMetro = {};
  const precosRolo100m = {};
  for (const bitola of BITOLAS) {
    precosMetro[String(bitola)] = resultado[fornecedor][bitola];
    precosRolo100m[String(bitola)] = Math.round(resultado[fornecedor][bitola] * 10000) / 100;
  }
  fornecedores[fornecedor] = { precosRolo100m, precosMetro };
}

const saida = {
  ano,
  semana,
  semanaId: `${ano}-S${semana}`,
  inicio,
  fim,
  pesquisadoEm: agora.toISOString(),
  fonte: `${modeloUsado}-google-search`,
  nota: `Preços de referência pesquisados automaticamente em ${dataBR}. Confira com o fornecedor antes de fechar orçamento.`,
  fornecedores,
};
writeFileSync(ARQUIVO, JSON.stringify(saida, null, 2) + '\n', 'utf8');
console.log(`precos.json atualizado: semana ${semana}/${ano} (${inicio} a ${fim}), ${aceitos} preços novos aceitos.`);
