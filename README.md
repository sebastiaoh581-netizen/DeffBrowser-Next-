# Deff Browser — reconstrução limpa 1.2.0

Projeto Android nativo em Kotlin + WebView, com estrutura Gradle limpa e pacote `com.deff.browser`.

## Esta primeira etapa inclui
- Página inicial redesenhada em azul-marinho e ciano.
- Campo de pesquisa/endereço e atalhos rápidos.
- Barra do navegador com recarregar e menu.
- Navegação WebView, voltar/avançar e regresso à página inicial.
- Tema nativo escuro e layout responsivo por densidade.
- Base Android organizada sem cópias soltas de `MainActivity.kt`.

## Ainda não incluído nesta etapa
Separadores múltiplos, histórico persistente, favoritos persistentes, gestor completo de transferências e Media Capture. Serão adicionados em etapas próprias, depois de validar esta base.

## Compilação
Codemagic workflow: `deff-browser-android`, comando `./gradlew assembleDebug`, Java 17.

Package: `com.deff.browser`
Version: `1.2.0` (`versionCode 3`)
Min SDK: 23; Compile SDK: 35.

O projeto antigo não foi apagado. Testar esta base separadamente antes de substituir o repositório principal.
