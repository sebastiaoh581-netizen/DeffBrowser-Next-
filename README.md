# Deff Browser A 1.0.0

Navegador Android nativo em Kotlin com motor **Mozilla GeckoView**. Todos os separadores normais utilizam uma `GeckoSession` própria; o modo privado utiliza uma sessão com `usePrivateMode(true)` no runtime único do processo.

## Funcionalidades

- Interface escura, pesquisa/endereço, barra superior ou inferior e indicador de carregamento.
- Página inicial, atalhos, separadores GeckoView, histórico persistente e favoritos.
- Navegação HTTP/HTTPS, voltar/avançar, recarregar e suporte a novas janelas conforme a definição de pop-ups.
- Proteção de navegação: redirecionamentos automáticos entre domínios pedem autorização; ligações explicitamente acionadas pelo utilizador continuam permitidas.
- Proteção anti-rastreio do GeckoView e extensão local para bloquear pedidos a domínios publicitários/rastreadores conhecidos e domínios personalizados. O filtro não é universal.
- Deteção de URLs de imagens, áudio, vídeo e manifestos HLS/DASH expostos pelo documento/rede, através de uma WebExtension local.
- Modo de leitura baseado no conteúdo textual da página e ajuste de zoom.
- Transferências HTTP/HTTPS com progresso, pausa, retoma por `Range` quando o servidor a confirma corretamente e cancelamento.
- Captura HLS VOD não encriptado e simples; os formatos não suportados são recusados.
- Modo privado GeckoView com `usePrivateMode(true)`, tracking protection e encerramento da sessão privada ao sair.

## Limitações importantes

- A deteção multimédia identifica URLs expostos pelo site; não torna acessíveis conteúdos `blob:` não resolvidos, conteúdo protegido por DRM, paywalls, autenticação ou controlos de acesso.
- HLS VOD só é transferido quando o manifesto e os segmentos passam as validações suportadas pelo gestor. DRM, chaves, live, byte ranges, descontinuidades e faixas separadas são recusados.
- Manifestos DASH (`.mpd`) são identificados, mas a transferência/reconstrução DASH ainda não está implementada.
- As transferências do gestor interno usam HTTP direto e não reutilizam cookies privados/de sessão Gecko. Recursos que dependam de autenticação podem falhar; o navegador não tenta contornar esses controlos.
- O bloqueio de anúncios atua sobre domínios conhecidos e listas locais; não garante remover todos os anúncios nem todos os mecanismos de rastreio.
- O modo privado usa `usePrivateMode(true)` e não grava histórico da sessão; ao fechar, a sessão é encerrada. Não oculta a atividade perante sites visitados, rede ou fornecedor de Internet.
- A tradução e a pesquisa de imagens dependem de serviços externos.

## Ambiente de compilação

- Android Gradle Plugin 9.2.1 (Kotlin integrado)
- Kotlin integrado pelo AGP 9.2.1, alinhado explicitamente ao KGP 2.4.21 para compatibilidade com os metadados da dependência GeckoView
- Gradle 9.4.1
- Java 17, compileSdk 37, minSdk 23, targetSdk 35
- AndroidX Core 1.15.0
- GeckoView `org.mozilla.geckoview:geckoview:162.0.20261214154921`
- Application ID: `com.deff.browsera`

O repositório Maven oficial da Mozilla está configurado em `settings.gradle`. Compilar com `./gradlew assembleDebug` num ambiente com Android SDK 37, Java 17 e acesso à rede para descarregar Gradle e as dependências. O `targetSdk` permanece em 35 intencionalmente: a atualização do SDK de compilação não ativa, por si só, novas mudanças de comportamento em execução.

## Integração GeckoView

A WebExtension local está em `app/src/main/assets/deff_extension/`. É utilizada para a comunicação nativa com os documentos, deteção multimédia, modo de leitura, zoom e filtro de pedidos. Ver `MIGRACAO-GECKOVIEW-PRIVACIDADE.md`.

## Compatibilidade Kotlin/GeckoView

O `build.gradle` de raiz declara `org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21` no `buildscript`, mantendo o Kotlin integrado do AGP 9.2.1 e alinhando o compilador com os metadados Kotlin 2.4.0 incluídos na dependência GeckoView 162. Não aplicar `org.jetbrains.kotlin.android` separadamente, pois o AGP 9 já fornece Kotlin integrado.

## Estado de validação

O ZIP é verificado e os ficheiros Kotlin/Gradle/Manifest foram revistos estaticamente. A compilação Android e os testes no dispositivo não foram executados neste ambiente por indisponibilidade do download do Gradle e ausência de Android SDK. Não se declara a APK como validada.


## Arquitetura modular
Consulte `ARQUITETURA-MODULAR-v1.1.md` para módulos, responsabilidades e limites atuais.
