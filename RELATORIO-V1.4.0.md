# Deff Browser A — Relatório técnico v1.4.0

Data: 24-12-2026  
Base: `DeffBrowserA-Chromium-DownloadManager-v1.3.0.zip`  
Application ID: `com.deff.browsera`  
VersionCode: 16 · VersionName: 1.4.0

## 1. Segmentação paralela HTTP/HTTPS

Novo ficheiro: `features/downloads/src/main/java/com/deff/browsera/ParallelRangeDownloader.kt`.

- Probe inicial `GET Range: bytes=0-0`; só aceita `206` com `Content-Range` exato e tamanho total conhecido.
- Exige `ETag` forte ou `Last-Modified`, envia `If-Range` em cada ligação e `Accept-Encoding: identity`.
- Ativa a partir de 4 MiB, divide o tamanho em 2–4 intervalos, com executor partilhado de quatro workers.
- Cada intervalo é gravado em `*.part.rangeN`; um sidecar `*.part.range.meta` guarda tamanho e validador para evitar misturar partes de versões diferentes do recurso.
- Ao retomar, o comprimento de cada parte é validado; partes concluídas são mantidas e as incompletas continuam a partir do offset correto.
- A montagem é feita num ficheiro temporário `*.assembling`, em ordem de intervalo, e o tamanho final é validado antes de substituir o parcial principal. A promoção do ficheiro montado é feita sob o mesmo lock usado por pausa/cancelamento; os checkpoints só são removidos depois da promoção final para evitar uma corrida entre pausa e montagem.
- Se o servidor não demonstrar suporte seguro a Range/validador, os checkpoints paralelos antigos são removidos e é usado o caminho sequencial existente.
- Pausa/cancelamento desligam todas as ligações ativas do ficheiro; cancelar remove os checkpoints.
- HLS permanece no caminho próprio e não passa pela segmentação HTTP.

Limites intencionais: quatro workers de intervalo no total, partilhados entre transferências; não são quatro ligações por cada tarefa simultânea. Ficheiros menores que 4 MiB, servidores sem Range ou sem validador usam uma ligação. A segmentação não pode acelerar um servidor que limita ligações ou não suporta Range.

## 2. aria2 e BitTorrent

Dependência:
`cn.enaium.aria2:aria2-kmp-android:1.0.0-fixed.1.37.0`.

Novo ficheiro: `features/downloads/src/main/java/com/deff/browsera/Aria2TorrentEngine.kt`.

- Um único `Aria2TorrentEngineProvider` mantém uma única sessão aria2 no processo, respeitando a restrição de uma sessão por processo.
- A sessão usa uma única thread dedicada; `Session.run`, acesso aos handles e operações de fila não são executados em paralelo.
- `SessionConfig.keepRunning=true` é necessário para manter tarefas pausadas e permitir retoma; o ciclo usa `RunMode.ONCE` e consulta os handles antes do próximo ciclo, fechando cada handle com `use`.
- Adiciona magnet via `Session.addUri` e `.torrent` via `Session.addTorrent`.
- DHT, DHT6 e LPD ativados; máximo de 50 pares; `seed-time=0`; máximo de três downloads aria2 em simultâneo.
- Estado guardado em preferências e sessão aria2 configurada com `save-session`, `input-file` e intervalo de 15 segundos.
- Ecrã Transferências apresenta fila, progresso, velocidade, pares, pausa, retoma, cancelamento e abertura do primeiro ficheiro concluído.
- `BrowserTab` intercepta o esquema `magnet:`; `openAddress()` também aceita magnet colado na barra de endereço. Links tocados na página e magnet colado na barra passam por confirmação antes de iniciar; a ação explícita no ecrã Transferências adiciona diretamente.
- `.torrent` é importado via SAF; nome/extensão verificados, cópia privada limitada a 10 MiB.
- O serviço foreground contabiliza também as tarefas BitTorrent ativas.

### Limitação TLS do binding Android

A variante Android ARM64 publicada do `aria2-kmp` foi compilada sem AppleTLS, WinTLS, OpenSSL e GnuTLS. Assim, **HTTPS não está habilitado nesse build Android**, incluindo trackers `https://`. O Deff não usa aria2 para downloads HTTPS: HTTP/HTTPS de navegador continuam no gestor Kotlin; aria2 é usado para BitTorrent/magnet, com DHT e trackers UDP/HTTP quando disponíveis. A variante AAR contém bibliotecas para quatro ABIs, mas a aplicação mantém `abiFilters 'arm64-v8a'` para filtrar o pacote final.

### Licença e maturidade

