# Deff Browser A — Relatório de correções v1.4.4

Data: 24/12/2026  
Base: `DeffBrowserA-Chromium-DownloadManager-v1.4.3.zip` e log `build__test_and_package.log (2).txt`.

## Resultado da análise do último build

O log confirma falha em `:features:downloads:compileDebugKotlin`. A causa dominante era incompatibilidade de metadata Kotlin: o compilador em uso era 2.2.0, enquanto `aria2-kmp-android:1.0.0-fixed.1.37.0` trazia `kotlin-stdlib` 2.4.21 e API compilada com metadata 2.4.0. O compilador 2.2.0 só aceitava metadata até 2.3.0. A maioria dos erros como `runCatching`, `use`, `LinkedHashMap`, `synchronized`, `Result`, `ULong`, `apply`, `let` e operadores eram efeitos em cascata dessa incompatibilidade.

O log também mostrava acessos a `HttpURLConnection?` sem prova de não nulidade em `ResumableTransferManager.kt`. Esse ponto foi corrigido com referências locais não nulas para as ligações HTTP, tanto no caminho normal como nos segmentos HLS.

## Alterações aplicadas

### 1. Cadeia Kotlin unificada

- Fixado `org.jetbrains.kotlin.android` em **2.5.0** no build raiz.
- Desativado `android.builtInKotlin` para evitar que o KGP integrado do AGP 9.4.1 mantenha o compilador em 2.2.x.
- Aplicado o mesmo plugin Kotlin 2.5.0 nos nove módulos que contêm código Kotlin.
- Forçada a resolução das dependências `org.jetbrains.kotlin:kotlin-*` dos projetos para **2.5.0**, incluindo `kotlin-stdlib` e `kotlin-stdlib-common` transitivos.
- Alinhado o destino de bytecode Kotlin com Java em **JVM 17** em todos os módulos Kotlin.

A escolha 2.5.0 é compatível, segundo a matriz oficial do Kotlin, com Gradle 9.6.0 e AGP 9.4.1. A biblioteca aria2 pode manter a versão publicada com metadata 2.4.0 porque o compilador 2.5.0 é posterior e consegue lê-la.

### 2. Biblioteca aria2

- Mantida a dependência Android `cn.enaium.aria2:aria2-kmp-android:1.0.0-fixed.1.37.0`; não foi escolhida uma versão alternativa sem evidência de compatibilidade ou equivalência funcional.
- Mantida a API pública usada pelo projeto: `Aria2.libraryInit`, `Aria2.sessionNew`, `Session.addUri`, `Session.addTorrent`, `Session.run`, `getDownloadHandle`, eventos e controlos da fila.
- Mantido um único `Session` process-wide, operado pelo worker `DeffAria2Engine`, respeitando a regra documentada de uma sessão ativa e utilização serial da sessão numa única thread.
- Mantida a limitação documentada do artefacto Android ARM64: HTTPS não está ativado nesse build. Por isso, transferências HTTP(S) do browser continuam no motor nativo de intervalos; aria2 é usado para magnet/BitTorrent.

### 3. `Aria2TorrentEngine.kt`

- Reverificados os imports explícitos e os símbolos usados face à API pública documentada do pacote.
- Confirmada a sequência de inicialização: `libraryInit` → `sessionNew` → ciclo `run(RunMode.ONCE)` → `session.close` → `libraryDeinit`.
- Confirmado que comandos, polling e leitura dos handles são executados no mesmo worker da sessão.
- Não foi feita substituição especulativa da API de `.torrent` ou magnet.

### 4. `ResumableTransferManager.kt`

- Substituídos acessos posteriores à variável mutável nullable `connection` por referências locais não nulas (`activeConnection` e `activeSegmentConnection`).
- Aplicado nos downloads normais e na captura HLS, incluindo resposta, cabeçalhos, `inputStream` e desconexão.
- Mantidas as verificações de `Content-Range`, tamanho anunciado, retoma e integridade dos segmentos.
- Os erros de `ignoreCase`, `toLongOrNull`, `use`, `synchronized` e operadores serão reavaliados pelo compilador 2.5.0; no log anterior estavam misturados com os erros de metadata e não constituem prova isolada de defeito lógico.

### 5. Build e versão

- Versão da aplicação: **1.4.4** (`versionCode 19`).
- ABI mantida exclusivamente em `arm64-v8a`.
- Workflow Codemagic atualizado para imprimir a resolução de `kotlin-stdlib` antes dos testes e executar, por esta ordem, `testDebugUnitTest`, `assembleDebug` e `bundleRelease`.

## Verificações realizadas neste ambiente

- 6 ficheiros XML analisados pelo parser: OK.
- YAML do Codemagic analisado: OK.
- 9 módulos Kotlin verificados quanto ao plugin 2.5.0 e destino JVM 17: OK.
- Versão 1.4.4 e filtro ARM64 verificados: OK.
- Fluxos HTTP/HLS sem acessos diretos à variável nullable `connection`: OK.
- Presença estática dos pontos de API e ciclo de vida aria2: OK.
- Integridade do ZIP: verificada após empacotamento.

## Limitação importante: build real não executado

A tentativa local de executar `./gradlew --no-daemon --version` falhou antes de iniciar Gradle porque este ambiente não conseguiu resolver `services.gradle.org` (`UnknownHostException`). Também não há SDK Android/ambiente Gradle previamente instalado aqui. Portanto, **não foi possível executar de verdade os testes Debug, `assembleDebug` nem `bundleRelease` neste ambiente**.

O ZIP contém o workflow atualizado para executar essas tarefas no Codemagic. A versão 1.4.4 está corrigida e verificada estaticamente, mas só deve ser considerada aprovada para distribuição depois de um novo log Codemagic com `BUILD SUCCESSFUL` e os artefactos Debug/AAB presentes.

## Referências técnicas consultadas

- Kotlin — compatibilidade KGP/Gradle/AGP: https://kotlinlang.org/docs/gradle-configure-project.html
- Android Developers — Kotlin integrado e migração AGP 9: https://developer.android.com/build/migrate-to-built-in-kotlin
- Maven Central — `aria2-kmp-android`: https://central.sonatype.com/artifact/cn.enaium.aria2/aria2-kmp-android
- Documentação pública do pacote aria2-kmp e notas da API: https://socket.dev/maven/package/cn.enaium.aria2/aria2-kmp-androidnativex64
