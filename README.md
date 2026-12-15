# Electric Calculator

Calculadora elétrica profissional para instalações de baixa tensão, seguindo a
**NBR 5410** e a **NBR NM 247-3**: queda de tensão, potência e corrente (Lei
de Ohm), preço de cabos flexíveis por bitola/cor/metragem, tabelas semanais de
fornecedores e orçamento da obra compartilhável.

Identidade visual laranja (`#C2410C`) sobre slate, com tema claro e escuro.

## Versões

| Versão | Onde está | Como usar |
| --- | --- | --- |
| **Web (PWA)** | `index.html` | Abra no navegador do computador ou do celular. Não precisa instalar nada. Tem login com Google ou e-mail e senha. |
| **Android** | pasta `android/` | Código-fonte completo (Kotlin + Jetpack Compose). Abra no Android Studio para rodar ou gerar o APK. |
| **APK (Android)** | em breve | Download direto para instalar no celular. |
| **EXE (Windows)** | em breve | Download direto para usar no computador. |

## O que o app faz

- **Queda de tensão** — ΔV = k·ρ·L·I/S (ρ do cobre a 70 °C = 0,0210 Ω·mm²/m;
  k = 2 monofásico/bifásico, k = √3 trifásico), com status de conformidade da
  NBR 5410 (até 4% conforme, 4–7% atenção, acima de 7% não conforme) e
  indicação da menor bitola que mantém a queda dentro do limite.
- **Potência e Lei de Ohm** — corrente, potência ou tensão a partir dos outros
  valores (P = V·I·FP, ×√3 no trifásico), com fator de potência validado e
  sugestão de bitola e disjuntor (Curva C) pelo Método B1 da NBR 5410.
- **Preços de cabos** — por bitola (0,5–120 mm²), cor da isolação (código de
  cores NBR 5410) e metragem, com desconto em rolos fechados de 100 m e peso
  estimado de cobre.
- **Tabelas de fornecedores** — tabelas semanais editáveis (Sil, Cobrecom e
  Prysmian já vêm cadastradas), reajuste percentual pela cotação do cobre,
  nova semana mantendo o histórico e atualização automática de semana.
- **Orçamento** — itens com margem e desconto comerciais, histórico salvo e
  compartilhamento do texto formatado (WhatsApp etc.) ou cópia.
- **Guia NBR** — resumo das normas, código de cores e dimensionamento rápido
  por bitola.

Todos os campos numéricos aceitam vírgula decimal (padrão brasileiro), mostram
a unidade e exibem erro em português quando o valor é inválido — nenhum valor
é "corrigido" silenciosamente. Resultados formatados em pt-BR
(ex.: `3,52 kW`, `2,5 mm²`, `R$ 1.234,50`).

## Estrutura do repositório

```
Electric-Calculator/
├── index.html   # versão web completa em um único arquivo (PWA, login Firebase)
├── android/     # código-fonte do app Android (Kotlin + Jetpack Compose)
└── README.md    # este arquivo
```

## Como rodar o Android

1. Instale o [Android Studio](https://developer.android.com/studio)
   (o instalador já traz JDK, Android SDK e emulador).
2. Abra o Android Studio → **Open** → selecione a pasta `android/`
   (a que contém `settings.gradle.kts`).
3. Aguarde a sincronização do Gradle baixar as dependências de
   `gradle/libs.versions.toml`.
4. Escolha um emulador ou celular com depuração USB e clique em **Run**.

Detalhes, testes e limitações conhecidas estão no `android/README.md`.

## Tecnologias

- **Web:** HTML/CSS/JavaScript em um único arquivo, sem build; login e banco
  de dados com Firebase (Google e e-mail/senha), PWA para instalar no celular.
- **Android:** Kotlin + Jetpack Compose (Material 3), Room (SQLite) para
  tabelas e orçamentos, MVVM com `StateFlow`. Min SDK 24 (Android 7.0) ·
  Target/Compile SDK 36 (Android 16), Gradle com Kotlin DSL e Version Catalog.