`aria2-kmp` e aria2 estão sob GPL-2.0-or-later. Foi incluído `COPYING-ARIA2-GPL-2.0.txt` e `THIRD_PARTY_NOTICES.md`. O artefacto publicado é muito recente (dezembro de 2026), com histórico público ainda curto; a integração não deve ser distribuída antes do build e teste em dispositivo. A distribuição de APK/AAB exige revisão e cumprimento dos requisitos GPL de código-fonte correspondente e avisos.

## 3. UI e integração

- Ações no ecrã Transferências: adicionar magnet e importar `.torrent`.
- Links magnet abertos a partir de páginas são enviados diretamente para a fila BitTorrent.
- Magnet colado na barra de endereço não é tratado como pesquisa/navegação web.
- Aviso de privacidade P2P: outros pares podem observar o endereço IP público durante a transferência.
- Progresso de aria2 mostra bytes, percentagem, velocidade e pares.
- Explorador de ficheiros oculta checkpoints `.part.range*`, ficheiros `.assembling` e metadados `.aria2`.
- `openLocalTransfer` infere MIME type pela extensão quando não recebe um MIME específico.

## 4. Build configuration

- AGP 9.4.1 e Gradle 9.6.0 mantidos.
- KGP 2.5.0 aplicado explicitamente aos módulos Android com Kotlin, com bytecode Kotlin alinhado a JVM 17; `android.builtInKotlin=false` para evitar usar o KGP 2.2.10 incorporado no AGP.
- A versão 2.5.0 é compatível com AGP 9.4.1 e Gradle 9.6.0 segundo a matriz oficial Kotlin. O artefacto aria2 foi compilado com Kotlin 2.4.21; o compilador 2.5.0 é posterior e lê esse metadata.
- `minSdk 26`, `targetSdk 35`, `compileSdk 37.2`, Java 17.
- `versionCode 16`, `versionName 1.4.0`.
- `ndk.abiFilters` mantém apenas `arm64-v8a`.

## 5. Revisão e testes executados

- Testes de integração locais do `ParallelRangeDownloader` com servidor HTTP de teste: passaram retoma de uma parte já parcialmente gravada, montagem ordenada, reinício de checkpoints quando o ETag muda e fallback seguro quando o servidor não suporta Range.
- Compilação isolada de `Aria2TorrentEngine.kt` contra stubs da API pública consultada: passou. Isto verifica a forma das chamadas Kotlin, mas não substitui a compilação contra o AAR real.
- Parsing sintático Kotlin dos ficheiros alterados: sem diagnósticos `expecting`, tokens inesperados ou chavetas/parênteses por fechar. A ausência do Android SDK impede type-check completo do projeto.
- Auditoria de fontes: nenhuma referência ativa a GeckoView, GeckoSession, GeckoRuntime, `org.mozilla.geckoview` ou `GeckoBrowserTab`.
- Revisão de `BrowserTab.Callbacks`: apenas uma implementação concreta em `MainActivity`, atualizada para `onMagnetLink`.
- Validação de configuração: 6 XML parseados e `codemagic.yaml` carregado por parser YAML sem erro.
- Integridade dos checkpoints e montagem foram testadas com payload binário de 6 MiB.

## 6. Não declarar como validado

- O projeto Android completo não foi compilado nesta sessão: falta Android SDK/`android.jar` e o ambiente não conseguiu descarregar o Gradle Wrapper 9.6.0 (`UnknownHostException: services.gradle.org`).
- Não foi gerado APK/AAB desta versão, nem executados testes Android instrumentados.
- Não foi instalado em dispositivo físico; não foram testados trackers reais, DHT em rede móvel, retoma de torrent após morte do processo, nem compatibilidade de R8/JNI em release.
- A integração aria2 usa um binding recém-publicado e exige validação obrigatória de resolução Maven, Kotlin metadata, merge de JNI, R8 e ABI no Codemagic.
- A segmentação foi testada isoladamente; falta testar servidores reais com redirects, autenticação, ETag/Last-Modified e respostas Range não convencionais.

## 7. Próxima validação no Codemagic

Executar:

```bash
./gradlew clean testDebugUnitTest testReleaseUnitTest assembleDebug --stacktrace
./gradlew bundleRelease --stacktrace
```

Verificar no log:
1. resolução de `aria2-kmp-android` e `aria2-kmp-android-jvm`;
2. ausência de incompatibilidade Kotlin metadata;
3. merge JNI sem colisões e apenas `arm64-v8a` no APK/AAB;
4. R8 a preservar `cn.enaium.aria2.Jni` e classes nativas mantidas pelas regras consumidoras do AAR;
5. instalação e teste de HTTP segmentado, fallback, magnet, `.torrent`, pausa/retoma, cancelamento e execução em background.
