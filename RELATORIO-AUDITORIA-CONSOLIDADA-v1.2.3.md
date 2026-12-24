> **Nota de versão:** Este documento contém registos históricos anteriores à migração Chromium v1.3.0. Para o estado atual, consultar `README.md` e `RELATORIO-MIGRACAO-CHROMIUM-v1.3.0.md`.

# Deff Browser A — Auditoria consolidada e correções v1.2.3

Data: 24-12-2026

## Base analisada
- Arquivo de origem: DeffBrowserA-ARM64-Download-Architecture-v1.2.2.zip
- 65 entradas no ZIP original; integridade ZIP verificada antes da extração.
- Revisão dos scripts Gradle, Codemagic, manifests, regras R8, módulos Kotlin, motor GeckoView, gestor HTTP/HLS e documentação.

## Correções aplicadas
1. Removida a lógica de ABI splits condicionais. Como o projeto distribui apenas `arm64-v8a`, `ndk.abiFilters` é suficiente e aplica-se a APK e AAB. Isto evita a configuração de splits redundante e elimina a causa de conflito entre outputs split e AAB.
2. Removida do `codemagic.yaml` a linha antiga `rm -rf app/src/main/java/com/deff/browser`. O caminho não corresponde à localização atual do código (`features/browser/.../com/deff/browsera`) e a remoção era desnecessária e potencialmente destrutiva numa futura reorganização.
3. O pipeline Codemagic agora executa testes unitários Debug e Release, gera o APK Debug e depois o AAB Release em invocações separadas.
4. Removido o classpath KGP 2.5.0 não utilizado no build raiz. O projeto declara AGP 9.4.1 e usa o Kotlin integrado do AGP, conforme a configuração/documentação existente.
5. Atualizado o README para refletir a configuração ARM64 única e o pipeline sem ABI splits.

## Constatações importantes — não apresentadas como funcionalidades concluídas
- GeckoView continua a ser o motor de navegação. Não foi substituído por Chromium/WebView.
- aria2 ainda NÃO está integrado no código. O plano de arquitetura é documentação, não implementação.
- BitTorrent/magnet ainda NÃO está implementado.
- yt-dlp/FFmpeg ainda NÃO estão integrados.
- O gestor atual é HTTP/HTTPS baseado em `HttpURLConnection`, com retoma Range validada e processamento sequencial de um subconjunto de HLS VOD.
- A transferência paralela segmentada geral ainda não está implementada.
- O gestor interno atualmente cria uma thread por tarefa e não possui um limite global de concorrência. Deve ser substituído/mediado por executor limitado na próxima revisão funcional.
- Os cookies da sessão Gecko não são encaminhados aos downloads: os pontos de entrada passam `cookie = null`. Downloads que dependem de sessão autenticada podem falhar. Não foi adicionada extração de cookies sem validar a API GeckoView e os limites de segurança.
- Os downloads internos não estão ligados a um serviço foreground dedicado. A continuidade após o processo ser encerrado pelo Android não está garantida.
- O HLS é restrito a VOD simples não encriptado; DASH é apenas identificado e não reconstruído.
- A escrita atual usa diretório privado externo/interno da aplicação, não um fluxo SAF/MediaStore completo para exportação pública.

## Verificações executadas nesta revisão
- ZIP de entrada: `ZipFile.testzip()` sem erros; 65 entradas.
- Manifests e XML de recursos: parse XML efetuado sem erro.
- Revisão estática de Gradle, Codemagic, permissões, FileProvider, R8, módulos e pontos de integração.
- ARM64: `ndk.abiFilters 'arm64-v8a'` presente no `defaultConfig`; não há ABI split.
- A tentativa de iniciar o Gradle Wrapper falhou antes da configuração do projeto porque o ambiente não conseguiu resolver `services.gradle.org` (DNS/sem acesso à rede). Portanto, NÃO houve compilação, testes Kotlin/Android, Lint, instalação ou teste no dispositivo nesta sessão.

## Pendências obrigatórias antes de distribuir
1. Executar o pipeline Codemagic e verificar Debug APK e Release AAB.
2. Confirmar dentro dos artefactos que as bibliotecas nativas incluídas são exclusivamente `arm64-v8a`.
3. Medir o tamanho real dos artefactos.
4. Testar downloads HTTP com e sem Range, redirecionamentos, interrupções, pausa/retoma, falhas e reinício.
5. Implementar executor com concorrência limitada, serviço foreground e política de armazenamento.
6. Integrar aria2 apenas após build NDK ARM64, revisão GPL-2.0-or-later e prova de conceito JSON-RPC local segura.
7. Depois, integrar Torrent e avaliar yt-dlp/FFmpeg em módulos separados.

## Resultado
Correções estáticas e de pipeline aplicadas. A compilação continua pendente de CI com Android SDK/Gradle e rede disponíveis. Não declarar a versão como build-validada até receber o novo log Codemagic.


## Revisão 1.3.0 — migração Chromium

A partir da revisão 1.3.0, o motor de navegação deixa de ser GeckoView e passa a utilizar Android System WebView (Chromium). O módulo `core:browser-engine` contém `BrowserTab`, baseado em `android.webkit.WebView`. Foram removidas as dependências e os fontes GeckoView, bem como a extensão WebExtension específica. O modo privado é executado em processo separado e utiliza `WebView.setDataDirectorySuffix("deff_private")` em Android 9 ou superior.

O gestor de transferências mantém HTTP/HTTPS com retoma Range e agora limita a três tarefas concorrentes. Os downloads disparados pelo WebView encaminham User-Agent, Referer e cookies da sessão. O Explorador de ficheiros usa Storage Access Framework e FileProvider.

Ainda não implementados: BitTorrent/aria2 nativo, segmentação HTTP paralela por ficheiro, DASH e serviço foreground persistente. A compilação deve ser confirmada no Codemagic; o ambiente desta revisão não conseguiu descarregar Gradle por falha DNS.
