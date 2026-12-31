# Deff Browser A — Migração Chromium e revisão funcional v1.3.0

Data: 24-12-2026
Base: `DeffBrowserA-Auditoria-Correcoes-ARM64-v1.2.3.zip`

## Alterações implementadas

### Motor de navegação
- Substituído o wrapper GeckoView por `BrowserTab`, baseado em `android.webkit.WebView`.
- Removidos `GeckoBrowserTab`, `DeffGeckoRuntime`, `GeckoView`, `GeckoSession`, WebExtension e a dependência Maven Mozilla.
- Removida a pasta de assets da extensão Gecko.
- O Android System WebView/Chromium instalado no dispositivo fornece o motor; o APK não incorpora um Chromium independente.
- Cada separador normal mantém a sua própria instância WebView.
- Pop-ups e janelas WebView múltiplas são recusados.
- Navegações não HTTP(S) são encaminhadas para aplicações externas apenas para esquemas explicitamente permitidos.
- Mixed content é bloqueado, acesso a ficheiros locais via WebView é desativado e Safe Browsing é ativado.
- Filtros de host são aplicados a pedidos de recursos via `shouldInterceptRequest`.
- Modo de leitura e captura de recursos multimédia migrados para `evaluateJavascript`/console callback; não existe uma ponte JavaScript nativa exposta a páginas.

### Modo privado
- Migrado para Android WebView.
- Activity executada no processo `:private`.
- Em Android 9+, define o diretório WebView `deff_private` antes da primeira instância, limpa cache/histórico e remove cookies ao encerrar.
- A separação de dados WebView por suffix não está disponível em Android 8/8.1; a implementação destina-se a Android 9+ para isolamento de perfil.

### Downloads
- Mantido o gestor Kotlin HTTP/HTTPS já existente, com Range/retoma e suporte atual a HLS VOD simples não encriptado.
- Limitada a concorrência a três workers fixos, com fila de tarefas, evitando criar uma thread por download.
- Adicionado serviço foreground `dataSync` com notificação e wake lock limitado a seis horas enquanto existirem tarefas em fila/execução; a fila é partilhada no processo via provider singleton.
- Downloads iniciados pelo WebView encaminham User-Agent, Referer e cookies obtidos do CookieManager.
- O limite de três refere-se a tarefas simultâneas, não a três/quatro segmentos paralelos dentro de um mesmo ficheiro.

### Explorador de ficheiros
- Novo ecrã nativo do Deff.
- Lista até 250 ficheiros no diretório de downloads privado da aplicação.
- Abre ficheiros com FileProvider e MIME type.
- Permite abrir o seletor de documentos e o seletor de pastas do Android (Storage Access Framework), sem pedir permissões amplas de armazenamento.

### Interface e temas
- Página inicial simplificada, com pesquisa, atalhos e ações rápidas para Downloads, Ficheiros, Separadores e Capturas.
- Removidos contornos decorativos do campo de pesquisa e dos atalhos da página inicial.
- Temas Escuro, Preto AMOLED, Azul e Claro, guardados nas preferências.

### ARM64
- Mantido `ndk.abiFilters 'arm64-v8a'`.
- Não são incluídas arquiteturas ARMv7, x86 ou x86_64.

## Não implementado nesta versão — não anunciar como funcional
- aria2 nativo.
- BitTorrent, magnet links e ficheiros `.torrent`.
- Segmentação HTTP paralela por ficheiro (o gestor atual continua a transferir um ficheiro numa ligação, com retoma Range).
- Motor DASH e reconstrução de segmentos DASH.
- Recuperação automática de uma transferência interrompida após morte do processo ainda não está garantida. O serviço foreground reduz a probabilidade de o Android encerrar o processo durante transferências, mas não é garantia absoluta.
- Integração yt-dlp/FFmpeg.

A integração aria2/Torrent exige compilar e validar bibliotecas nativas ARM64, gerir licenças (aria2 GPL-2.0-or-later), testar JNI/RPC e preparar a distribuição do código-fonte correspondente. Não foi criada uma interface falsa que anuncie Torrent sem motor funcional.

## Verificações executadas
- ZIP de entrada v1.2.3: integridade verificada antes da edição.
- Todos os XML do projeto: parse XML bem-sucedido (6 ficheiros).
- Pesquisa nos fontes Gradle/Kotlin/XML/manifest: nenhuma referência ativa a GeckoView, GeckoSession, GeckoRuntime, `org.mozilla.geckoview` ou GeckoBrowserTab.
- `ndk.abiFilters` continua exclusivamente ARM64.
- Verificação de sintaxe Kotlin preliminar sem Android SDK: não foram detetados erros de parsing; os diagnósticos de resolução de símbolos resultam da ausência de `android.jar` e dependências Android no ambiente.

## Compilação e testes pendentes
Foi tentado `./gradlew :app:assembleDebug --no-daemon --stacktrace`. O Wrapper tentou descarregar Gradle 9.6.0, mas a resolução DNS de `services.gradle.org` falhou (`UnknownHostException`). O ambiente não contém Android SDK/`android.jar`.

Portanto, esta revisão não está build-verified. É obrigatório executar Codemagic com Android SDK/NDK disponíveis e verificar APK Debug, AAB Release, testes, tamanho e instalação num dispositivo ARM64 Android 12 antes de distribuir.

## Notas de compatibilidade
- Android System WebView ou Chrome deve estar instalado e atualizado no dispositivo.
- O comportamento de reprodução multimédia, upload de ficheiros, permissões de câmara/microfone, DRM e alguns sites deve ser validado no dispositivo.
- O modo privado isolado é garantido pelo suffix em Android 9+; Android 8/8.1 requer solução separada ou desativação do modo privado nesses sistemas.
