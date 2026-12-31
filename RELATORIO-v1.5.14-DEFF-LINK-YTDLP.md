# DEFF Browser A v1.5.14 — integração do motor DEFF LINK

## Base
- Baseado no pacote v1.5.13 DEFF LINK / Aparência / Ícone.
- `versionName`: 1.5.14; `versionCode`: 39.
- Mantidos os módulos e motores de transferência já existentes.

## Integração
- Dependência: `dev.ffmpegkit-maintained:yt-dlp-android:2.0.2`.
- Inicialização do runtime Python embutido por `YtDlp.init(applicationContext)`.
- Transferência assíncrona por `YtDlp.executeAsync`.
- Callback de progresso e ETA ligado à interface DEFF LINK.
- Opções de formato: melhor ficheiro único até 1080p, 720p, 480p e 360p.
- Não depende de merge FFmpeg: prioriza formatos de ficheiro único com áudio e vídeo.
- Android 10+: publica o resultado no MediaStore em `Downloads/Deff Browser A/DEFF LINK`.
- Android 8–9: mantém a saída na pasta privada de downloads da aplicação.
- Não importa cookies e não implementa bypass de DRM, paywall ou controlo de acesso.
- Avisos de licenças adicionados em `THIRD-PARTY-NOTICES-YTDLP-ANDROID.txt` e `LICENSE-YTDLP-ANDROID-MIT.txt`.

## Limitações importantes
- O motor suporta muitos sites, mas não garante compatibilidade universal; extratores podem falhar quando os sites mudam.
- A versão gratuita usa HTTP padrão; alguns sites podem bloquear o cliente.
- A biblioteca inclui Python 3.13 e acrescenta aproximadamente 60–80 MB ao pacote.
- A biblioteca suporta `arm64-v8a` e `x86_64`; o app está configurado para `arm64-v8a`.
- Sem FFmpeg de merge nesta integração, streams de vídeo e áudio separados não são combinados; os presets procuram formatos únicos.
- A tarefa é executada no processo do app; não foi adicionada ainda uma tarefa foreground persistente específica para manter o download após o sistema encerrar o processo.

## Verificações
- Dependência e versão declaradas no Gradle.
- Versionamento atualizado.
- Código da interface e publicação MediaStore revistos estaticamente.
- Integridade do ZIP e manifesto XML serão verificados após empacotamento.
- Compilação Gradle: pendente; o ambiente atual não tem distribuição Gradle 9.6.0 nem Android SDK configurado. Não declarar APK compilado com sucesso até executar no Codemagic.
