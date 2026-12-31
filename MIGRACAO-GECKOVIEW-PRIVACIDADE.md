# GeckoView — migração do motor e modo privado

## Arquitetura integrada

- O motor de todos os separadores normais é `GeckoView`.
- Cada separador é representado por um `GeckoBrowserTab`, com uma `GeckoView` e uma `GeckoSession` próprias.
- A aplicação mantém um único `GeckoRuntime` durante a vida do processo; não cria um runtime por Activity.
- Os separadores em segundo plano são marcados como inativos; ao trocar de separador, a sessão visível recebe foco. Quando o utilizador abre a página inicial ou um painel nativo, as sessões web também ficam inativas.
- Novas janelas web são recusadas quando a proteção de pop-ups está ativa; quando desativada, são criadas como novos separadores Gecko.
- Não existe `android.webkit.WebView` como motor de navegação no código Kotlin.

## WebExtension integrada

A extensão local `app/src/main/assets/deff_extension/` faz a ponte entre GeckoView e a aplicação:

- Bloqueio de pedidos a uma lista local de domínios publicitários/rastreadores e domínios personalizados.
- Deteção de URLs de áudio, vídeo, imagens, playlists HLS e manifestos DASH disponibilizados pela página.
- Modo de leitura baseado no texto visível do documento.
- Aplicação do zoom de leitura.

A captura identifica recursos expostos pela página; não contorna DRM, autenticação, paywalls ou controlos de acesso. HLS/DASH são identificados, mas nem todos os fluxos são descarregáveis ou reproduzíveis; o gestor HLS legado aceita apenas os formatos VOD que valida.

## Sessões privadas

A atividade privada partilha o `GeckoRuntime` único do processo, mas cria uma `GeckoSession` com `usePrivateMode(true)` e `useTrackingProtection(true)`. O contexto privado não é o contexto persistente das sessões normais e a aplicação não grava essa navegação no histórico. Ao fechar a atividade, apenas a sessão privada é encerrada; o runtime permanece disponível para as restantes sessões. A navegação privada não oculta a atividade perante os sites visitados, a rede ou o fornecedor de Internet.

## Transferências

A fila existente continua a suportar progresso, pausa, retoma por `Range` quando o servidor confirma corretamente o intervalo, e cancelamento. As transferências comuns e HLS são efetuadas pelo gestor HTTP da aplicação; não reutilizam cookies da sessão Gecko. Por isso, recursos que dependam de sessão autenticada podem falhar e não se tenta contornar essa autenticação.

## Compilação e testes

A dependência GeckoView `162.0.20261214154921` e o repositório Maven oficial da Mozilla estão configurados. Este pacote foi revisto estaticamente e o ZIP é verificado, mas a compilação Android e os testes no dispositivo ainda têm de ser executados num ambiente com Android SDK e acesso à rede para descarregar GeckoView e Gradle.
