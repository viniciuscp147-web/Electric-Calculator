# Eletric Calculator

Aplicativo Android de cálculos elétricos para instalações de baixa tensão,
seguindo a **NBR 5410** e a **NBR NM 247-3**: queda de tensão, potência e
corrente (Lei de Ohm), preço de cabos flexíveis por bitola/cor/metragem,
tabelas semanais de fornecedores e orçamento da obra compartilhável.

Identidade visual laranja (`#C2410C`) sobre slate, a mesma da versão web,
com tema claro e escuro.

## Telas e funções

| Tela | O que faz |
| --- | --- |
| **Queda Tensão** | ΔV = k·ρ·L·I/S (ρ do cobre a 70 °C = 0,0210 Ω·mm²/m; k = 2 monofásico/bifásico, k = √3 trifásico). Mostra queda em V e %, tensão na carga, perda por efeito Joule, status NBR 5410 (≤ 4% conforme, 4–7% atenção/alimentador, > 7% não conforme) e a menor bitola que mantém a queda em até 4%. |
| **Potência & A** | P = V·I·FP e P = √3·V·I·FP (trifásico). Calcula corrente, potência ou tensão, com fator de potência validado entre 0 e 1, e sugere bitola/disjuntor pela capacidade de condução. |
| **Cabos** | Preço por bitola (0,5–120 mm²), cor da isolação (código de cores NBR 5410) e metragem, com desconto em rolos fechados de 100 m e peso estimado de cobre. |
| **Tabelas** | Tabelas semanais por fornecedor (Sil, Cobrecom e Prysmian já vêm cadastradas), edição de preço por bitola, reajuste percentual pela cotação do cobre e criação de nova semana mantendo o histórico. |
| **Orçamento** | Lista de itens com margem e desconto comerciais, salvar no histórico, compartilhar o texto formatado (WhatsApp etc.) ou copiar. |
| **Guia NBR** | Resumo das normas, código de cores, dimensionamento rápido por bitola e histórico de orçamentos salvos (carregar/excluir). Acesso pelo ícone de livro na barra superior (ou na barra lateral em telas largas). |
| **Conta** | Acesso local neste aparelho e tutorial rápido do app. |

Todos os campos numéricos aceitam vírgula decimal (padrão brasileiro),
mostram a unidade e exibem mensagem de erro em português quando o valor
está vazio, zerado, negativo ou fora da faixa válida — nenhum valor é
"corrigido" silenciosamente. Resultados são formatados em pt-BR
(ex.: `3,52 kW`, `2,5 mm²`, `R$ 1.234,50`).

Os dados (tabelas e orçamentos) ficam salvos localmente no aparelho, em
SQLite via Room (`cabocalc_database.db`); sessão e tutorial, em
`SharedPreferences`. Não há sincronização em nuvem.

## Como abrir e rodar (Android Studio)

1. Instale o [Android Studio](https://developer.android.com/studio)
   (versão recente; o instalador já traz JDK, Android SDK e emulador).
2. Abra o Android Studio → **Open** → selecione esta pasta (a que contém
   `settings.gradle.kts`).
3. Aguarde a sincronização do Gradle baixar as dependências declaradas em
   `gradle/libs.versions.toml`.
4. Escolha um emulador ou um celular Android com depuração USB e clique em
   **Run** (▶ ou `Shift+F10`).

> **Observação sobre o Gradle Wrapper:** esta cópia do projeto veio sem
> `gradlew`, `gradlew.bat` e `gradle/wrapper/gradle-wrapper.jar` (só o
> `gradle-wrapper.properties`, apontando para o Gradle 9.3.1). Abrindo pelo
> Android Studio ele usa o Gradle embutido e funciona normalmente; para
> gerar os scripts do wrapper, rode a tarefa `wrapper` pelo painel Gradle
> do Android Studio (ou `gradle wrapper` com um Gradle instalado) e
> confirme os arquivos gerados no repositório. Sem isso, comandos de
> terminal como `./gradlew test` não funcionam.

### Testes

Os testes unitários ficam em `app/src/test/` (fórmulas de queda de tensão
e potência, casos-limite, validação e formatação pt-BR, orçamento por
rolos). Para rodar: painel **Gradle** do Android Studio →
`:app → Tasks → verification → testDebugUnitTest`, ou
`./gradlew testDebugUnitTest` após gerar o wrapper.

## Estrutura do projeto

```
calculos/
├── app/
│   ├── build.gradle.kts            # módulo Android (Compose, Room, Firebase)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/
│       │   │   ├── MainActivity.kt          # navegação (barra inferior / lateral)
│       │   │   ├── model/
│       │   │   │   ├── ElectricalCalculations.kt  # queda de tensão + potência/Ohm
│       │   │   │   ├── CableModels.kt             # bitolas, cores, orçamento, tabelas
│       │   │   │   └── InputValidation.kt         # parse/formatação pt-BR e validação
│       │   │   ├── data/                    # Room (banco, DAOs), repositório, dados padrão, acesso local
│       │   │   ├── viewmodel/CableViewModel.kt    # estado das telas (StateFlow)
│       │   │   └── ui/
│       │   │       ├── theme/               # cores laranja/slate, tipografia, formas
│       │   │       ├── components/          # campo numérico validado, visual do cabo
│       │   │       └── screens/             # as 7 telas listadas acima
│       │   └── res/                         # ícone, strings, cores XML
│       ├── test/                            # testes unitários (JUnit/Robolectric)
│       └── androidTest/                     # testes instrumentados
├── gradle/libs.versions.toml       # versões das dependências
├── build.gradle.kts                # plugins do projeto
├── settings.gradle.kts
├── debug.keystore                  # assinatura de debug (builds de teste)
├── INSTRUCOES_WINDOWS_README.md    # passo a passo detalhado para Windows
└── README.md                       # este arquivo
```

## Tecnologias

- Kotlin + Jetpack Compose (Material 3), arquitetura MVVM com `StateFlow`
- Room (SQLite) para tabelas e orçamentos; `SharedPreferences` para sessão
- Min SDK 24 (Android 7.0) · Target/Compile SDK 36 (Android 16)
- Gradle com Kotlin DSL e Version Catalog

## Limitações conhecidas

- O botão "Continuar com o Google" ainda **não** é o login real do
  Google/Firebase: ele apenas salva um perfil local no aparelho. As
  dependências do Firebase Auth estão comentadas em `app/build.gradle.kts`
  para quando a autenticação de verdade for ligada.
- As capacidades de corrente por bitola usam o método de referência B1
  (eletroduto embutido, 2 condutores carregados) e não aplicam fatores de
  correção de temperatura/agrupamento — confira a NBR 5410 para o método
  de instalação real da obra.
- Preços das tabelas padrão são valores de referência cadastrados no app;
  atualize pela tela **Tabelas** conforme a cotação da semana.
