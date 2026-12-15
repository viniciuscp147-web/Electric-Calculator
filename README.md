# Electric Calculator

Calculadora elétrica profissional para instalações de baixa tensão, seguindo a
**NBR 5410** e a **NBR NM 247-3**: queda de tensão, potência e corrente (Lei
de Ohm), preço de cabos flexíveis por bitola e metragem, tabelas semanais de
fornecedores e orçamento da obra compartilhável.

Identidade visual laranja (`#C2410C`) sobre slate, com modo claro e modo
escuro para escolher dentro do aplicativo (a escolha fica lembrada).

## Versões

| Versão | Baixar | Como usar |
| --- | --- | --- |
| **Android** | [Baixe para Android](https://github.com/viniciuscp147-web/Electric-Calculator/releases/latest/download/Electric-Calculator.apk) | Clique no link e o arquivo baixa. Se baixou no computador, passe o arquivo para o celular. No celular, toque no arquivo baixado para instalar. O Android pode bloquear a instalação por segurança, porque veio de fora da Play Store: se aparecer o aviso, permita instalar mesmo assim. Em celulares Samsung Galaxy (One UI 6 ou mais nova), o Bloqueador Automático pode impedir a instalação. Se isso acontecer, vá em Configurações > Segurança e privacidade > Bloqueador Automático, desative temporariamente, instale o aplicativo e depois ative o bloqueador de novo. Esse Bloqueador Automático é da Samsung; em outras marcas, se aparecer uma verificação de segurança, siga o aviso da tela e permita a instalação. |
| **Windows** | [Baixe para Windows](https://github.com/viniciuscp147-web/Electric-Calculator/releases/latest/download/Electric-Calculator-Windows.exe) | Clique no link, o arquivo baixa no seu computador, e dê dois cliques nele para abrir. Não precisa instalar. Se aparecer a tela azul do SmartScreen, clique em "Mais informações" e depois em "Executar assim mesmo". |
| **Linux** | [Baixe para Linux](https://github.com/viniciuscp147-web/Electric-Calculator/releases/latest/download/Electric-Calculator-Linux.AppImage) | Clique no link, o arquivo baixa no seu computador, e dê dois cliques nele para abrir. Se não abrir, clique com o botão direito, Propriedades, e marque "Permitir executar como programa". |
| **Mac** | [Baixe para Mac](https://github.com/viniciuscp147-web/Electric-Calculator/releases/latest/download/Electric-Calculator-Mac.zip) | Clique no link, o arquivo baixa no seu computador, descompacte e dê dois cliques no aplicativo para abrir. Na primeira vez, clique com o botão direito e escolha "Abrir". |
| **iPhone e iPad** | [Baixe para iPhone/iPad](https://viniciuscp147-web.github.io/Electric-Calculator/) | Clique no link, ele abre no Safari. Toque em Compartilhar e depois em "Adicionar à Tela de Início". Fica igual a um aplicativo, com ícone na tela. |
| **Web** | [Baixe para Web](https://raw.githubusercontent.com/viniciuscp147-web/Electric-Calculator/main/index.html) | Para quem não quer baixar nem instalar nada no computador e prefere usar pelo navegador: clique no link para baixar só o arquivo HTML e abra ele no navegador. |
| **Googlebook e Chromebook** | [Baixe para Googlebook/Chromebook](https://viniciuscp147-web.github.io/Electric-Calculator/) | Clique no link, ele abre no Chrome. Clique no ícone de instalar, na barra de endereço. Fica igual a um aplicativo, com ícone na tela. |

## O que o app faz

- **Queda de tensão** — ΔV = k·ρ·L·I/S (ρ do cobre a 70 °C = 0,0210 Ω·mm²/m;
  k = 2 monofásico/bifásico, k = √3 trifásico), com status de conformidade da
  NBR 5410 (até 4% conforme; acima de 4%, fora do limite),
  indicação da menor bitola que mantém a queda dentro do limite e aviso quando
  o cabo não aguenta a corrente ou quando nem a maior bitola resolve
  (condutores em paralelo ou barramento). Os botões de seção que não podem
  ser usados ficam vermelhos, qualquer que seja o problema (não suporta a
  corrente, a queda passa de 4% ou os dois); a seção selecionada ganha uma
  linha preta fina em volta — meio branco quando pode ser usada e meio
  vermelho clarinho quando não pode. Sem selo
  no topo da caixa de resultado: os avisos ficam embaixo dos resultados —
  verde quando o cabo pode ser usado e vermelhos clarinhos, com o porquê,
  quando não pode. Ao mudar distância, corrente,
  tensão ou sistema, a menor seção que pode ser usada é selecionada
  automaticamente; distância 0 é válida e significa não considerar a
  distância (queda 0%, só a capacidade de corrente manda). A tela lembra os
  últimos valores usados (distância, corrente, tensão, sistema e seção)
  neste aparelho e volta com eles ao reabrir.
- **Calculadora** — potência e Lei de Ohm: corrente, potência ou tensão a partir dos outros
  valores, com seletor Monofásico/Bifásico (P = V·I·FP) ou Trifásico
  equilibrado (P = √3·V·I·FP) que muda o resultado na hora, fator de
  potência validado,
  sugestão de bitola e disjuntor (Curva C) pelo Método B1 da NBR 5410,
  atalhos rápidos de disjuntores comuns e botão para levar a corrente direto
  ao cálculo de queda de tensão. Também lembra os últimos valores usados
  neste aparelho e volta com eles ao reabrir.
- **Preços de cabos** — por bitola (0,5–120 mm² nas tabelas de preço; os
  cálculos de queda de tensão e a Calculadora vão até 1.000 mm²) e metragem, com desconto em
  rolos fechados de 100 m e peso estimado de cobre. No Android, também dá
  para escolher a cor da isolação.
- **Tabelas de fornecedores** — Sil, Cobrecom e Prysmian, atualizadas
  sozinhas toda semana: um robô pesquisa os preços atuais toda
  segunda-feira e publica o arquivo `precos.json`; ao abrir, o aplicativo
  busca esse arquivo e atualiza as tabelas, sem ninguém editar preço na
  mão. Por padrão vale a tabela mais barata; se a pessoa escolher um
  fornecedor, fica nele.
- **Orçamento** — itens com margem e desconto comerciais, histórico salvo e
  compartilhamento do texto formatado (WhatsApp etc.) ou cópia.
- **Guia NBR** (no aplicativo Android) — resumo das normas, código de cores e
  dimensionamento rápido por bitola.
- **Login e perfil** — entrar com Google (com a tela de escolher a conta)
  ou e-mail e senha, criar conta, recuperar senha e excluir a conta
  apagando todos os dados salvos, com os dados de cada pessoa separados.

Todos os campos numéricos aceitam vírgula decimal (padrão brasileiro), mostram
a unidade e exibem erro em português quando o valor é inválido — nenhum valor
é "corrigido" silenciosamente. Resultados formatados em pt-BR
(ex.: `3,52 kW`, `2,5 mm²`, `R$ 1.234,50`).

> Os nomes Sil, Cobrecom e Prysmian pertencem às suas respectivas empresas.
> Este aplicativo não tem ligação, parceria nem aprovação dessas empresas.
> As tabelas de preços são valores de referência e podem ser diferentes dos
> preços oficiais; confira sempre com o fornecedor.

## Estrutura do repositório

```
Electric-Calculator/
├── index.html            # aplicativo web completo em um único arquivo (login Firebase)
├── precos.json           # preços da semana, atualizados pelo robô toda segunda
├── ferramentas/          # script que o robô roda para pesquisar os preços
├── manifest.webmanifest  # instalação como aplicativo (PWA)
├── sw.js                 # service worker do PWA
├── icon-192.png          # ícone do aplicativo
├── icon-512.png          # ícone do aplicativo
├── android/              # código-fonte do APK (Kotlin + Jetpack Compose)
├── desktop/              # aplicativo de computador (Electron: Windows, Linux e Mac)
├── .github/workflows/    # geração automática dos downloads (Release)
├── LICENSE               # todos os direitos reservados
└── README.md             # este arquivo
```

## Tecnologias

- **Web:** HTML/CSS/JavaScript em um único arquivo, sem build; login e banco
  de dados com Firebase (Google e e-mail/senha). É a versão para usar pelo
  navegador, sem instalar nada: basta baixar o arquivo HTML e abrir. Como
  PWA, também instala como aplicativo no iPhone, no iPad, no Googlebook e
  no Chromebook.
- **Android:** Kotlin + Jetpack Compose (Material 3), Room (SQLite) para
  tabelas e orçamentos, MVVM com `StateFlow`. Min SDK 24 (Android 7.0) ·
  Target/Compile SDK 36 (Android 16), Gradle com Kotlin DSL e Version Catalog.
  Distribuído como APK pronto para instalar.
- **Computador:** Electron, empacotando a versão web como aplicativo de janela
  própria para Windows (EXE portátil), Linux (AppImage) e Mac.
