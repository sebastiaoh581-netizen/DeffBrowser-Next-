# Deff Browser A 1.5.15

Navegador Android nativo em Kotlin, com páginas executadas pelo **Android System WebView (Chromium)**. O APK não incorpora uma distribuição Chromium independente: utiliza o fornecedor WebView instalado e atualizado no dispositivo.

## Funcionalidades desta revisão

### Navegador e interface
- Navegação HTTP/HTTPS, separadores individuais, voltar/avançar, recarregar e pesquisa/endereço.
- Página inicial com pesquisa, atalhos e ações rápidas para Downloads, Ficheiros, Separadores e Capturas.
- Interface inicial sem contornos decorativos nos atalhos e no campo de pesquisa.
- Temas Escuro, Preto AMOLED, Azul e Claro, guardados nas preferências.
- Proteção de navegação, bloqueio de pop-ups, Safe Browsing, mixed content bloqueado e acesso a ficheiros locais desativado no WebView.
- Deteção de recursos multimédia via DOM/Resource Timing; modo de leitura sem ponte JavaScript nativa exposta à página.
- Links `magnet:` são interceptados pelo navegador; antes de iniciar, o Deff pede confirmação e explica a exposição do IP em P2P.

### Gestor HTTP/HTTPS
- Fila persistente com até três tarefas de transferência simultâneas.
- **Segmentação paralela de um ficheiro:** ficheiros com pelo menos 4 MiB podem ser divididos em 2–4 intervalos HTTP Range, com até quatro workers de intervalo partilhados globalmente.
- A segmentação só é ativada após validar `206 Partial Content`, `Content-Range`, tamanho total e um validador `ETag` forte ou `Last-Modified`.
- Cada intervalo tem ficheiro parcial próprio e metadados do validador; a retoma verifica que o recurso continua a ser o mesmo antes de reutilizar as partes.
- As partes são montadas na ordem correta e o ficheiro final só é promovido depois de validar o tamanho completo.
- Se o servidor não suportar Range de forma fiável, não indicar o tamanho ou não fornecer validador, o gestor recua para uma ligação normal.
- Pausa, retoma, cancelamento e persistência de estado.
- Cookies, User-Agent e Referer do WebView encaminhados para downloads iniciados por páginas.
- HLS VOD simples, não encriptado, continua sequencial e com validações.

### aria2 / BitTorrent
- Integração JNI de **aria2 1.37.0** através de `aria2-kmp`.
- Adição de links `magnet:` por colagem no endereço, toque num link numa página ou ação no ecrã Transferências.
- Importação de ficheiros `.torrent` através do seletor seguro do Android (SAF), com limite de 10 MiB por ficheiro de metadados.
- Fila, estado, progresso, velocidade, número de pares, pausa, retoma e cancelamento.
- DHT e Local Peer Discovery ativados; limite de 50 pares; `seed-time=0` para não continuar a semear após conclusão.
- O estado aria2 usa `save-session`/`input-file` com gravação periódica.
- **Limitação importante:** a compilação Android ARM64 publicada deste binding não tem backend TLS. Por isso, aria2 é usado para BitTorrent/magnet; os downloads de navegador HTTP/HTTPS continuam no gestor Kotlin, incluindo segmentação Range. Rastreadores `https://` não são suportados por esta compilação; DHT e trackers UDP/HTTP podem ser usados quando disponíveis. Não encaminhar downloads HTTPS para este aria2 ARM64.
- BitTorrent é P2P: outros pares podem ver o endereço IP público durante a transferência. Usar apenas conteúdos que exista autorização para obter ou partilhar.

### Serviço e ficheiros
- Serviço foreground `dataSync` com notificação e wake lock temporizado enquanto existem transferências HTTP ou BitTorrent ativas.
- Explorador de ficheiros com categorias, abertura via FileProvider e acesso a pastas/documentos via SAF.
- Modo privado em processo separado (`:private`), com `WebView.setDataDirectorySuffix("deff_private")` em Android 9+.

## Ambiente de compilação

- Android Gradle Plugin 9.4.1
- Gradle Wrapper 9.6.0
- Kotlin Gradle Plugin 2.5.0 (o binding aria2 foi compilado com Kotlin 2.4.21; KGP 2.5.0 lê esse metadata)
- Java 17; compileSdk 37.2; minSdk 26; targetSdk 35
- AndroidX Core 1.15.0
- Application ID: `com.deff.browsera`
- Apenas `arm64-v8a` através de `ndk.abiFilters`; as restantes ABIs do AAR aria2 devem ser filtradas na aplicação final.

## Compilar no Codemagic

Executar num ambiente com Android SDK 37.2 e Java 17:

