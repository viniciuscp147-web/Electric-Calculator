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
// Busca no Google (grounding) NÃO tem cota gratuita para chave nova:
// família 2.5 aposentada para usuários novos (404) e família 3+ com cota
// de busca zero no gratuito (429) — confirmado em 15/12/2026.
// O que é gratuito é a leitura de páginas (url_context). O robô pede ao
// Gemini para ler páginas de lojas; se não render preços suficientes,
// cai para o reajuste pela variação do cobre (fonte pública gratuita).
const MODELOS = ['gemini-3.5-flash-lite', 'gemini-3.1-flash-lite', 'gemini-3.8-flash'];
let modeloUsado = MODELOS[0];
let fonteUsada = '';

const LOJAS = [
  'https://www.leroymerlin.com.br/busca?term=cabo+flexivel+100m',
  'https://www.telhanorte.com.br/busca?q=cabo+flexivel+100m',
  'https://www.obramax.com.br/busca?q=cabo+flexivel+100m',
  'https://www.sodimac.com.br/sodimac-br/search?Ntt=cabo+flexivel+100m',
];

const FORNECEDORES = ['Sil Fios e Cabos', 'Cobrecom Cabos Elétricos', 'Prysmian Group (Superastic)'];
const BITOLAS = [0.5, 0.75, 1.0, 1.5, 2.5, 4.0, 6.0, 10.0, 16.0, 25.0, 35.0, 50.0, 70.0, 95.0, 120.0, 150.0, 185.0, 240.0, 300.0, 400.0, 500.0, 630.0, 800.0, 1000.0];

