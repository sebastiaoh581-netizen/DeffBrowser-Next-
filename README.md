# Deff Browser 2.0.1

Navegador Android nativo em Kotlin e WebView. Esta versão amplia a base 2.0.0 existente; não é uma reescrita do projeto.

## Funcionalidades incluídas

- Interface escura, pesquisa/endereço, barra superior ou inferior e indicador de carregamento.
- Página inicial com oito atalhos e páginas recentes.
- Até 12 separadores, com grelha de separadores.
- Histórico persistente com datas para novas visitas e limpeza de parâmetros comuns de rastreio.
- Favoritos com remoção individual.
- Centro de capturas com filtros para imagens, vídeos e áudio, pré-visualização abrindo o conteúdo no separador atual e transferência.
- Transferências com percentagem, quantidade transferida, velocidade estimada, tempo restante estimado, cancelar e repetir quando o endereço de origem está disponível.
- Pesquisa por voz através do serviço de reconhecimento de voz disponível no Android.
- Pesquisa de imagens através da pesquisa Google Imagens.
- Modo de leitura simplificado baseado no texto principal da página.
- Tradução de páginas através do Google Tradutor.
- Reprodução de vídeo em ecrã inteiro no WebView.
- Proteção contra pop-ups, lista de domínios publicitários/rastreadores e lista personalizada de domínios.
- Desativação de JavaScript por domínio escolhido pelo utilizador.
- Ajuste do tamanho do texto das páginas.

## Limitações conhecidas

- A API Android `DownloadManager` não permite implementar pausa e retoma fiáveis nesta aplicação. Existem ações de cancelar e repetir, mas não botões falsos de pausa/retoma.
- A captura de multimédia deteta URLs que a página disponibiliza ao DOM ou à lista de recursos. Não consegue garantir captura de fluxos DRM, segmentos protegidos, URLs `blob:` ou conteúdo que o site não expõe.
- O modo de leitura é uma extração simplificada; páginas muito dinâmicas podem não fornecer o artigo correto.
- A tradução e a pesquisa de imagens dependem dos serviços externos e de ligação à Internet.
- A pesquisa por voz depende de um serviço de reconhecimento instalado/disponível no dispositivo.
- O bloqueio de JavaScript por domínio desativa o JavaScript da página inteira e pode impedir o funcionamento de alguns sites.
- Navegação privada com isolamento real de cookies/perfis ainda não está incluída. Não é apresentada como modo privado para evitar prometer uma proteção que o WebView padrão não garante.
- O filtro publicitário usa uma lista de domínios conhecidos; não é um bloqueador universal.

## Compilação

- Android Gradle Plugin: 8.7.3
- Kotlin: 2.0.21
- Gradle: 8.9
- Java: 17
- compileSdk: 35
- minSdk: 23
- targetSdk: 35
- applicationId: `com.deff.browser`

Comando de compilação: `./gradlew assembleDebug`

A compilação Android precisa de ser executada num ambiente com Android SDK 35 e Gradle configurados. O ZIP inclui os ficheiros de projeto e o código-fonte, mas preserva os ficheiros locais do Gradle Wrapper que já existem no repositório.
