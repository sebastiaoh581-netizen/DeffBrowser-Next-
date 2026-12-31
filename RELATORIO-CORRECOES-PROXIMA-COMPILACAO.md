> **Nota de versão:** Este documento contém registos históricos anteriores à migração Chromium v1.3.0. Para o estado atual, consultar `README.md` e `RELATORIO-MIGRACAO-CHROMIUM-v1.3.0.md`.

> **Estado atual v1.2.0:** o `minSdk` atual é 26 (Android 8.0+) porque GeckoView 162 exige API 26. A referência a `minSdk 23` abaixo pertence à configuração histórica anterior e já não representa o projeto atual.

> **Nota de atualização (24/12/2026):** este relatório regista uma etapa anterior. Após o log mais recente, a configuração atual foi atualizada para API 37.2 (`compileSdkMinor 2`), AGP 9.4.1, Gradle 9.6.0 e KGP 2.5.0. O import incorreto de `PrivateBrowsingActivity` também foi removido. Consulte `RELATORIO-ARQUITETURA-MODULAR-v5.md` para o estado atual.

# Relatório — preparação da próxima compilação

## Alterações
- `compileSdk`: 35 → 37.
- Android Gradle Plugin: 8.7.3 → 9.2.1.
- Gradle Wrapper: 8.9 → 9.4.1.
- Removido `org.jetbrains.kotlin.android` como plugin separado, usando o Kotlin integrado no AGP 9.2.x.
- `targetSdk` mantido em 35 para não ativar alterações de comportamento em execução nesta correção de toolchain.
- `minSdk` mantido em 23, Java 17 e AndroidX Core 1.15.0.

## Verificações
- Configurações Gradle e referências de versões revistas estaticamente.
- Estrutura do ZIP e ficheiros de configuração validados.
- A compilação Android ainda não foi executada neste ambiente; o resultado deve ser confirmado no próximo build do Codemagic.

## Nota
O projeto recebido contém AndroidX Core 1.15.0. Não foi substituído por 1.19.1, porque essa versão não consta do ZIP recebido. A correção foi aplicada à configuração efetivamente presente no pacote.


## Correção adicional — erro `kotlinOptions()`
- Removido o bloco legado `android { kotlinOptions { ... } }` de `app/build.gradle`.
- O projeto usa Kotlin integrado do Android Gradle Plugin 9.2.1. Nesse modo, o destino JVM do Kotlin acompanha `compileOptions.targetCompatibility` por padrão (Java 17), portanto a configuração duplicada não é necessária.
- Esta alteração corrige a falha de avaliação do projeto reportada no Codemagic; não representa confirmação de compilação completa.

## Correção adicional — incompatibilidade Kotlin 2.2.10 / 2.4.21

- O novo log confirma que o compilador Kotlin resolvido pelo AGP 9.2.1 estava na linha 2.2.x, enquanto a biblioteca padrão Kotlin resolvida com GeckoView 162.0.20261214154921 contém metadados 2.4.0.
- Adicionado `org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21` ao `buildscript` de raiz, conforme a configuração de versão específica do KGP para Kotlin integrado documentada pelo Android Developers.
- Mantido AGP 9.2.1, Gradle 9.4.1, Java 17 e Kotlin integrado. Não foi aplicado `org.jetbrains.kotlin.android` no módulo.
- As dezenas de referências Kotlin não reconhecidas no log são consequência da incompatibilidade de metadados; não foram editadas individualmente.
- A compilação ainda precisa ser executada no Codemagic para revelar eventuais erros independentes após o alinhamento do compilador.

## Correção adicional — assinatura GeckoView

- Corrigida a nulabilidade do parâmetro `uri` no override `GeckoSession.NavigationDelegate.onLoadError` de `String` para `String?`, em conformidade com a API pública GeckoView, que declara esse argumento como anulável.
- Esta era uma incompatibilidade de assinatura independente do erro de metadados Kotlin.

## Higiene do ambiente Codemagic

- O log recebido também contém diagnósticos para `com/deff/browser/` (namespace antigo), enquanto o ZIP atual contém apenas `com/deff/browsera/`.
- Atualizado o workflow Codemagic para remover essa pasta antiga, se existir no clone do repositório, antes de compilar.
- O workflow executa `clean assembleDebug` para evitar artefactos de builds anteriores.
