# Antes de carregar para o GitHub

1. Extrai este ZIP.
2. No repositório `DeffBrowser-Next-`, substitui os ficheiros pelos ficheiros equivalentes desta pasta.
3. Mantém os ficheiros existentes `gradlew`, `gradlew.bat` e `gradle/wrapper/gradle-wrapper.jar`; este pacote não substitui os scripts nem o JAR do wrapper.
4. Confirma que `gradle/wrapper/gradle-wrapper.properties` aponta para Gradle 9.6.0.
5. Usa uma branch de trabalho e revê as alterações antes de as integrar na branch principal.
6. Executa `./gradlew assembleDebug` no Codemagic.
7. Só considera a APK pronta depois de o build terminar com sucesso e o artefacto APK ser validado.

## Ajustes incluídos para a próxima compilação

- `compileSdk` configurado para API 37.2 (`compileSdk 37` + `compileSdkMinor 2`), mantendo `targetSdk` em 35.
- Android Gradle Plugin atualizado para 9.4.1, compatível com API 37.2.
- Kotlin Gradle Plugin alinhado para 2.5.0.
- Gradle Wrapper atualizado para 9.6.0.
- Removido o plugin Kotlin Android separado: AGP 9.4.1 inclui suporte Kotlin integrado.
- Java 17 mantido.

A compilação Android real ainda precisa de ser executada no Codemagic ou num ambiente Android configurado. Este pacote não declara uma APK como validada.
