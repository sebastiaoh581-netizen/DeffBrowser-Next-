# Relatório técnico — Deff Browser A v1.5.1

## Correção principal
A v1.5.0 falhava durante `:features:downloads:compileDebugKotlin`: o Kotlin integrado no AGP 9.5.3 não conseguia ler metadados Kotlin 2.4.0 emitidos pela biblioteca `cn.enaium.aria2:aria2-kmp-android:1.0.0-fixed.1.37.0`.

A v1.5.1 alinha o toolchain usando uma combinação documentada na matriz de compatibilidade Kotlin/AGP/Gradle:
- Android Gradle Plugin: **9.4.1**
- Gradle Wrapper: **9.6.0**
- Kotlin Gradle Plugin: **2.5.0**
- Java: **17**
- compileSdk: **37, minor 2**
- ABI: **arm64-v8a** exclusivamente

O Kotlin integrado do AGP foi desativado por `android.builtInKotlin=false`; o plugin externo `org.jetbrains.kotlin.android` 2.5.0 é aplicado aos módulos com código Kotlin. Não foi usado `-Xskip-metadata-version-check`, não foi excluída a stdlib e a dependência Aria2 foi preservada.

## Versão
- versionName: `1.5.1`
- versionCode: `26`

## Verificações executadas no pacote
- Integridade ZIP e leitura de todos os membros.
- Sintaxe Bash do `gradlew` validada com `bash -n`.
- Os 6 ficheiros XML do projeto foram analisados sem erros.
- YAML do Codemagic analisado com parser YAML.
- Verificação de invariantes de versões, ARM64 e dependência Aria2 concluída.
- Presença de `codemagic.yaml` na raiz.
- Presença de Gradle Wrapper e propriedades.
- Consistência das versões AGP/KGP/Gradle declaradas.
- Kotlin plugin aplicado aos nove módulos com configuração Kotlin.
- Verificação da configuração ARM64 e dos metadados de versão.

## Limitações
Este ambiente não dispõe de Android SDK/NDK. A tentativa de executar o Gradle Wrapper foi bloqueada por DNS (`UnknownHostException: services.gradle.org`), antes de o Gradle iniciar ou resolver plugins. Portanto, esta entrega **não é uma confirmação de build Android**. O Codemagic deve executar `testDebugUnitTest`, `assembleDebug` e `bundleRelease`; o log seguinte é necessário para validar a compilação real.

## Preservação
A v1.5.0 não foi alterada e continua guardada na Biblioteca como versão anterior.
