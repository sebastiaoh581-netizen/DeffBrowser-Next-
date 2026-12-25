# Deff Browser A — Relatório de melhorias v1.2.0

## Origem e preservação
- Base: DeffBrowserA-Auditoria-Corrigido-v8.zip.
- A cópia v8 original foi preservada na Biblioteca; as alterações são feitas numa cópia de trabalho.
- Application ID mantido: `com.deff.browsera`.
- GeckoView mantido como motor principal.

## Empacotamento e tamanho
- Configuradas variantes APK por ABI: `arm64-v8a` e `armeabi-v7a` em compilações apenas de APK.
- Quando uma tarefa `bundle*` é solicitada, a divisão ABI dos APKs é automaticamente desativada para evitar incompatibilidade do AGP entre APKs divididos e App Bundle na mesma invocação. O AAB gera a entrega específica por dispositivo.
- Release ativa R8/minificação e `shrinkResources`.
- Incluídas regras de preservação para os pontos de entrada/callbacks GeckoView.
- O workflow Codemagic gera APK Debug, executa testes unitários e gera AAB Release. O log posterior confirmou que Debug compila, mas revelou conflito entre os APKs divididos e o AAB; esta correção condicional resolve a configuração.
- A meta é cada APK por ABI ficar abaixo de 100 MB. Não é uma medição confirmada: é necessário compilar e medir os artefactos reais. O tamanho instalado e o tamanho do download podem ser diferentes.

## Desempenho
- Limite de separadores simultâneos reduzido de 12 para 6.
- Mantido um GeckoRuntime por processo.
- A análise automática de multimédia passa a ser opcional e vem desativada por padrão.
- O content script deixa de fazer polling permanente a cada 3,5 segundos.
- As alterações DOM passam por debounce; a análise manual continua disponível.
- A análise automática só é solicitada para o separador ativo e uma vez por URL.
- Atualizações visuais e persistência das capturas são agrupadas para evitar redesenhar e gravar em cada recurso detetado.

## Gestão de capturas
- Criado `MediaCaptureCoordinator` para controlar a análise automática por separador/URL.
- Criado `MediaCaptureEngineRouter` para encaminhar recursos:
  - Transferência direta HTTP/HTTPS.
  - HLS VOD para o gestor HLS existente.
  - DASH identificado, mas ainda sem motor de reconstrução/transferência.
  - Imagens classificadas separadamente.
- Não se tenta contornar DRM, autenticação, paywalls ou controlos de acesso.
- Criados testes unitários para as regras de coordenação e encaminhamento.

## Interface
- Adicionada barra inferior com Voltar, Avançar, Início e Separadores.
- Menu de overflow simplificado para ações essenciais.
- Histórico, favoritos, transferências, capturas, pesquisa por voz/imagens, leitura, tradução, partilha e proteção foram centralizados em Definições.
- Mantida a navegação escura e a estrutura nativa Kotlin/GeckoView.

## Validação pendente
- O ambiente desta sessão não dispõe de Android SDK/Gradle executável para confirmar uma compilação Android completa.
- É obrigatório verificar no Codemagic: `testDebugUnitTest`, `assembleDebug` e `bundleRelease`.
- Depois, medir os APKs por ABI e o AAB.
- Testar no TECNO BF7: arranque, scroll, navegação, alternância de separadores, memória, capturas manuais/automáticas, downloads e modo privado.
- R8 pode revelar dependências de reflexão; por isso, a Release só deve ser considerada estável depois de teste real.


## Correção após log Codemagic — v1.2.1
- O log `build__test_and_package.log.txt` mostrou `:app:buildReleasePreBundle FAILED` porque foram encontrados dois ficheiros `shrunk-resources` (um por ABI) durante a geração do AAB.
- `app/build.gradle` agora deteta se a invocação contém uma tarefa `bundle*`; nesse caso, desativa os APK splits. Em builds apenas de APK, mantém as duas arquiteturas.
- O workflow Codemagic foi dividido em duas invocações: primeiro `clean testDebugUnitTest assembleDebug` (mantém APKs Debug por ABI); depois `bundleRelease` (desativa ABI splits). O log anterior confirmou `assembleDebug` concluído e testes unitários executados nos módulos que possuem testes. `bundleRelease` ainda não foi validado após esta alteração.
- Permanecem pendentes: nova execução Codemagic, confirmação do AAB, medição dos artefactos e teste de instalação/execução no dispositivo.
