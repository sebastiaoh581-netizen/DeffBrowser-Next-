# Deff Browser A — Plano de evolução dos downloads (base v1.3.0)

## Arquitetura atual

```text
Android System WebView (Chromium)
          |
   BrowserTab / Kotlin
          |
   DownloadListener + CookieManager
          |
   ResumableTransferManager
          |-- Executor fixo de 3 workers
          |-- HTTP/HTTPS com pausa e retoma Range validada
          |-- HLS VOD simples, sequencial e não encriptado
          |-- Persistência SharedPreferences/ficheiros parciais
          |-- DownloadKeepAliveService (foreground dataSync)
          |
   Explorador SAF + FileProvider
```

## Estado atual

### Implementado
- Navegação migrada para Android System WebView (Chromium).
- Captura de URLs de download pelo WebView, com User-Agent, Referer e cookies de sessão.
- Fila de downloads HTTP/HTTPS com até três workers simultâneos.
- Pausa, retoma Range validada, cancelamento e persistência.
- HLS VOD simples, não encriptado, processado sequencialmente.
- Serviço foreground com notificação e wake lock limitado, associado a tarefas ativas.
- Explorador de ficheiros e integração SAF.
- Distribuição apenas ARM64.

### Ainda não implementado
- aria2 nativo ARM64 e respetiva ponte JSON-RPC.
- BitTorrent, magnet links e `.torrent`.
- Segmentação HTTP paralela por ficheiro (multi-connection semelhante ao 1DM).
- Limite de velocidade por tarefa, agendamento e retries configuráveis.
- DASH e reconstrução de segmentos.
- yt-dlp/FFmpeg.
- Recuperação automática das tarefas depois de morte do processo; atualmente os trabalhos interrompidos regressam pausados.
- Banco de dados Room para tarefas (o estado atual usa persistência local existente).

## Próxima implementação recomendada

1. Criar uma prova de conceito aria2 para `arm64-v8a` com Android NDK, sem ainda alterar o gestor atual.
2. Validar RPC apenas em loopback, token aleatório, ciclo de vida do processo, armazenamento, retoma e integridade dos ficheiros.
3. Fazer auditoria GPL-2.0-or-later e preparar a distribuição do código-fonte correspondente antes de incluir aria2 no APK.
4. Integrar aria2 atrás de uma interface `DownloadEngine`, mantendo o motor Kotlin como fallback.
5. Adicionar BitTorrent como funcionalidade opcional, com limites de peers, conexões, dados e bateria; permitir apenas usos de conteúdo que o utilizador tenha direito de partilhar.
6. Adicionar segmentação paralela HTTP apenas quando o servidor confirmar `Accept-Ranges` e os intervalos `Content-Range`.
7. Adicionar Room e política de recuperação, preservando o comportamento de pausa explícita do utilizador.
8. Avaliar yt-dlp/FFmpeg separadamente, devido ao peso de Python, runtime JS, binários nativos e licenças.

## Regras técnicas e de segurança

- Não expor JSON-RPC à LAN ou à Internet.
- Não registar cookies, tokens ou cabeçalhos de autenticação.
- Não contornar DRM, paywalls ou autenticação.
- Validar tamanhos, intervalos, redirects e nomes de ficheiros.
- Não prometer aceleração quando o servidor não suporta Range ou limita ligações.
- Testar Android 12 no TECNO BF7 e versões Android posteriores.
- Medir APK/AAB ARM64 reais antes de definir metas de tamanho.

## Validação da v1.3.0

A compilação local não foi possível porque o Gradle Wrapper não conseguiu resolver `services.gradle.org` por falha DNS. Executar Codemagic para `testDebugUnitTest`, `testReleaseUnitTest`, `assembleDebug` e `bundleRelease`; depois testar num dispositivo ARM64.