```bash
./gradlew clean testDebugUnitTest assembleDebug --stacktrace
./gradlew bundleRelease --stacktrace
```

Depois confirmar que APK/AAB contêm apenas `arm64-v8a`, instalar num dispositivo ARM64 Android 12+, testar navegação, download HTTP segmentado, fallback sem Range, pausa/retoma, magnet, `.torrent`, pausa BitTorrent, modo privado e SAF.

**Estado de validação:** a lógica de segmentação foi testada localmente com um servidor HTTP de teste (retoma de uma parte parcial e montagem ordenada passaram). O projeto Android completo ainda não foi compilado nesta sessão: não existe Android SDK/`android.jar` no ambiente e o Wrapper depende de transferência de Gradle. O primeiro build Codemagic é obrigatório antes de considerar a versão pronta para instalação.

## Licenças de terceiros

A integração aria2 está licenciada sob GPL-2.0-or-later. Consultar `THIRD_PARTY_NOTICES.md` e `COPYING-ARIA2-GPL-2.0.txt`. Antes de distribuir APK/AAB, rever e cumprir os requisitos GPL de código-fonte correspondente, avisos e redistribuição.

## Arquitetura

- `core:browser-engine`: `BrowserTab`, adaptador Android WebView/Chromium.
- `features:downloads`: gestor HTTP/HTTPS segmentado, motor aria2 BitTorrent, persistência e serviço foreground.
- `features:privacy`: Activity privada isolada.
- `engines:media`: classificação e encaminhamento multimédia.
- `engines:security`: políticas de navegação.
- `engines:adblock`: bloqueio de hosts.

O relatório detalhado desta revisão está em `RELATORIO-V1.4.0.md`; o plano atualizado está em `PLANO-ARQUITETURA-DOWNLOADS-v1.4.md`.


## v1.4.7 — melhorias do gestor de transferências

- Até quatro segmentos HTTP paralelos por ficheiro, com pool global dimensionado para três tarefas HTTP simultâneas.
- Retentativas automáticas com espera progressiva para falhas transitórias de rede e respostas HTTP 408, 429 e 5xx.
- Checkpoints paralelos vinculados ao URL, tamanho, validador HTTP e quantidade de segmentos, evitando reutilização de partes incompatíveis.
- Retoma por segmento preservada após interrupções; respostas HTTP ou intervalos inconsistentes continuam a falhar de forma segura.
- Mantidos aria2/BitTorrent (magnet e .torrent), HLS e ABI arm64-v8a.


## v1.4.9 — correção do controlo pré-build
- Corrigido falso positivo na verificação de migração Kotlin do Codemagic: o comentário explicativo no `build.gradle` já não contém a assinatura pesquisada pelo controlo.
- Mantida a verificação que bloqueia referências residuais ao plugin Kotlin Android nos scripts Gradle.
- Versão Android atualizada para 1.4.9 (versionCode 23).


## v1.5.3 — migração para Kotlin integrado do AGP
- Migrados todos os módulos Android para Kotlin integrado do AGP 9.4.1.
- Removidas as aplicações do plugin externo `org.jetbrains.kotlin.android`.
- KGP 2.5.0 fixado no `buildscript` de raiz, conforme o guia oficial Android, para ler metadados Kotlin 2.4.0 da dependência Aria2.
- Ativada a DSL moderna e removidas as opções temporárias `android.builtInKotlin=false` e `android.newDsl=false`.
- Gradle 9.6.0, Java 17, compileSdk 37.2, ARM64 (`arm64-v8a`).


## v1.5.6 — reforço do bloqueio de rede
- Adicionado motor local de regras ABP para bloqueio por URL, tipo de recurso, domínio de origem e estado third-party.
- Adicionadas exceções `@@` e opções comuns de tipo de recurso.
- Integrado com a interceptação de pedidos WebView e com o Centro de proteção.
- As regras personalizadas são guardadas localmente e podem ser removidas na interface.
- Preservados os motores de transferência HTTP segmentada, HLS e aria2/BitTorrent.
- DASH continua detetado, mas ainda não dispõe de transferência offline própria nesta versão.
- Consultar `RELATORIO-MELHORIAS-v1.5.6.md` para limites e estado de validação.


## v1.5.7 — integração multimédia e motores de transferência
- AdblockAndroid JNI/C++ ligado ao ciclo de vida do WebView, com subscrições EasyList/AdGuard e injeção de regras cosméticas/scriptlets.
- Media3 1.11.2 adicionado para reprodução de recursos diretos, HLS e DASH.
- Ketch adicionado como motor de transferência DASH finita; o HLS mantém o motor Deff existente.
- Downpour 0.13.0 adicionado para downloads HTTP segmentados e persistentes; o motor Deff continua como fallback.
- Mantidos os módulos de transferência Deff e o motor aria2 existente.
- Ver `RELATORIO-INTEGRACAO-v1.5.7.md` para limites, licenças e estado de validação.


