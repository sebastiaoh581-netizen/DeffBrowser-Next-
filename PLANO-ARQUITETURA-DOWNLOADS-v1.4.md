# Deff Browser A — Arquitetura de downloads v1.4.0

```text
Android System WebView (Chromium)
          |
      BrowserTab
          |-- DownloadListener -> ResumableTransferManager
          |-- link magnet ------> Aria2TorrentEngine
          |
          +--------------------------+
                                     |
                         DownloadKeepAliveService
                                     |
                         notificação + wake lock

ResumableTransferManager
  |-- fila HTTP/HTTPS (até 3 tarefas)
  |-- probe Range + ETag/Last-Modified
  |-- ParallelRangeDownloader
  |     |-- 2 a 4 intervalos por ficheiro
  |     |-- executor global de 4 ligações
  |     |-- checkpoints por intervalo + sidecar de validador
  |     |-- montagem ordenada e validação de tamanho
  |-- fallback single-stream quando Range não é fiável
  |-- HLS VOD simples sequencial
  +-- persistência local

Aria2TorrentEngine (uma sessão / uma thread por processo)
  |-- aria2-kmp JNI / aria2 1.37.0
  |-- magnet URI / .torrent
  |-- DHT + LPD, fila, pausa, retoma, cancelamento
  |-- progresso, velocidade, pares
  +-- save-session / input-file
```

## Regras de segmentação HTTP

- Só ativar para ficheiros >= 4 MiB.
- Primeiro pedir `Range: bytes=0-0`; exigir HTTP 206 e `Content-Range` válido.
- Exigir tamanho total conhecido e `ETag` forte ou `Last-Modified`.
- Enviar `If-Range` e `Accept-Encoding: identity` em cada intervalo.
- Manter até quatro workers de intervalo globais, não quatro por cada tarefa.
- Cada parte tem checkpoint independente; não concatenar se qualquer parte estiver incompleta.
- Montar em temporário, validar tamanho e só então promover para o ficheiro final.
- Se o servidor não cumprir as condições, usar transferência sequencial; não fingir aceleração.

## Regras aria2/BitTorrent

- Uma única sessão aria2 por processo e todas as chamadas no mesmo thread.
- `keepRunning=true` para suportar pausa persistente.
- Ler cada `DownloadHandle` e fechá-lo antes do próximo `Session.run`.
- Usar aria2 somente para magnet e `.torrent` no build Android atual, porque o artefacto ARM64 não tem TLS.
- Downloads HTTP/HTTPS do navegador permanecem no motor Kotlin.
- DHT/LPD expõem o endereço IP público a pares; informar o utilizador.
- Não semear depois da conclusão (`seed-time=0`).
- Guardar estado e sessão; ainda é necessário testar recuperação real depois de encerramento do processo.
- Respeitar GPL-2.0-or-later e preparar código-fonte correspondente antes de distribuir.

## Build

- AGP 9.4.1 + Gradle 9.6.0 + KGP 2.5.0 + Java 17.
- `android.builtInKotlin=false`; plugin Kotlin aplicado aos módulos com fontes Kotlin.
- compileSdk 37.2, minSdk 26, targetSdk 35.
- ABI final exclusivamente `arm64-v8a`.

## Validação pendente

Build Codemagic Debug e Release, testes unitários, inspeção dos ABI no APK/AAB, R8/JNI, instalação Android 12+, HTTP Range real, fallback, magnet, `.torrent`, DHT, pausa/retoma e background.
