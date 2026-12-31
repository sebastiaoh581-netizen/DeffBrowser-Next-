# Deff Browser A — Relatório de correção v1.5.2

## Causa confirmada no log v1.5.1

O build falhou durante a configuração do módulo `:core:browser-engine`, ao aplicar `org.jetbrains.kotlin.android`.
O log indica que o Kotlin Gradle Plugin tentou usar `BaseExtension`, mas o AGP 9.4.1 estava a expor a nova DSL (`android.newDsl=true`). A falha ocorreu antes das tarefas de compilação Kotlin, testes ou empacotamento.

## Correção aplicada

- Mantido AGP 9.4.1.
- Mantido Gradle Wrapper 9.6.0.
- Mantido Kotlin Gradle Plugin 2.5.0.
- Mantido `android.builtInKotlin=false` para usar o plugin Kotlin externo.
- Adicionado `android.newDsl=false` para ativar temporariamente a DSL legada necessária à integração do plugin.
- Adicionada verificação destas duas propriedades no script Codemagic.
- Atualizado `versionName` para 1.5.2 e `versionCode` para 27.
- Mantidos Aria2, Chromium, módulos e ABI `arm64-v8a`.

A compatibilidade de KGP 2.5.0 com AGP 9.4.1 e Gradle 9.6.0 é indicada na matriz oficial Kotlin. A documentação Android descreve `android.newDsl=false` como opção temporária para compatibilidade com plugins que ainda dependem da DSL antiga.

## Verificações realizadas neste ambiente

- Integridade estrutural do ZIP: a verificar após empacotamento.
- Sintaxe YAML: a verificar.
- Sintaxe Bash do bloco Codemagic: a verificar.
- XML: a verificar.
- Configuração das versões e propriedades: a verificar.
- Compilação Gradle / testes / APK / AAB: **não executados**. O ambiente não conseguiu resolver `services.gradle.org` (DNS `UnknownHostException`).

## Estado

Pacote candidato para novo teste no Codemagic. Não declarar como build aprovado até que `testDebugUnitTest`, `assembleDebug` e `bundleRelease` terminem com sucesso no Codemagic.
