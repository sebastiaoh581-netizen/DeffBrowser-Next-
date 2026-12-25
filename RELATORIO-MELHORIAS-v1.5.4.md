# Deff Browser A — melhorias v1.5.4

## Captura multimédia
- O observador Chromium agora acompanha elementos `video`, `audio` e `source`, incluindo eventos `loadedmetadata`, `play`, `playing` e `durationchange`.
- A observação DOM continua ativa para recursos adicionados dinamicamente.
- `PerformanceObserver` e Resource Timing identificam recursos de media e URLs com extensões multimédia conhecidas, incluindo HLS/DASH manifests e segmentos comuns.
- Deduplicação de URLs e limite de 500 entradas por documento reduzem ruído e memória.
- Router e classificador reconhecem MIME types (`video/*`, `audio/*`, `image/*`, HLS e DASH) mesmo quando o URL não contém extensão.
- O motor DASH continua apenas identificado; não foi adicionado um downloader DASH nesta versão.
- URLs `blob:` e streams protegidos não são resolvidos nem contornados. DRM, paywalls e controlos de acesso permanecem respeitados.

## Bloqueio
- `HostBlocker` aceita regras de domínio host-only nos formatos simples existentes e formas comuns `*.dominio`, `.dominio` e `||dominio^`.
- Regras com caminhos, curingas arbitrários ou sufixos parciais são rejeitadas para evitar bloqueios excessivos.
- Não foram descarregadas novas listas externas de publicidade/rastreio; o comportamento continua dependente das listas configuradas pela aplicação.

## Versão e validação
- versionName: 1.5.4
- versionCode: 29
- ABI mantida: arm64-v8a
- Verificação Kotlin isolada (HostBlocker e engines media): passou com kotlinc local.
- Sintaxe JavaScript do observador: passou com `node --check`.
- Testes Gradle/JUnit não executados: o ambiente não conseguiu resolver `services.gradle.org` para descarregar Gradle 9.6.0 (UnknownHostException).
- Build Android completo ainda não foi executado. Esta entrega é código-fonte preparado para validação no DEFF BUILDER APK, não um APK compilado.
