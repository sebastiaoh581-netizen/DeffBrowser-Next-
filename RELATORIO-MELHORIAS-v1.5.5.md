# Deff Browser A — trabalho de integração v1.5.5 (candidato)

## Base
- Baseado no ZIP recebido `DeffBrowserA-v1.5.4-MEDIA-PROTECTION.zip`.
- A versão 1.5.4 original foi preservada fora desta árvore de trabalho.
- Os módulos existentes `ResumableTransferManager`, `ParallelRangeDownloader` e `Aria2TorrentEngine` não foram substituídos.
- ABI continua restrita a `arm64-v8a`.

## Alterações implementadas
- Observador multimédia Chromium ampliado para observar elementos `video`, `audio` e `source`, alterações dinâmicas de `src`/`srcset`, Resource Timing e PerformanceObserver.
- Instrumentação leve de `fetch` e `XMLHttpRequest` para ler apenas URL e cabeçalho `Content-Type` das respostas; não lê corpos de resposta.
- Captura de streams sem extensão quando o MIME identifica vídeo, áudio, HLS ou DASH.
- MIME type é guardado com cada item capturado e reutilizado ao iniciar uma transferência, para que URLs sem extensão sejam encaminhados corretamente.
- Formato apresentado inferido do MIME quando o URL não fornece extensão.
- Testes unitários adicionais para classificação MIME e formato.
- Versão candidata: 1.5.5 / versionCode 30.

## Limites intencionais
- Apenas recursos HTTP(S) normais.
- Não resolve `blob:` nem tenta obter conteúdo de streams protegidos.
- Não contorna DRM, paywalls, autenticação ou controlos de acesso.
- DASH continua identificado; esta alteração não implementa um downloader DASH.
- O bloqueador mantém o comportamento host-based existente; integração de um motor ABP completo ficou para uma fase separada porque exige avaliação de dependências nativas, compatibilidade ARM64 e licença LGPL-2.1 do AdblockAndroid.

## Referências open-source analisadas
- mrowser (MIT; listas de bloqueio incluídas GPL-3.0): referência de arquitetura de deteção WebView/Media3, sem copiar código.
- AdblockAndroid (LGPL-2.1): candidato para fase futura de bloqueio avançado; requer auditoria de integração C++/JNI e avisos de licença.
- Ketch (Apache-2.0): referência para fila e retoma; não integrado porque o Deff já possui gestores persistentes próprios.

## Validação executada
- `node --check` do observador JavaScript: aprovado.
- Teste de execução JavaScript em ambiente simulado: 4 asserções aprovadas (HLS detetado, vídeo identificado por MIME sem extensão, URL `blob:` excluído, recurso CSS ignorado).
- Compilação isolada com `kotlinc` dos motores Kotlin puros (`MediaClassifier`, `MediaCaptureEngineRouter`, `MediaCaptureCoordinator`, `HostBlocker`): aprovada.
- Teste Kotlin isolado: 7 asserções aprovadas para MIME sem extensão, classificação, formatos HLS/DASH e encaminhamento do router.
- Gradle/JUnit não executado: o wrapper tentou obter Gradle 9.6.0 e falhou com `UnknownHostException: services.gradle.org`.
- A compilação completa Android, incluindo `MainActivity` e `BrowserTab` com Android SDK, ainda não foi validada. Não declarar build Android concluído até receber log real do Codemagic.

## Referências GitHub e decisão de integração
- `m-salehi-v/mrowser` (MIT; listas incluídas GPL-3.0): referência arquitetural para deteção de manifestos e reprodução Media3. Não foi copiado código do projeto.
- `Edsuns/AdblockAndroid` (LGPL-2.1): candidato para motor ABP/EasyList numa próxima etapa. Não foi importado nesta versão porque exige validar artefactos C++/JNI, empacotamento ARM64, compatibilidade AGP/Gradle e obrigações LGPL.
- `khushpanchal/Ketch` (Apache-2.0): referência de fila WorkManager; não integrado para evitar duplicar o gestor persistente já existente no Deff.
- Links: https://github.com/m-salehi-v/mrowser ; https://github.com/Edsuns/AdblockAndroid ; https://github.com/khushpanchal/Ketch