## v1.5.10 — correções de integração e persistência
- Corrigida a utilização da API singleton do AdblockAndroid (`AdFilter.get()`), com registo de falhas JNI/interceptação em vez de as ocultar silenciosamente.
- Adaptador Downpour atualizado para a API documentada 0.13.0 (`destinationPath` e `DownloadManagerConfig`) e com observação do progresso, velocidade, conclusão e falhas.
- Alinhados os módulos Ketch em 0.10.5 e ativado armazenamento SQLite para restaurar tarefas DASH após reinício.
- O preview Media3 deixa de encaminhar `Cookie` e `Referer`; apenas o User-Agent é enviado, reduzindo a exposição de credenciais em redirecionamentos.
- Atualizada a documentação, incluído o texto integral LGPL-2.1 e removido o ZIP inválido de versão antiga que estava aninhado no projeto.
- Mantidos os motores Deff/aria2, HLS e o filtro ABI `arm64-v8a`.
- Versão Android: 1.5.10 / versionCode 35.


## v1.5.11 — correção de colisão dos FileProviders
- Criada a classe `DeffFileProvider` para o FileProvider próprio da aplicação.
- Removida a declaração duplicada do provider Downpour no manifesto da aplicação; o provider da biblioteca permanece responsável pelos seus próprios caminhos.
- Mantido o provider da aplicação com a autoridade `${applicationId}.fileprovider` e o recurso `@xml/file_paths`.
- Versão Android: 1.5.11 / versionCode 36.
- A validação final depende de novo Build no Codemagic; o log anterior confirmou falha de Manifest merger, não de compilação Kotlin.


## v1.5.12 — dependência AndroidX Lifecycle

- Adicionada `androidx.lifecycle:lifecycle-livedata:2.9.4` ao módulo `features:browser`, necessária para resolver `LiveData` e `MutableLiveData` usados pela API ViewModel do AdblockAndroid.
- Mantida a correção de Manifest/FileProvider da versão 1.5.11.
- Versão Android: 1.5.12 / versionCode 37.
- A validação desta entrega cobre a estrutura e integridade do ZIP; a compilação Android completa deve ser confirmada no Codemagic.


## DEFF LINK (v1.5.14)

**Android compatibility (v1.5.16):** Android 10–15 (API 29–35), ARM64 (`arm64-v8a`) devices. 32-bit-only devices are not supported by this package.

The DEFF LINK screen integrates `dev.ffmpegkit-maintained:yt-dlp-android:2.0.2` to process supported public media URLs on-device. It offers single-file quality presets, progress/ETA callbacks, and publishes completed files into `Downloads/Deff Browser A/DEFF LINK` on Android 10+. The supported baseline for this release is Android 10 (API 29) and newer.

The embedded yt-dlp engine is not universal in the literal sense: website changes, unsupported extractors, authentication requirements, and platform restrictions can prevent a transfer. This integration does not import browser cookies or attempt to bypass DRM, paywalls, or access controls. The selected format presets intentionally prefer a single file and do not require FFmpeg to merge separate video/audio streams.

The dependency bundles a Python 3.13 runtime and supports `arm64-v8a` and `x86_64`; the app itself currently packages `arm64-v8a`. Its AAR adds approximately 60–80 MB before ABI splitting. See `THIRD-PARTY-NOTICES-YTDLP-ANDROID.txt` for notices.


## v1.5.15 — captura multimédia e proteção de navegação

- Reforçada a deteção dinâmica de recursos MP4, WebM, HLS (`.m3u8`), DASH (`.mpd`) e áudio, incluindo elementos multimédia inseridos ou alterados depois do carregamento inicial e atributos de carregamento diferido comuns.
- Mantida a utilização do gestor HLS existente para playlists VOD compatíveis; não foi criado um segundo gestor HLS.
- Manifestos DASH continuam encaminhados para o motor Ketch. A captura depende de manifestos e segmentos acessíveis; conteúdos protegidos por DRM/encriptação não são desbloqueados.
- A confirmação de redirecionamentos automáticos entre domínios continua implementada na decisão de navegação principal (`WebViewClient.shouldOverrideUrlLoading`), não dependendo de `shouldInterceptRequest`, que não observa necessariamente todos os saltos de uma cadeia de redirecionamentos.
- Pop-ups continuam bloqueados por predefinição e o Safe Browsing nativo do Android WebView permanece ativado.
- Versão Android: 1.5.15 / versionCode 40.
- Validação de compilação: pendente de execução num ambiente com Android SDK e acesso às dependências Gradle.
