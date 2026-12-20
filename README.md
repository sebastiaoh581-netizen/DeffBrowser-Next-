# Deff Browser 2.1.0

Navegador Android nativo em Kotlin e WebView, evoluído a partir da base 2.0.1.

## Funcionalidades

- Interface escura, pesquisa/endereço, barra superior ou inferior e indicador de carregamento.
- Página inicial, atalhos, separadores, histórico persistente e favoritos.
- Captura de multimédia detetável pela página, com filtros e pré-visualização.
- Transferências HTTP/HTTPS geridas pela aplicação, com progresso, cancelamento, pausa e retoma por HTTP Range quando o servidor suporta intervalos.
- Persistência dos registos e dos ficheiros parciais; após reiniciar a aplicação, tarefas interrompidas são recuperadas em pausa.
- Se o servidor não aceitar Range, a retoma reinicia o ficheiro desde o início em vez de anexar dados incorretos.
- Captura HLS VOD não encriptado: seleciona a variante de maior largura de banda numa playlist master simples, descarrega segmentos e concatena TS ou fMP4 com segmento de inicialização.
- Proteções contra pop-ups, filtro de domínios publicitários/rastreadores e domínios personalizados.
- Desativação de JavaScript por domínio, ajuste de texto, modo de leitura, tradução, pesquisa de imagens e pesquisa por voz.

## Limitações importantes

- A pausa/retoma aplica-se às transferências HTTP/HTTPS geridas pelo gestor interno. A retoma depende de o servidor suportar `Range` e confirmar `206 Partial Content`/`Content-Range`; caso contrário, o download reinicia do início.
- A captura HLS aceita VOD não encriptado e segmentos TS ou fMP4 simples. Não processa DRM, chaves de encriptação, live, byte ranges, descontinuidades, nem faixas de áudio/vídeo separadas. Esses casos são recusados, sem tentativa de contornar proteções.
- A captura HLS ainda é executada como operação própria e não tem pausa/retoma por segmento no gestor de transferências.
- A captura de multimédia depende de URLs expostos pela página/WebView; não garante acesso a `blob:`, DRM ou conteúdo que o site não disponibiliza.
- O modo de leitura é uma extração simplificada. A tradução e pesquisa de imagens dependem de serviços externos.
- O bloqueio JavaScript por domínio pode impedir o funcionamento de sites. O filtro publicitário não é universal.
- Não existe isolamento completo de perfis/cookies para navegação privada; por isso, não é anunciado um modo privado isolado.

## Ambiente de compilação

- Android Gradle Plugin 8.7.3
- Kotlin 2.0.21
- Gradle 8.9
- Java 17, compileSdk 35, minSdk 23, targetSdk 35
- AndroidX Core 1.15.0 (FileProvider para abrir ficheiros guardados)
- applicationId: `com.deff.browser`

Compilar com `./gradlew assembleDebug` num ambiente com Android SDK 35 e acesso aos repositórios Maven/Google.


## Deff Browser 2.1.2 — HLS no gestor

A captura HLS VOD suportada usa agora o mesmo gestor persistente das transferências normais, com pausa, retoma por segmento (HTTP Range), cancelamento, recuperação e junção ordenada. Consulte `RELATORIO-HLS-2.1.2.md` para formatos suportados, limitações e validação. A compilação Android e os testes em dispositivo ainda têm de ser executados.
