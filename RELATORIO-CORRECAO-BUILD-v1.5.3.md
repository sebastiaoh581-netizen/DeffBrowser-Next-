# Deff Browser A — v1.5.3

## Origem da correção
O log do Codemagic da v1.5.1 falhou ao configurar `:core:browser-engine`, porque o módulo aplicava `org.jetbrains.kotlin.android` enquanto AGP 9.4.1 tinha `android.newDsl=true`. A falha ocorreu antes de compilar Kotlin ou executar testes.

## Correção aplicada
- Migração de todos os módulos Android para o Kotlin integrado do AGP 9.4.1.
- Remoção do plugin externo `org.jetbrains.kotlin.android` de todos os `build.gradle` de módulos e do bloco `plugins` de raiz.
- KGP 2.5.0 fixado no `buildscript` de raiz (`org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0`) para que o compilador leia a metadata 2.4.0 usada pela dependência Aria2.
- `android.builtInKotlin=true`; removidas as opções de compatibilidade legada `android.builtInKotlin=false` e `android.newDsl=false`.
- Codemagic agora verifica que o Kotlin integrado está ativo e bloqueia referências residuais ao plugin externo.
- AGP 9.4.1, Gradle 9.6.0, Java 17, compileSdk 37.2, versionName 1.5.3, versionCode 28, ABI `arm64-v8a`.
- Aria2, Chromium/WebView, módulos e funcionalidades do gestor de downloads preservados.

## Evidência técnica externa
A documentação Android orienta remover `org.jetbrains.kotlin.android` dos ficheiros dos módulos e, quando se pretende uma versão KGP diferente da versão runtime padrão do AGP, fixá-la no `buildscript` de raiz. A matriz Kotlin lista KGP 2.5.0 como compatível com Gradle 8.14–9.8.1 e AGP 8.8.2–9.4.1. O conjunto AGP 9.4.1 / Gradle 9.6.0 / KGP 2.5.0 está, portanto, dentro dos intervalos publicados.

Fontes:
- https://developer.android.com/build/migrate-to-built-in-kotlin
- https://kotlinlang.org/docs/gradle-configure-project.html
- https://developer.android.com/build/releases/agp-9-4-0-release-notes

## Verificações locais executadas
- Integridade estrutural do ZIP de origem: aprovada.
- XML: 6 ficheiros analisados, sem erros de parsing.
- YAML do Codemagic: parsing aprovado.
- Bloco shell do Codemagic: `bash -n` aprovado.
- Gradle wrapper, JAR e properties presentes.
- Todos os módulos Android revistos para remover a aplicação do plugin Kotlin externo.
- Propriedades Gradle, versões, `versionCode` e ABI conferidas.

## Limitações — não declarar build aprovado
A tentativa local de iniciar Gradle falhou antes da configuração do projeto por `UnknownHostException: services.gradle.org`. Este ambiente também não tem Android SDK/`android.jar`. Por isso, não foi possível executar `help`, `testDebugUnitTest`, `assembleDebug` ou `bundleRelease` com Gradle real. A validação de YAML/XML/scripts e a compatibilidade documental não substituem um build Android.

**Estado:** pacote corrigido e estaticamente validado, pronto para a próxima execução de Codemagic; não há ainda prova de APK/AAB compilado. Só considerar concluído quando as etapas de testes e empacotamento terminarem com sucesso no Codemagic.
