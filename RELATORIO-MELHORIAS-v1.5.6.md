# Deff Browser A v1.5.6 — reforço de proteção e filtros

## Base e preservação
- Baseado no projeto `DeffBrowserA-v1.5.5-MEDIA-CAPTURE.zip`.
- O ZIP de origem não foi alterado.
- Preservados `ResumableTransferManager`, `ParallelRangeDownloader` e `Aria2TorrentEngine`.
- Mantidos Chromium/WebView, Java 17, Gradle 9.6.0, AGP 9.4.1 e ABI `arm64-v8a`.
- Versão Android: `1.5.6`, versionCode `31`.

## Implementado nesta revisão
- Novo `AdblockFilterEngine` com subconjunto de regras de rede ABP:
  - âncoras `||`, `|` e separadores `^`;
  - curingas `*`;
  - exceções `@@`;
  - opções de tipo: `script`, `image`, `stylesheet`, `media`, `font`, `xmlhttprequest`, `document` e `subdocument`;
  - `third-party` / `~third-party`;
  - `domain=` com domínios incluídos e excluídos;
  - regras regex delimitadas por `/.../`.
- Opções desconhecidas são ignoradas para reduzir falsos positivos.
- Classificação aproximada do tipo de recurso a partir dos cabeçalhos WebView `Sec-Fetch-Dest` e `Accept`.
- Integração do motor no bloqueio de navegação e em `shouldInterceptRequest`.
- Exceções ABP podem sobrepor regras de bloqueio, inclusive regras de domínio predefinidas.
- Ecrã Centro de proteção permite adicionar e remover regras personalizadas, guardadas localmente.
- Regras são compiladas uma vez ao atualizar a configuração, em vez de recompiladas a cada pedido.

## Limites e funcionalidades ainda não integradas
- Não foi incorporado o binário/lib nativa `AdblockAndroid`: a integração JNI, artefactos ARM64 e obrigações LGPL exigem validação própria.
- O subconjunto ABP não implementa filtros cosméticos CSS, scriptlets, `badfilter`, opções de redirecionamento, CSP ou todas as extensões específicas das listas EasyList/AdGuard.
- `domain=` usa uma aproximação por sufixo de hostname; não implementa a Public Suffix List completa.
- Media3 não foi adicionado como dependência. A reprodução/download DASH exige integração e ciclo de vida próprios; o Deff continua a identificar manifestos DASH, mas não os transfere.
- Ketch/Downpour não foram adicionados porque duplicariam a fila persistente e a retoma existentes.
- Não há bypass de DRM, autenticação, paywall ou controlos de acesso.
- Não foi adicionada transferência de `blob:` nem leitura de corpos de resposta.

## Validação
- Compilação isolada com `kotlinc` dos motores Kotlin puros: aprovada.
- Asserções executadas para regra de domínio e subdomínios, exceções, opções por tipo de recurso, `third-party`, `domain=` com exclusão, cabeçalhos WebView e rejeição de opções desconhecidas.
- Gradle/JUnit não executado: o wrapper tentou obter Gradle 9.6.0 e falhou com `UnknownHostException: services.gradle.org`.
- Compilação Android completa e testes em dispositivo ainda pendentes.
- Não declarar o APK como compilado até o Codemagic confirmar o build.

## Recomendação para o próximo teste
1. Executar `clean testDebugUnitTest assembleDebug` no DEFF BUILDER/Codemagic.
2. Confirmar que pedidos de anúncios conhecidos são bloqueados e que exceções personalizadas funcionam.
3. Verificar sites que usam CDNs partilhadas, para evitar bloqueio excessivo.
4. Testar navegação, downloads HTTP, HLS VOD e a deteção multimédia da versão 1.5.5.
5. Confirmar que o APK final contém apenas `arm64-v8a`.
