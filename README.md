# Deff Browser A 1.2.0

Navegador Android nativo em Kotlin com motor **Mozilla GeckoView**. Todos os separadores normais utilizam uma `GeckoSession` própria; o modo privado utiliza uma sessão com `usePrivateMode(true)` no runtime único do processo.

## Funcionalidades

- Interface escura de navegador, pesquisa/endereço, barra superior ou inferior, controlos inferiores de voltar/avançar/início/separadores e indicador de carregamento.
- Página inicial, atalhos, separadores GeckoView, histórico persistente e favoritos.
- Navegação HTTP/HTTPS, voltar/avançar, recarregar e suporte a novas janelas conforme a definição de pop-ups.
- Proteção de navegação: redirecionamentos automáticos entre domínios pedem autorização; ligações explicitamente acionadas pelo utilizador continuam permitidas.
- Proteção anti-rastreio do GeckoView e extensão local para bloquear pedidos a domínios publicitários/rastreadores conhecidos e domínios personalizados. O filtro não é universal. O limite de separadores simultâneos é seis para reduzir pressão de memória em dispositivos modestos.
- Deteção de URLs de imagens, áudio, vídeo e manifestos HLS/DASH expostos pelo documento/rede, através de uma WebExtension local.
- Gestor de capturas com encaminhamento por tipo: transferência direta, HLS VOD e identificação de DASH.
- Análise automática de multimédia opcional, desativada por padrão para reduzir atividade em segundo plano; análise manual continua disponível.
- Atualizações da lista de capturas agrupadas para evitar reconstruções repetidas da interface.
- Modo de leitura baseado no conteúdo textual da página e ajuste de zoom.
- Transferências HTTP/HTTPS com progresso, pausa, retoma por `Range` quando o servidor a confirma corretamente e cancelamento.
- Captura HLS VOD não encriptado e simples; os formatos não suportados são recusados.
- Modo privado GeckoView com `usePrivateMode(true)`, tracking protection e encerramento da sessão privada ao sair.
- Menu de acesso rápido simplificado; ferramentas, histórico, favoritos, transferências, capturas e segurança centralizados em Definições.

## Limitações importantes

- A deteção multimédia identifica URLs expostos pelo site; não torna acessíveis conteúdos `blob:` não resolvidos, conteúdo protegido por DRM, paywalls, autenticação ou controlos de acesso.
- HLS VOD só é transferido quando o manifesto e os segmentos passam as validações suportadas pelo gestor. DRM, chaves, live, byte ranges, descontinuidades e faixas separadas são recusados.
- Manifestos DASH (`.mpd`) são identificados, mas a transferência/reconstrução DASH ainda não está implementada.
- As transferências do gestor interno usam HTTP direto e não reutilizam cookies privados/de sessão Gecko. Recursos que dependam de autenticação podem falhar; o navegador não tenta contornar esses controlos.
- O bloqueio de anúncios atua sobre domínios conhecidos e listas locais; não garante remover todos os anúncios nem todos os mecanismos de rastreio.
- O modo privado usa `usePrivateMode(true)` e não grava histórico da sessão; ao fechar, a sessão é encerrada. Não oculta a atividade perante sites visitados, rede ou fornecedor de Internet.
- A tradução e a pesquisa de imagens dependem de serviços externos.

## Ambiente de compilação

- Android Gradle Plugin 9.4.1 (Kotlin integrado)
- Kotlin Gradle Plugin 2.5.0, alinhado à faixa de compatibilidade do AGP 9.4.1
- Gradle Wrapper 9.6.0
- Java 17, compileSdk 37.2 (API minor 2), minSdk 26 (Android 8.0+), targetSdk 35
- AndroidX Core 1.15.0
- GeckoView `org.mozilla.geckoview:geckoview:162.0.20261214154921`
- Application ID: `com.deff.browsera`
- Em compilações apenas de APK, são gerados APKs separados por ABI (`arm64-v8a` e `armeabi-v7a`), sem APK universal.
- Quando o comando inclui `bundleRelease`, a divisão ABI dos APKs é desativada para evitar conflito do AGP; o AAB faz a entrega otimizada por dispositivo.
- Release: R8/minificação e redução de recursos ativados. A dimensão final depende das bibliotecas nativas e deve ser medida no artefacto gerado.

O repositório Maven oficial da Mozilla está configurado em `settings.gradle`. Compilar com `./gradlew assembleDebug` num ambiente com Android SDK API 37.2, Java 17 e acesso à rede para descarregar Gradle e as dependências. O `targetSdk` permanece em 35 intencionalmente: a atualização do SDK de compilação não ativa, por si só, novas mudanças de comportamento em execução.

## Integração GeckoView

A WebExtension local está em `app/src/main/assets/deff_extension/`. É utilizada para a comunicação nativa com os documentos, deteção multimédia, modo de leitura, zoom e filtro de pedidos. Ver `MIGRACAO-GECKOVIEW-PRIVACIDADE.md`.

## Compatibilidade Kotlin/GeckoView

O `build.gradle` de raiz declara `org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0` no `buildscript`. O conjunto AGP 9.4.1 + Gradle 9.6.0 + KGP 2.5.0 suporta a configuração API 37.2 exigida pelo GeckoView 162. Não aplicar `org.jetbrains.kotlin.android` separadamente, pois o AGP 9 já fornece Kotlin integrado.

## Auditoria de código v6

Consulte `RELATORIO-AUDITORIA-CODIGOS-v6.md` para a revisão de todos os módulos, correção da retoma HTTP 206, testes estáticos e limitações ainda por validar.

## Estado de validação

O ZIP é verificado e os ficheiros Kotlin/Gradle/Manifest foram revistos estaticamente. As alterações desta versão ainda precisam de compilação no Codemagic e teste no dispositivo. A meta de distribuição é manter cada APK por ABI abaixo de 100 MB, mas isso só pode ser confirmado medindo os artefactos reais.


## Arquitetura modular
Consulte `ARQUITETURA-MODULAR-v1.1.md` para módulos, responsabilidades e limites atuais.


## Interface Figma

O protótipo editável de navegação, Definições e Centro de capturas está em:
https://www.figma.com/design/7IOv0oXfMnu9T9DwtsJvy0

O protótipo é referência visual; a interface nativa Kotlin continua a ser implementada no projeto Android.