// Preços de referência iniciais (por metro), usados só se ainda não existir
// precos.json anterior para comparar e completar o que a pesquisa não trouxer.
const BASE = {
  'Sil Fios e Cabos': [1.45, 1.85, 2.20, 2.85, 4.55, 7.30, 11.10, 18.80, 29.50, 45.90, 63.50, 91.20, 130.50, 179.00, 228.00, 285.00, 347.80, 446.40, 552.00, 728.00, 900.00, 1121.40, 1408.00, 1740.00],
  'Cobrecom Cabos Elétricos': [1.42, 1.80, 2.15, 2.78, 4.48, 7.15, 10.90, 18.40, 28.90, 45.20, 62.10, 89.80, 128.00, 175.00, 224.00, 280.00, 342.00, 439.00, 542.00, 715.00, 884.00, 1102.00, 1383.00, 1710.00],
  'Prysmian Group (Superastic)': [1.55, 1.95, 2.35, 3.05, 4.85, 7.70, 11.65, 19.60, 30.80, 47.90, 66.00, 94.50, 135.00, 185.00, 235.00, 294.00, 359.00, 460.00, 569.00, 750.00, 928.00, 1156.00, 1451.00, 1793.00],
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

async function pesquisarNasLojas() {
  const chave = process.env.GEMINI_API_KEY;
  if (!chave) { console.log('Sem GEMINI_API_KEY; pulando leitura de lojas.'); return null; }

  const prompt = [
    'Leia estas páginas de lojas brasileiras de material elétrico:',
    LOJAS.join(' '),
    'Encontre os preços atuais do rolo de 100 metros de cabo flexível de cobre 750V (fio flexível),',
    'das marcas Sil, Cobrecom e Prysmian, para cada bitola em mm²: ' + BITOLAS.join(', ') + '.',
    'Use somente preços que estiverem nas páginas. Se não encontrar alguma bitola de uma marca,',
    'estime proporcionalmente às bitolas vizinhas da mesma marca. Bitolas grandes (150 mm² ou mais) muitas vezes são 0,6/1 kV ou sob consulta: se não houver preço público, estime proporcionalmente.',
    'Responda SOMENTE com JSON válido, sem texto antes ou depois, neste formato exato',
    '(preço do rolo de 100 m em reais, número com ponto decimal):',
    '{"Sil Fios e Cabos":{"0.5":0.00},"Cobrecom Cabos Elétricos":{"0.5":0.00},"Prysmian Group (Superastic)":{"0.5":0.00}}',
    'incluindo todas as bitolas para os três fornecedores.',
  ].join(' ');

  for (const modelo of MODELOS) {
    try {
      const resposta = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${modelo}:generateContent`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', 'x-goog-api-key': chave },
          body: JSON.stringify({
            contents: [{ parts: [{ text: prompt }] }],
            tools: [{ url_context: {} }],
          }),
          signal: AbortSignal.timeout(180000),
        },
      );
      if (!resposta.ok) {
        console.log(`Tentativa falhou (${modelo}):`, resposta.status,
          (await resposta.text()).slice(0, 200));
        continue;
      }
      const dados = await resposta.json();
      const texto = (dados.candidates?.[0]?.content?.parts || [])
        .map(parte => parte.text || '').join('');
      const inicio = texto.indexOf('{');
      const fim = texto.lastIndexOf('}');
      if (inicio < 0 || fim <= inicio) { console.log(`Sem JSON (${modelo}).`); continue; }
      modeloUsado = modelo;
      return JSON.parse(texto.slice(inicio, fim + 1));
    } catch (e) {
      console.log(`Tentativa falhou (${modelo}):`, String(e).slice(0, 200));
    }
  }
  return null;
}

// Reserva: reajusta pela variação semanal do cobre (contrato HG=F do
// Yahoo Finance, fonte pública gratuita). É o que faz a tabela andar.
async function reajusteCobre(anteriores) {
  const resposta = await fetch(
    'https://query1.finance.yahoo.com/v8/finance/chart/HG%3DF?range=1mo&interval=1d',
    { headers: { 'User-Agent': 'Mozilla/5.0' }, signal: AbortSignal.timeout(60000) },
  );
  if (!resposta.ok) falhar(`fonte do cobre respondeu ${resposta.status}.`);
  const dados = await resposta.json();
  const serie = dados?.chart?.result?.[0];
  const tempos = serie?.timestamp || [];
  const fechos = serie?.indicators?.quote?.[0]?.close || [];
  const pontos = tempos.map((t, i) => ({ t, v: Number(fechos[i]) }))
    .filter(p => Number.isFinite(p.v) && p.v > 0);
  if (pontos.length < 6) falhar('fonte do cobre sem dados suficientes.');
  const ultimo = pontos[pontos.length - 1];
  let referencia = pontos[0];
  for (const p of pontos) {
    if ((ultimo.t - p.t) / 86400 >= 7) referencia = p; else break;
  }
  const variacao = ultimo.v / referencia.v - 1;
  const aplicada = Math.max(-0.10, Math.min(0.10, variacao));
  const fmtData = t => new Date(t * 1000).toISOString().slice(0, 10);
  console.log(`Cobre: ${fmtData(referencia.t)} ${referencia.v} -> ${fmtData(ultimo.t)} ${ultimo.v}`
    + ` (${(variacao * 100).toFixed(2)}%, aplicado ${(aplicada * 100).toFixed(2)}%).`);
  const resultado = {};
  for (const fornecedor of FORNECEDORES) {
    resultado[fornecedor] = {};
    for (const bitola of BITOLAS) {
      resultado[fornecedor][String(bitola)] =
        anteriores[fornecedor][bitola] * 100 * (1 + aplicada);
    }
  }
  return resultado;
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
let { resultado, aceitos } = { resultado: null, aceitos: 0 };
const dasLojas = await pesquisarNasLojas();
if (dasLojas) {
  ({ resultado, aceitos } = aplicarTravas(dasLojas, anteriores));
  console.log(`Leitura de lojas: ${aceitos} preços aceitos de ${FORNECEDORES.length * BITOLAS.length}.`);
}
if (aceitos < Math.ceil(FORNECEDORES.length * BITOLAS.length / 3)) {
  console.log('Poucos preços das lojas; usando reajuste pela variação do cobre.');
  const doCobre = await reajusteCobre(anteriores);
  ({ resultado, aceitos } = aplicarTravas(doCobre, anteriores));
  fonteUsada = 'variacao-semanal-do-cobre';
} else {
  fonteUsada = `${modeloUsado}-leitura-de-lojas`;
}
if (aceitos === 0) falhar('nenhum preço passou nas travas; mantendo o precos.json anterior.');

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
  fonte: fonteUsada,
  nota: `Preços de referência pesquisados automaticamente em ${dataBR}. Confira com o fornecedor antes de fechar orçamento.`,
  fornecedores,
};
writeFileSync(ARQUIVO, JSON.stringify(saida, null, 2) + '\n', 'utf8');
console.log(`precos.json atualizado: semana ${semana}/${ano} (${inicio} a ${fim}), ${aceitos} preços novos aceitos.`);
