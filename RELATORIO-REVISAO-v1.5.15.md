# Relatório de revisão — Deff Browser A v1.5.15

Data: 2026-12-31
Base: `DeffBrowserA-v1.5.14-TRANSFER-UNIFICATION-PARTIAL-2026-12-31.zip`

## Alterações aplicadas

1. Atualizada a versão Android para `1.5.15` (`versionCode 40`) e sincronizado o texto da versão no ecrã Sobre e no workflow Codemagic.
2. Reforçado o observador de multimédia para voltar a verificar elementos `video`, `audio` e `source` dinâmicos, atributos de carregamento diferido comuns e eventos adicionais de carregamento/reprodução.
3. Mantida a deteção por URL, MIME, DOM, Resource Timing, Fetch e XMLHttpRequest. O observador apenas regista URLs e metadados; não lê corpos de resposta nem tenta resolver URLs `blob:`, DRM ou streams protegidos.
4. Mantido o encaminhamento HLS para `enqueueHlsDownload` e o gestor persistente existente. Não foi introduzido um motor HLS paralelo.
5. Mantido o encaminhamento DASH para Ketch e acrescentada uma mensagem explícita de limitação: a captura depende de segmentos acessíveis e não desbloqueia DRM/encriptação.
6. Mantida a confirmação de redirecionamentos automáticos entre hosts na navegação principal através de `WebViewClient.shouldOverrideUrlLoading`. `shouldInterceptRequest` continua destinado à filtragem de recursos e não é tratado como observador completo de cadeias de redirecionamento.
7. Confirmado por inspeção que pop-ups permanecem bloqueados por predefinição (`javaScriptCanOpenWindowsAutomatically=false`, `setSupportMultipleWindows(false)`) e Safe Browsing nativo permanece ativo (`safeBrowsingEnabled=true`).
8. Acrescentados testes unitários ao router para MP4/WebM, áudio e MIME types HLS/DASH sem extensão no URL.

## Limitações funcionais

- A deteção de recursos depende dos sinais expostos pelo DOM, Resource Timing, Fetch/XHR e URLs/MIME observáveis pelo WebView. Nem todos os players ou CDNs expõem URLs diretas.
- URLs `blob:`/MediaSource, streams protegidos, DRM, autenticação não disponível à transferência e conteúdo que só exista em memória não são convertidos em ficheiros capturáveis.
- HLS existente suporta apenas o subconjunto validado pelo gestor: VOD finito, segmentos/formats reconhecidos e sem encriptação, BYTERANGE ou descontinuidades; áudio HLS separado ainda não é suportado.
- DASH pode falhar quando o manifesto/segmentos exigem mecanismos não suportados, autenticação especial ou proteção. A deteção do `.mpd` não garante que o conteúdo seja transferível.
- A confirmação de redirecionamento é feita na navegação principal. `shouldInterceptRequest` não é uma fonte completa para todos os saltos de redirecionamento, conforme a própria semântica do WebView.

## Validação

- O ZIP de origem foi extraído para uma cópia de trabalho; o ficheiro original não foi alterado.
- A integridade do ZIP de origem passou (`testzip` sem erro).
- A compilação Android e os testes Gradle ainda precisam de execução no Codemagic com Android SDK e dependências disponíveis. Não declarar APK produzido até o Codemagic concluir `testDebugUnitTest`, `assembleDebug` e `bundleRelease`.
