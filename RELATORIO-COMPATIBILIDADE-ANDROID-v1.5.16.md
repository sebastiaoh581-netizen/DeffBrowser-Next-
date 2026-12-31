# RELATORIO-COMPATIBILIDADE-ANDROID-v1.5.16

## Objetivo
Preparar o Deff Browser A para instalação em dispositivos Android 10, 11, 12, 13, 14 e 15.

## Alterações
- `minSdk` atualizado de API 26 para API 29 em todos os módulos Android.
- `targetSdk` mantido em API 35, correspondente ao Android 15.
- `compileSdk` mantido em API 37 para compatibilidade com o conjunto de ferramentas atual do projeto.
- `versionCode` atualizado para 41 e `versionName` para 1.5.16.
- Mantido o filtro nativo `arm64-v8a`, pois as dependências nativas de media/yt-dlp são distribuídas para ARM64.

## Matriz de compatibilidade pretendida
| Android | API | Compatibilidade declarada |
|---|---:|---|
| Android 10 | 29 | Sim |
| Android 11 | 30 | Sim |
| Android 12 | 31 | Sim |
| Android 12L | 32 | Sim |
| Android 13 | 33 | Sim |
| Android 14 | 34 | Sim |
| Android 15 | 35 | Sim |

## Limitação de arquitetura
O pacote continua direcionado a dispositivos ARM64 (`arm64-v8a`). Dispositivos Android 10–15 que sejam exclusivamente 32-bit (`armeabi-v7a`) não são abrangidos por esta compilação.

## Validação
A alteração dos níveis mínimos foi verificada por inspeção dos ficheiros Gradle. A compilação Android deve ser confirmada no Codemagic, com Android SDK 37 e o workflow Android do projeto. Não declarar APK validado até o workflow terminar com sucesso e o APK ser instalado/testado em dispositivos reais ou emuladores API 29 e API 35.
