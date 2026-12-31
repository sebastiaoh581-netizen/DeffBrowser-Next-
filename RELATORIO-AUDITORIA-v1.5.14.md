# Auditoria estática — Deff Browser A 1.5.14

Data: 2026-12-25

## Resultado

**Não é possível certificar compilação sem executar Gradle com Android SDK e dependências disponíveis.** Esta auditoria foi estática e identificou um problema de empacotamento no ZIP original.

## Correção feita nesta cópia

- O ZIP recebido tinha todos os ficheiros dentro de uma pasta de primeiro nível `v1513/`. Isso pode fazer o Codemagic não encontrar `gradlew` na raiz do projeto.
- O pacote de auditoria foi refeito com `settings.gradle`, `build.gradle`, `gradlew`, `app/`, `features/`, `core/` e restantes pastas diretamente na raiz do ZIP.
- O `gradlew` mantém a permissão de execução.

## Verificações estáticas

- Integridade do ZIP original: passou (`ZipFile.testzip()` sem erros; 224 entradas).
- Manifestos XML: todos os XML encontrados foram analisados sem erro de sintaxe.
- Ícone `deff_app_icon.png`: presente em `features/browser/src/main/res/drawable-nodpi/`.
- Permissão `INTERNET`: presente no manifesto da aplicação.
- ABI da aplicação: `arm64-v8a` configurado; o README upstream confirma que a biblioteca yt-dlp-android 2.0.2 suporta `arm64-v8a` e `x86_64`.
- Dependência yt-dlp: coordenada `dev.ffmpegkit-maintained:yt-dlp-android:2.0.2` coincide com a instalação oficial Maven Central.
- API yt-dlp: os fontes oficiais de `YtDlp.java`, `YtDlpResponse.java`, `YtDlpRequest.java` e `DownloadProgressCallback.java` foram consultados. `executeAsync` retorna `Future<YtDlpResponse>`; `get()`, `isSuccess`, `exitCode`, `setOutputTemplate`, `addOption` e `onProgressUpdate` são compatíveis com a chamada Kotlin existente.
- O projeto contém wrapper Gradle 9.6.0 e configuração Android Gradle Plugin 9.4.1.

## Limitações e pontos pendentes

- Não foi possível executar `./gradlew assembleDebug` ou `./gradlew test` porque o ambiente não tem Android SDK/Gradle instalado e não consegue resolver hosts externos para descarregar a distribuição Gradle e os artefactos Maven.
- A integração yt-dlp corre numa thread do processo da Activity; não há ainda serviço foreground/WorkManager específico para garantir que a transferência continue se o Android terminar o processo.
- A cópia para MediaStore é feita depois da transferência terminar; se a cópia falhar, o ficheiro temporário permanece na pasta privada da aplicação.
- A biblioteca free usa HTTP padrão e alguns sites podem rejeitar as requisições. O suporte a muitos sites não equivale a compatibilidade universal.
- O APK final ficará substancialmente maior devido ao runtime Python incluído na dependência.

## Próxima validação obrigatória

Executar no Codemagic, a partir da raiz do projeto:

```bash
./gradlew --no-daemon clean test assembleDebug
```

Só depois de um build concluído e de teste num dispositivo ARM64 se deve declarar a versão pronta para instalação.
