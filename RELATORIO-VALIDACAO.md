> Nota histórica: este relatório descreve a versão anterior à migração completa para GeckoView; não descreve a arquitetura atual do Deff Browser A.

# Relatório de revisão — Deff Browser 2.1.0

## Alterações desta versão

- Substituído o início de novas transferências HTTP/HTTPS pelo gestor interno `ResumableTransferManager`.
- Implementados estados persistentes, ficheiros parciais, pausa por interrupção da ligação e retoma com `Range` validado através de `206 Partial Content` e `Content-Range`.
- Se o servidor ignorar Range, o gestor reinicia a transferência desde zero; não acrescenta uma resposta completa ao ficheiro parcial.
- Adicionadas ações reais de pausar, retomar, cancelar e abrir ficheiros, com `FileProvider`.
- Melhorada a captura HLS para escolher uma variante de maior largura de banda numa playlist master simples e para recusar casos não suportados (DRM/chaves, live, byte range, descontinuidade e áudio separado).
- Atualizados Manifest, caminhos do FileProvider, dependência AndroidX Core, versão e documentação.

## Verificações executadas neste ambiente

- XML do AndroidManifest, `res/xml/file_paths.xml` e `res/values/styles.xml`: parse XML com sucesso.
- Inspeção estática da integração e dos fluxos de estado.
- Tentativa de compilação com `kotlinc`: não pode resolver APIs Android/AndroidX porque este ambiente não inclui `android.jar` nem o classpath Android; por isso, não constitui uma compilação Android válida.
- Tentativa anterior de `./gradlew assembleDebug --offline --no-daemon`: bloqueada porque a distribuição Gradle 8.9 não está em cache e o ambiente não consegue resolver `services.gradle.org` por DNS.

## Não validado

- Não foi possível executar `assembleDebug`, Android Lint, instalar a APK ou testar em emulador/dispositivo neste ambiente.
- Não foram executados testes reais contra servidores HTTP que suportem e que não suportem Range, nem testes reais de playlists HLS.
- A captura HLS continua sem pausa/retoma integrada no gestor interno e sem multiplexação de faixas separadas.

## Passo obrigatório de validação

Executar `./gradlew assembleDebug` no Codemagic ou num ambiente Android configurado. Depois, testar uma transferência HTTP normal, pausa, retoma, reinício da aplicação e uma transferência servida sem suporte a Range. Testar HLS apenas com uma playlist VOD não encriptada e compatível com as limitações descritas.
