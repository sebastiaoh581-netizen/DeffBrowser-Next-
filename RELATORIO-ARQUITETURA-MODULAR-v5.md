# Relatório de alterações — Deff Browser A v1.1.0 / arquitetura modular v5

## Origem das correções
O log `build_debug_apk.log (3).txt` apresentou dois bloqueios:

1. `:app:checkDebugAarMetadata`: GeckoView `162.0.20261214154921` exige Android API 37 com SDK Extension 2, enquanto o projeto usava apenas API 37 base.
2. `:app:compileDebugKotlin`: falha interna do backend Kotlin durante a geração de `MainActivity.readHttpText()`, ao otimizar `apply` combinado com chamadas seguras, `takeIf` e `let`.

## Alterações aplicadas

- Definido `compileSdk 37` + `compileSdkExtension 2` no app e em todos os módulos Android.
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

## Verificações executadas

- ZIP de origem extraído e estrutura reorganizada.
- Confirmada a existência dos 10 projetos Gradle: `:app`, `:features:browser`, `:features:privacy`, `:features:downloads`, `:core:common`, `:core:storage`, `:core:browser-engine`, `:engines:security`, `:engines:adblock` e `:engines:media`.
- Confirmado que as Activities estão declaradas nos manifestos dos respetivos módulos de funcionalidade.
- Confirmado que `compileSdkExtension 2` está configurado em todos os módulos Android.
- Compilados com `kotlinc` os quatro componentes Kotlin independentes do Android: `BrowserAddressResolver`, `NavigationSecurityPolicy`, `HostBlocker` e `MediaClassifier`.
- Confirmado que a função HTTP corrigida já não contém `apply`, `takeIf` ou `let`.
- ZIP final testado quanto à integridade estrutural.

## O que não foi possível confirmar

A compilação Android completa não foi executada neste ambiente: não existe `ANDROID_HOME`/`ANDROID_SDK_ROOT` configurado e o Gradle Wrapper não conseguiu obter a distribuição devido à indisponibilidade de rede (`UnknownHostException: services.gradle.org`). Portanto, este pacote é estruturalmente verificado, mas ainda precisa de `clean assembleDebug` no Codemagic e de teste num dispositivo Android 12.

## Limite arquitetural declarado

A composição está separada em módulos Gradle por aplicação, funcionalidade, núcleo e motores. Os ecrãs internos do browser continuam coordenados pela `MainActivity` dentro de `:features:browser`; a separação de cada ecrã em submódulos próprios pode ser feita numa fase posterior, sem quebrar agora os fluxos existentes.
