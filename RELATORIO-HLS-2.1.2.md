> Nota histórica: este relatório descreve a versão anterior à migração completa para GeckoView; não descreve a arquitetura atual do Deff Browser A.

# Deff Browser 2.1.2 — Integração HLS no gestor de transferências

## Alterações desta versão

1. **HLS no gestor unificado:** playlists HLS VOD suportadas passam a criar uma tarefa no mesmo `ResumableTransferManager` usado pelas transferências HTTP normais.
2. **Pausa e retoma reais:** a ligação do segmento atual é interrompida ao pausar. A retoma continua o segmento com `Range` e valida `206 Partial Content` e `Content-Range`; se o servidor não aceitar a retoma, o segmento parcial é descartado e esse segmento recomeça integralmente.
3. **Persistência:** playlist, lista ordenada de segmentos, índice do segmento, ficheiro parcial atual, ficheiro de saída parcial e tamanho já confirmado são persistidos. Ao recuperar após encerramento inesperado, o segmento em curso é reiniciado de forma segura; segmentos já confirmados são mantidos.
4. **Junção:** os segmentos são acrescentados pela ordem da playlist. O `EXT-X-MAP` é colocado primeiro para fMP4. O ficheiro final só é disponibilizado como concluído depois de todos os segmentos serem guardados.
5. **Cancelamento:** remove a tarefa e os ficheiros parciais associados.
6. **Progresso:** o gestor apresenta bytes transferidos e o índice do segmento atual. Quando o servidor não fornece tamanho total, a barra fica indeterminada em vez de inventar uma percentagem.
7. **Formatos:** suporte conservador para MPEG-TS (`.ts`), fMP4 com `EXT-X-MAP` (`.m4s`/`.mp4`), áudio AAC (`.aac`) e MP3 (`.mp3`).
8. **Privacidade:** cookies não são gravados nos metadados persistentes; são consultados no `CookieManager` por URL durante os pedidos. Um cookie da playlist só é usado como fallback quando o segmento tem o mesmo host.
9. **Versão:** 2.1.2 / versionCode 9.

## Limitações explícitas

- Apenas playlists VOD completas com `#EXT-X-ENDLIST`.
- Não suporta DRM, chaves de sessão, segmentos encriptados, `BYTERANGE`, descontinuidades, playlists live, faixas de áudio/vídeo separadas ou codecs/contêineres não reconhecidos.
- A seleção de variante em master playlist escolhe a maior largura de banda disponível; não existe seleção manual de qualidade.
- A concatenação fMP4 exige `EXT-X-MAP`. A compatibilidade final depende dos codecs e do leitor Android.
- O tamanho total pode ser desconhecido; nesse caso, o gestor mostra bytes e segmento atual, sem percentagem.

## Verificações efetuadas neste ambiente

- Verificação de sintaxe Kotlin preliminar com `kotlinc`: não foram encontrados erros de parser.
- `ResumableTransferManager.kt` compilado isoladamente com stubs locais de Android/JSON: sem erros de compilação Kotlin.
- Teste local HTTP de segmentos: aprovado — dois segmentos foram descarregados e concatenados pela ordem correta; a tarefa terminou em `COMPLETE`.
- Teste local HTTP de pausa/retoma HLS: aprovado — a transferência foi pausada, retomada com `Range`/`Content-Range` e o ficheiro final foi comparado byte a byte com o conteúdo esperado.
- XML: `AndroidManifest.xml`, `file_paths.xml` e `styles.xml` analisados com parser XML — sem erros.
- Gradle/Android APK: não validado neste ambiente. O wrapper requer Gradle 8.9 e a transferência da distribuição falha por DNS (`services.gradle.org`).
- Reprodução em dispositivo Android e validação com servidores HLS externos: ainda por executar.

## Estado

A integração de código HLS no gestor unificado está implementada: tarefa persistente, progresso por bytes/segmentos, pausa, retoma, cancelamento, recuperação e ficheiro final. **A conclusão funcional em dispositivo não pode ser certificada sem compilar e executar testes Android reais.** Não classificar esta versão como pronta para publicação antes desses testes.
