# Correção de compilação AAB — v1.2.1

## Erro observado
`:app:buildReleasePreBundle` falhou porque o Gradle encontrou dois ficheiros `shrunk-resources` correspondentes a `armeabi-v7a` e `arm64-v8a`. O workflow executava `assembleDebug` e `bundleRelease` na mesma invocação.

## Correção
O `app/build.gradle` deteta se a invocação contém uma tarefa `bundle`. Se contiver, desativa os ABI splits APK nessa invocação. O Android App Bundle mantém a distribuição otimizada por ABI. Se for executado apenas um build APK, os splits `arm64-v8a` e `armeabi-v7a` continuam ativos.

O `codemagic.yaml` também separa a compilação em duas invocações:
1. `./gradlew clean testDebugUnitTest assembleDebug` — gera APKs Debug separados por ABI.
2. `./gradlew bundleRelease` — gera o AAB sem os APK splits conflitantes.

## Próxima validação
Executar novamente no Codemagic e confirmar:
- `BUILD SUCCESSFUL` nas duas invocações
- APKs Debug `arm64-v8a` e `armeabi-v7a`
- AAB Release gerado
- tamanhos reais dos artefactos
- instalação e funcionamento no TECNO BF7

Esta correção ainda não foi compilada nesta sessão; requer nova execução no Codemagic.
