# Deff Browser A — Auditoria v1.4.1

## Alterações aplicadas
- Migrados os 9 módulos Android que aplicavam `org.jetbrains.kotlin.android` para o Kotlin integrado do AGP 9.
- Ativado `android.builtInKotlin=true`.
- Removida a configuração global antiga baseada em `KotlinCompile`; com Kotlin integrado, o destino JVM segue `android.compileOptions.targetCompatibility`.
- Mantido KGP 2.5.0 no classpath de build para compatibilidade com os metadados Kotlin 2.4.21 publicados pela dependência aria2.
- Mantidos AGP 9.4.1, Gradle 9.6.0, Java 17, compileSdk 37 / minor 2, minSdk 26 e ABI `arm64-v8a`.
- Incrementadas as versões Android para versionCode 17 / versionName 1.4.1.
- O ZIP original v1.4.0 não foi alterado.

## Verificações estáticas
- O ZIP de origem passou `ZipFile.testzip()` sem erros.
- Foram inspecionados os scripts Gradle, configurações do wrapper, manifests, fontes Kotlin e estrutura de módulos.
- Os 9 módulos que aplicavam o plugin Kotlin externo foram migrados; não restaram aplicações de `org.jetbrains.kotlin.android` nos scripts de módulo.
- O projeto contém um motor HTTP com suporte a Range e um motor aria2 para magnet / `.torrent`.
- A dependência aria2-kmp declara licença GPL-2.0-or-later e metadados Kotlin 2.4.21.
- O motor aria2 documenta que o build ARM64 publicado não tem backend TLS; por isso, os downloads HTTPS comuns continuam no motor HTTP nativo. Não se deve anunciar HTTPS via aria2 ARM64 como suportado.
- O filtro de ABI da aplicação permanece apenas `arm64-v8a`.

## Limitações / pontos que ainda exigem CI e dispositivo
- A tentativa local de `./gradlew help --stacktrace` não chegou à configuração do projeto: o ambiente não conseguiu resolver `services.gradle.org` (`UnknownHostException`). Portanto, não houve compilação Android nem execução de testes. É necessário executar o workflow Codemagic para confirmar a resolução real dos plugins/dependências, compilação Kotlin, testes e empacotamento APK/AAB.
- Não foi possível confirmar por execução real o comportamento de downloads em segundo plano, retomada após encerramento do processo, magnet ou `.torrent`.
- O serviço foreground declara `dataSync`; confirmar em dispositivo Android 12+ e nas versões-alvo as regras de execução em segundo plano.
- A biblioteca aria2 é GPL-2.0-or-later; avaliar obrigações de distribuição e avisos de licença antes de publicar.
- A versão da dependência aria2-kmp é recente; o build CI deve validar a disponibilidade e integridade do artefacto no Maven Central.

## Estado
**Correção de configuração aplicada; validação de compilação Android pendente.**
