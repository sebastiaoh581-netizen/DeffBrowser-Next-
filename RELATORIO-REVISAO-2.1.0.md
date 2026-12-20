# Revisão técnica — Deff Browser 2.1.0

## Âmbito

Revisão estática do código incluído no pacote 2.1.0, com foco no gestor de transferências, captura HLS, proteção WebView, organização das definições e configuração Android. Não foi possível executar a compilação Android nem testes em dispositivo neste ambiente.

## Correções aplicadas durante a revisão

1. **Versão apresentada ao utilizador:** corrigido o ecrã “Sobre”, que ainda indicava 2.0.1, para apresentar 2.1.0.
2. **Retoma HTTP Range:** a validação de `Content-Range` passou a confirmar início, fim, tamanho total e coerência com `Content-Length`. A retoma é recusada se o servidor não confirmar o tamanho total ou devolver apenas parte do intervalo solicitado.
3. **Fallback quando Range não é suportado:** corrigida a leitura do código HTTP após reiniciar a transferência desde zero, incluindo respostas Range inválidas/416.
4. **Pausa seguida de retoma rápida:** o tratamento de erro de ligação mantém o estado `QUEUED` quando a retoma já foi pedida, permitindo ao worker anterior iniciar novamente a tarefa ao terminar.
5. **Compatibilidade Android:** substituído `getHeaderFieldLong` pela leitura compatível de `Content-Length` como texto.
6. **HLS:** rejeitada explicitamente a playlist cujo `EXT-X-MAP` use `BYTERANGE`, pois essa variante não é montada corretamente pelo código atual.

## Verificações efetuadas

- ZIP de origem: integridade verificada com `unzip -t`.
- XML: `AndroidManifest.xml`, `file_paths.xml` e `styles.xml` analisados com parser XML sem erros.
- Kotlin: análise de parser sem mensagens de sintaxe (`expecting`, `Unexpected tokens` ou equivalentes). O `kotlinc` isolado não tem Android SDK/AndroidX no classpath, pelo que não valida os tipos Android nem substitui o Gradle.
- Gradle: tentativa de `./gradlew assembleDebug --offline --no-daemon`; falhou antes da compilação porque a distribuição Gradle 8.9 não está em cache e `services.gradle.org` não resolveu por DNS (`UnknownHostException`).

## Problemas e limitações ainda em aberto

### Prioridade alta

- **Build Android por confirmar:** não há APK validada nesta revisão. É obrigatório executar `assembleDebug` num ambiente com Android SDK 35 e acesso aos repositórios Gradle/Maven.
- **Testes de transferência reais em falta:** ainda é necessário testar servidor com Range, servidor sem Range, pausa durante leitura, retoma após reinício da app e cancelamento durante escrita.
- **HLS não está integrado no gestor de transferências:** HLS é descarregado por uma thread separada, sem pausa/retoma/cancelamento nem progresso por bytes no gestor.
- **HLS tem suporte limitado:** não processa DRM/chaves, live, byte ranges, descontinuidades, áudio/vídeo separados ou todas as variantes de master playlist. A concatenação fMP4/TS ainda precisa de validação com amostras compatíveis e leitores reais.

### Prioridade média

- **Definições não têm ainda um ecrã independente para cada grupo/opção:** existe uma página geral de definições e um Centro de proteção; leitura, histórico, favoritos e limpeza de dados continuam agrupados na página geral. A exigência anterior de uma tela própria para cada configuração não está totalmente satisfeita.
- **Proteção de JavaScript é por domínio e afeta o WebView inteiro dessa página:** alguns sites podem deixar de funcionar. A filtragem de anúncios atua por lista de domínios e não garante remover todos os anúncios, sobreposições ou scripts incorporados.
- **Captura HLS mantém a lista de ficheiros separada do histórico de tarefas:** a lista mostra os ficheiros guardados, mas não oferece as mesmas ações de gestão de uma transferência HTTP normal.

## Conclusão

Foram corrigidos problemas identificados por inspeção estática, sobretudo na validação de retoma e na identificação da versão. O pacote está estruturalmente íntegro e os XML analisados são válidos. **Não classificar a versão como totalmente validada nem como pronta para publicação** até passar a compilação Gradle, testes de rede e testes num dispositivo Android.
