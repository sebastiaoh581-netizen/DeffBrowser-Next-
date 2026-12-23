> Nota histórica: este relatório descreve a versão anterior à migração completa para GeckoView; não descreve a arquitetura atual do Deff Browser A.

# Deff Browser 2.1.1 — Relatório de correções e validação

## Correções desta revisão

1. **Definições separadas por área:** o ecrã principal de definições passou a encaminhar para ecrãs próprios de Aparência e navegação, Leitura, Proteção, Capturas, Transferências, Histórico, Favoritos e Sobre.
2. **Leitura:** os controlos de zoom foram isolados num ecrã próprio e continuam limitados a 70–150%, com reposição a 100%.
3. **Histórico e favoritos:** cada lista pode ser aberta diretamente a partir das definições e mantém as ações já existentes de abrir/remover/limpar.
4. **Gestão de ficheiros HLS:** os ficheiros guardados têm agora ação explícita de eliminação; referências a ficheiros já inexistentes são limpas da lista persistida.
5. **Privacidade de cookies HLS:** os pedidos de playlist, inicialização e segmentos obtêm os cookies para o URL específico do recurso, em vez de encaminhar o cookie da playlist para todos os hosts/CDNs.
6. **Validação HLS:** rejeita `EXT-X-MAP` sem URI e playlists cujas extensões de segmentos sejam misturadas ou não reconhecidas, evitando produzir deliberadamente um ficheiro concatenado manifestamente inconsistente.
7. **Versão:** atualizado para 2.1.1 / versionCode 8.

## Limitações que permanecem

- A captura HLS continua fora do gestor de transferências normal. Não tem pausa, retoma, cancelamento individual nem progresso persistente por bytes.
- A junção HLS continua limitada a VOD não encriptado, sem BYTERANGE, descontinuidades ou áudio/vídeo separado. A extensão dos segmentos é usada como verificação conservadora; não substitui validação de codecs/contêineres.
- Não foi possível validar a reprodução final de TS/fMP4 em leitores Android neste ambiente.
- O filtro de anúncios/trackers é baseado em domínios e não bloqueia todo o conteúdo publicitário ou scripts inline.
- O bloqueio de JavaScript é aplicado ao WebView para o domínio configurado; alguns sites podem deixar de funcionar.
- Não foram executados testes reais de rede, pausa/retoma após reinício ou testes em dispositivo.

## Validação executada

- XML: `AndroidManifest.xml`, `file_paths.xml` e `styles.xml` analisados com parser XML — sem erros.
- Kotlin: `kotlinc` não encontrou erros de sintaxe/parser. A compilação isolada não tem Android SDK/AndroidX no classpath, pelo que os erros de referências Android não permitem validar tipos nem gerar APK.
- Gradle: `./gradlew assembleDebug --offline --no-daemon` não chegou à fase de compilação. O wrapper tentou obter Gradle 8.9 e falhou por DNS (`UnknownHostException: services.gradle.org`).
- ZIP: integridade verificada após a criação.

## Estado

A revisão de código e as correções estáticas foram aplicadas. **A versão não deve ser considerada pronta para publicação** até compilar com Android SDK/dependências disponíveis e passar testes funcionais num dispositivo. Em particular, a integração de HLS no gestor com pausa/retoma permanece por implementar.
