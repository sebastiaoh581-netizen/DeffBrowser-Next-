# Deff Browser A v1.5.7 — integração completa dos motores pedidos

## Integrações adicionadas
1. **AdblockAndroid JNI 1.0** (`com.github.Edsuns.AdblockAndroid:ad-filter:1.0`, JitPack)
   - Inicialização do singleton `AdFilter` na atividade.
   - Integração em `BrowserTab`: `setupWebView`, `shouldIntercept` e `performScript`.
   - Subscrições iniciais: AdGuard Base, AdGuard Tracking Protection, EasyPrivacy e AdGuard Annoyances.
   - O controlo mestre acompanha a preferência `block_ads_trackers`.
   - Licença do projeto upstream: LGPL-2.1. A distribuição deve incluir a licença e respeitar os requisitos de relinkabilidade/código-fonte aplicáveis.

2. **Media3 1.11.2**
   - `media3-exoplayer`, `media3-exoplayer-dash`, `media3-exoplayer-hls` e `media3-ui`.
   - Nova `MediaPreviewActivity` com `ExoPlayer` e `PlayerView`.
   - Pré-visualização de URLs diretos, HLS e DASH a partir do Centro de capturas.
   - Passa User-Agent, Referer e Cookie da origem quando disponíveis.
   - Não contorna DRM, autenticação ou restrições de acesso.

3. **Ketch 0.10.5 (core/DASH) e Ktor Android 0.10.2**
   - Artefactos Android `core-android`, `ktor-android`, `dash-android`.
   - `KetchDashTransferEngine` cria um motor Ketch e regista a fonte DASH.
   - Manifestos `.mpd` são encaminhados para a fonte finita DASH do Ketch; HLS continua no motor HLS do Deff já existente.
   - A tarefa aguarda estado terminal e informa sucesso/falha. HLS continua a usar o motor HLS Deff já existente.
   - Limitação: as transferências finitas de media do Ketch não retomam a partir de um segmento parcial; a biblioteca pode reiniciar a stream desde o início.

4. **Downpour 0.13.0**
   - `DownpourTransferEngine` para transferências HTTP(S) normais.
   - Até 8 ligações por download, fila e serviço de primeiro plano fornecidos pela biblioteca.
   - O motor Deff continua disponível como fallback automático se o enqueue do Downpour falhar.
   - Toggle nas Definições para escolher Downpour ou o motor Deff em novos downloads.
   - FileProvider dedicado para o Downpour.

## Preservação
- `ResumableTransferManager` preservado.
- `ParallelRangeDownloader` preservado.
- `Aria2TorrentEngine` preservado.
- Chromium/WebView preservado.
- `arm64-v8a` permanece como única ABI configurada no módulo app.
- A versão do app foi atualizada para 1.5.7 / versionCode 32.

## Limites e pontos a validar no Codemagic
- O artefacto AdblockAndroid é legado e vem do JitPack; a compatibilidade efetiva com AGP 9.4.1, Kotlin embutido 2.5.0 e o ABI arm64-v8a só fica confirmada depois de resolver dependências e compilar.
- Verificar se o artefacto AdblockAndroid inclui `arm64-v8a` e se o carregamento JNI ocorre sem `UnsatisfiedLinkError`.
- O Ketch 0.10.5 (core/DASH) e Ktor Android 0.10.2 é uma biblioteca ainda pré-1.0; a API pode mudar. Confirmar resolução de `core-android`, `ktor-android`, `hls-android` e `dash-android` no Maven Central.
- Downpour 0.13.0 depende de Kotlin 2.4.x, Room, WorkManager, OkHttp 5 e serviço Android. Verificar resolução/transitive dependency conflicts.
- Media3 1.11.2 é a versão estável publicada na documentação AndroidX consultada em 21/12/2026.
- A interface atual ainda não apresenta uma lista unificada de tarefas Ketch e Downpour no painel antigo de transferências; Ketch/Downpour mantêm as suas próprias filas/serviços.
- O serviço keep-alive existente do Deff foi estendido para manter tarefas Ketch ativas durante a atividade em segundo plano; validar comportamento após o processo ser encerrado pelo sistema.
- Os downloads Ketch de HLS/DASH são apenas para streams finitas compatíveis; streams live, DRM/ContentProtection, múltiplos períodos DASH e formatos fora do subconjunto suportado podem falhar.
- A integração Media3 é para reprodução, enquanto Ketch é o motor de gravação de streams finitas. São funções complementares.

## Plano de validação obrigatório
1. `./gradlew --no-daemon clean`
2. `./gradlew --no-daemon testDebugUnitTest`
3. `./gradlew --no-daemon assembleDebug`
4. `./gradlew --no-daemon bundleRelease`
5. Confirmar APK/AAB só com `arm64-v8a`.
6. Testar bloqueio nativo e cosmético, navegação normal, e exceções.
7. Testar reprodução DASH/HLS/MP4 e falhas de URLs protegidas.
8. Testar download HTTP por Downpour, pausa/retoma, fila, reinício do processo e fallback Deff.
9. Testar HLS/DASH finitos pelo Ketch e verificar o ficheiro final e o nome/contêiner.

## Estado
Código e configuração preparados no ZIP. Nenhum build Android completo foi executado nesta sessão. Não considerar a versão pronta para distribuição até os passos do Codemagic passarem e o APK ser testado no dispositivo.
