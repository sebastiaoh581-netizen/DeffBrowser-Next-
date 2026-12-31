# Deff Browser A v1.5.9 — relatório de correções aplicadas

## Alterações

1. **AdblockAndroid** — corrigidas as chamadas para `AdFilter.get()` sem argumento `Context`, conforme o README oficial. Falhas de inicialização, configuração e interceptação passam a ser registadas em Logcat.
2. **Downpour 0.13.0** — adaptador ajustado para `Downpour.getInstance(context, DownloadManagerConfig(...))` e `downloadRequest(url, destinationPath)`. A tarefa é observada através de Flow; o browser recebe percentagem e velocidade, estado de conclusão e falha. O motor Deff continua como fallback quando o enqueue falha.
3. **Ketch** — `core`, `ktor`, `dash` e `sqlite` alinhados em 0.10.5. A fila DASH usa `DriverFactory` e `createSqliteTaskStore`, evitando o armazenamento apenas em memória.
4. **Media3** — removidos Cookie e Referer da reprodução. Só User-Agent é encaminhado, mitigando o risco de enviar credenciais a uma origem diferente após redirecionamento.
5. **Distribuição** — README atualizado; incluído texto integral LGPL-2.1; removido ZIP inválido antigo que estava dentro do projeto; versão incrementada para 1.5.9 / code 33.

## Preservado

- `ResumableTransferManager` e `ParallelRangeDownloader`.
- aria2 / BitTorrent.
- Motor HLS existente.
- WebView/Chromium.
- ABI exclusiva `arm64-v8a`.

## Validação executada

- 7 ficheiros XML analisados: válidos.
- `codemagic.yaml`: analisado sem erro.
- `gradlew`: sintaxe Bash válida.
- Módulos Kotlin puros (`engines/media`, `engines/adblock`, `engines/security`, `core/common`): compilados com `kotlinc`.
- ZIP final: CRC verificado, sem erros de integridade.
- Metadados: versão 1.5.9, versionCode 34 e ABI `arm64-v8a` confirmados.

## Validação pendente

A alteração de código não equivale a um APK validado. A tentativa de compilação Gradle foi bloqueada antes de iniciar a configuração do projeto porque o ambiente não conseguiu resolver `services.gradle.org` (`UnknownHostException`). É necessário executar Gradle/Codemagic com acesso aos repositórios Maven/JitPack e testar num dispositivo ARM64. Em particular, confirmar a resolução do artefacto `sqlite-android:0.10.5`, os metadados nativos do AdblockAndroid para `arm64-v8a`, o fluxo Downpour em rede real e a restauração DASH após encerramento forçado do processo.
