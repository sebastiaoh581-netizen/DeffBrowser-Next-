# Antes de carregar para o GitHub

1. Extrai este ZIP.
2. No repositório `DeffBrowser-Next-`, substitui os ficheiros pelos ficheiros equivalentes desta pasta.
3. Mantém os ficheiros existentes `gradlew`, `gradlew.bat` e `gradle/wrapper/gradle-wrapper.jar`. Este pacote não os substitui porque o ficheiro binário do wrapper não estava disponível no ambiente de preparação.
4. Confirma que `gradle/wrapper/gradle-wrapper.properties` aponta para Gradle 8.9.
5. Faz commit das alterações na branch `main`.
6. Executa o workflow `deff-browser-android` no Codemagic.
7. Antes de instalar a APK no telemóvel, confirma que o build terminou com sucesso.

Este pacote não foi compilado com Android SDK neste ambiente. O código passou por verificações de estrutura e análise Kotlin sem deteção de erros de sintaxe, mas isso não substitui uma compilação Android real.
