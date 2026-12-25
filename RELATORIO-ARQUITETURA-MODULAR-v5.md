> **Nota de versão:** Este documento contém registos históricos anteriores à migração Chromium v1.3.0. Para o estado atual, consultar `README.md` e `RELATORIO-MIGRACAO-CHROMIUM-v1.3.0.md`.

# Relatório de alterações — Deff Browser A v1.1.0 / arquitetura modular v5

## Origem das correções
O log `build_debug_apk.log (3).txt` apresentou dois bloqueios:

1. `:app:checkDebugAarMetadata`: GeckoView `162.0.20261214154921` exige Android API 37 com SDK Extension 2, enquanto o projeto usava apenas API 37 base.
2. `:app:compileDebugKotlin`: falha interna do backend Kotlin durante a geração de `MainActivity.readHttpText()`, ao otimizar `apply` combinado com chamadas seguras, `takeIf` e `let`.

## Alterações aplicadas

- Definido `compileSdk 37` + `compileSdkMinor 2` no app e em todos os módulos Android, configurando API 37.2 (não SDK Extension 2).
- Reescritas `readHttpText()` e `copyHttpTo()` com configuração explícita de `HttpURLConnection`, sem a cadeia de lambdas inline que aparecia no stack trace.
- Extraído o runtime e o adaptador de tabs GeckoView para `:core:browser-engine`.
- Extraído o gestor de transferências para `:features:downloads`.
- Extraída a interface principal para `:features:browser`.
- Extraída a Activity privada e a criação da sessão privada para `:features:privacy`.
- Criados `:core:common` e `:core:storage`.
- Criados os motores `:engines:security`, `:engines:adblock` e `:engines:media`.
- Ligadas as novas fronteiras à aplicação: resolução de endereços, política de navegação privada, correspondência de domínios, classificação de mídia e preferências.
- Criados testes unitários focados para resolução de endereços, segurança, adblock e classificação de mídia.
- Preservados `applicationId`, `namespace`, `minSdk`, `targetSdk`, nome do app, manifesto base, recursos, assets e motor GeckoView.
- Mantido `allowBackup=false`.

## Correções adicionais após o log de 24/12/2026

O novo log confirmou que a configuração anterior estava incorreta: `compileSdkExtension 2` selecionava `android-37.0-ext2`, mas GeckoView exige API minor 37.2. Foi substituída por `compileSdkMinor 2` em todos os módulos e o Android Gradle Plugin foi atualizado para 9.4.1, o Gradle Wrapper para 9.6.0 e o Kotlin Gradle Plugin para 2.5.0, alinhando as versões segundo as matrizes oficiais de compatibilidade, versão mínima indicada para API 37.2.

O segundo erro era um import incorreto: `PrivateBrowsingActivity.kt` declara o pacote `com.deff.browsera`, igual ao de `MainActivity.kt`; por isso o import `com.deff.browsera.features.privacy.PrivateBrowsingActivity` não podia ser resolvido. O import redundante/incorreto foi removido. A dependência Gradle `implementation project(':features:privacy')` e a declaração no manifesto do módulo privado foram mantidas.

## Verificações executadas

- ZIP de origem extraído e estrutura reorganizada.
- Confirmada a existência dos 10 projetos Gradle: `:app`, `:features:browser`, `:features:privacy`, `:features:downloads`, `:core:common`, `:core:storage`, `:core:browser-engine`, `:engines:security`, `:engines:adblock` e `:engines:media`.
- Confirmado que as Activities estão declaradas nos manifestos dos respetivos módulos de funcionalidade.
- Confirmado que `compileSdkMinor 2` está configurado em todos os módulos Android.
- Compilados com `kotlinc` os quatro componentes Kotlin independentes do Android: `BrowserAddressResolver`, `NavigationSecurityPolicy`, `HostBlocker` e `MediaClassifier`.
- Após o novo log, verificação estática confirmou os 10 módulos, a configuração API 37.2 em todos, o alinhamento AGP/Gradle/KGP e a referência da Activity privada.
- Confirmado que a função HTTP corrigida já não contém `apply`, `takeIf` ou `let`.
- ZIP final testado quanto à integridade estrutural.

## O que não foi possível confirmar

A compilação Android completa das alterações mais recentes ainda não foi executada neste ambiente: o Gradle Wrapper 9.6.0 tentou descarregar `services.gradle.org`, mas a ligação falhou com `UnknownHostException`. Portanto, a configuração e os componentes Kotlin independentes foram verificados, mas a compilação Android completa ainda precisa de `clean assembleDebug` no Codemagic e de teste num dispositivo Android 12.

## Limite arquitetural declarado

A composição está separada em módulos Gradle por aplicação, funcionalidade, núcleo e motores. Os ecrãs internos do browser continuam coordenados pela `MainActivity` dentro de `:features:browser`; a separação de cada ecrã em submódulos próprios pode ser feita numa fase posterior, sem quebrar agora os fluxos existentes.


## Revisão 1.3.0 — migração Chromium

A partir da revisão 1.3.0, o motor de navegação deixa de ser GeckoView e passa a utilizar Android System WebView (Chromium). O módulo `core:browser-engine` contém `BrowserTab`, baseado em `android.webkit.WebView`. Foram removidas as dependências e os fontes GeckoView, bem como a extensão WebExtension específica. O modo privado é executado em processo separado e utiliza `WebView.setDataDirectorySuffix("deff_private")` em Android 9 ou superior.

O gestor de transferências mantém HTTP/HTTPS com retoma Range e agora limita a três tarefas concorrentes. Os downloads disparados pelo WebView encaminham User-Agent, Referer e cookies da sessão. O Explorador de ficheiros usa Storage Access Framework e FileProvider.

Ainda não implementados: BitTorrent/aria2 nativo, segmentação HTTP paralela por ficheiro, DASH e serviço foreground persistente. A compilação deve ser confirmada no Codemagic; o ambiente desta revisão não conseguiu descarregar Gradle por falha DNS.
