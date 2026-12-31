# Deff Browser A — Relatório de implementação v1.4.7

## Objetivo
Prosseguir com as funcionalidades de transferência planeadas: segmentação HTTP paralela de um único ficheiro, retoma fiável, resiliência de rede e integração aria2/BitTorrent já existente.

## Alterações nesta versão

### 1. Segmentação paralela HTTP
- Mantido o limite de até quatro ligações por ficheiro.
- Pool global de segmentos aumentado de 4 para 12 trabalhadores, permitindo que até três transferências HTTP simultâneas usem até quatro segmentos cada, em vez de uma transferência monopolizar o pool inteiro.
- Mantida a validação de respostas `206 Partial Content`, `Content-Range`, tamanho total e `If-Range`.

### 2. Retentativas automáticas
- Cada segmento pode repetir até três vezes após falhas transitórias de I/O.
- Respostas HTTP 408, 429 e 5xx são classificadas como transitórias e repetidas.
- A espera cresce progressivamente (600 ms, 1.200 ms e 2.400 ms).
- As retentativas preservam os bytes já recebidos e voltam a pedir o intervalo restante; pausa/interrupção cancela a espera.
- Respostas de protocolo inconsistentes continuam a falhar sem serem tratadas como falhas transitórias, para evitar montar ficheiros corrompidos.

### 3. Checkpoints mais seguros
O fingerprint do checkpoint agora inclui URL, tamanho total, nome/tipo do validador HTTP, valor do validador e quantidade de segmentos. Partes antigas são descartadas quando algum destes elementos muda.

### 4. Mantido no projeto
- Motor aria2 para magnet e ficheiros `.torrent`.
- Fila, progresso, velocidade, número de pares, pausa, retoma e cancelamento BitTorrent.
- Retoma HTTP normal, HLS e interface de downloads existente.
- Chromium, ABI exclusivamente `arm64-v8a`, Java 17 e cadeia AGP/Kotlin da v1.4.6.

## Versão
- `versionName`: 1.4.7
- `versionCode`: 22

## Verificações executadas
- Compilação Kotlin isolada de `ParallelRangeDownloader.kt` e `TransferResponsePolicy.kt`: passou com apenas aviso de depreciação da API Java `URL(String)`.
- Verificações estáticas das retentativas, limite de segmentos, fingerprint e pool: passaram.
- XML e YAML: verificados por parser quando disponível.
- Integridade ZIP: verificada com `unzip -t`.
- Estrutura do ZIP: `codemagic.yaml` e ficheiros Gradle na raiz; total abaixo do limite de 120 ficheiros do DEFF BUILDER.

## Limitações / validação pendente
- Não foi executado o Gradle completo nem o build Android/Codemagic neste ambiente: `ANDROID_HOME` não está configurado. A compilação isolada do núcleo HTTP não substitui `testDebugUnitTest`, `assembleDebug` ou `bundleRelease`.
- A biblioteca aria2 depende da compilação nativa ARM64 e das APIs da dependência publicada; precisa de validação no Codemagic/dispositivo.
- A velocidade real e a retoma em diferentes servidores precisam de testes práticos com servidores que suportem `Range` e `If-Range`.

## Resultado
A v1.4.7 implementa melhorias reais de concorrência, retentativa e integridade dos checkpoints sem remover as funcionalidades existentes. O pacote está preparado para importar no DEFF BUILDER, mas ainda não é uma build Android aprovada.
