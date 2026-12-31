# Relatório de auditoria de código — Deff Browser A v6

Data: 24-12-2026

## Âmbito da revisão

Foram revistos os ficheiros Kotlin, os testes unitários, os ficheiros Gradle, os manifestos Android, os recursos XML, a WebExtension JavaScript, a configuração Codemagic e a documentação do projeto.

## Correção aplicada nesta revisão

Foi encontrada uma condição lógica incorreta em `features/downloads/.../ResumableTransferManager.kt` durante a retoma de downloads HTTP.

- Uma transferência retomada envia `Range` e espera HTTP `206 Partial Content`.
- O código anterior aceitava o `206` no primeiro ramo, mas caía num `else if` que exigia HTTP `200`; por isso rejeitava uma resposta `206` válida.
- A condição foi corrigida: quando existe um offset, `206` passa para a validação de `Content-Range`; quando não existe offset, a resposta inicial tem de ser `200`.
- A criação da pasta temporária deixou de usar `parentFile!!` e agora verifica se a pasta foi criada corretamente.
- Foi criado `TransferResponsePolicy.kt` e um teste de regressão `TransferResumeResponseTest.kt` para cobrir os quatro casos de resposta HTTP relevantes.

## Revisão da arquitetura e integração

- Os 10 módulos estão declarados em `settings.gradle` e têm ficheiro `build.gradle`.
- Todos os módulos Android declaram `compileSdk 37` e `compileSdkMinor 2`.
- `MainActivity` e `PrivateBrowsingActivity` pertencem ao pacote `com.deff.browsera`; a feature browser depende diretamente da feature privacy.
- Os manifestos das features declaram as Activities; o manifesto da aplicação mantém permissões, FileProvider e configuração base.
- `core:browser-engine` expõe GeckoView aos módulos consumidores através de `api`.
- Não foi encontrada dependência circular entre os módulos Gradle.

## Verificações executadas

| Verificação | Resultado |
|---|---|
| Compilação local dos componentes Kotlin puros com kotlinc disponível | OK |
| 11 verificações funcionais com harness local | OK |
| Sintaxe dos dois ficheiros JavaScript com `node --check` | OK |
| Leitura do JSON da extensão | OK |
| Parsing dos manifestos e recursos XML | OK |
| Presença dos 10 módulos e `compileSdkMinor 2` | OK |
| Referência e pacote da Activity privada | OK |
| Integridade do ZIP de entrega | OK após geração |

O compilador Kotlin local disponível é 1.9.0; isto valida sintaxe dos componentes Kotlin independentes, mas não substitui a compilação com o Kotlin/AGP configurados no projeto.

## Compatibilidade de ferramentas

A configuração está alinhada com a matriz publicada para Kotlin Gradle Plugin 2.5.0, Gradle 9.6.0 e Android Gradle Plugin 9.4.1. O Android Gradle Plugin suporta `compileSdkMinor`; o SDK instalado no ambiente de CI ainda precisa de incluir a plataforma Android 37.2 requerida pela dependência GeckoView usada no projeto.

## Limitações funcionais conhecidas

- O gestor de transferências HTTP não reutiliza os cookies da sessão GeckoView; conteúdos que exijam autenticação podem não ser transferidos.
- A captura HLS cobre apenas um subconjunto validado de VOD não encriptado; DASH, live, DRM, byte ranges, descontinuidades e áudio separado não estão implementados.
- A proteção anti-anúncios é baseada em domínios conhecidos e listas locais; não é um filtro universal.
- A deteção de media não resolve todos os recursos `blob:` e não contorna DRM, autenticação ou paywalls.
- A `MainActivity` continua a coordenar muitas áreas do navegador num único ficheiro. A separação por módulos foi feita, mas a extração de cada ecrã para componentes próprios ainda é uma etapa futura.
- O modo privado não torna a navegação invisível para os sites, rede ou fornecedor de Internet.

## O que ainda não pode ser certificado

A compilação Android completa (`clean assembleDebug`), a geração/instalação da APK e os testes em dispositivo real não foram executados nesta revisão porque este ambiente não tem Android SDK configurado e não conseguiu obter as ferramentas Gradle necessárias. A aprovação final depende de uma execução Codemagic com Android SDK API 37.2 instalado e de testes no TECNO BF7/Android 12.

**Conclusão:** foram corrigidos os defeitos estáticos identificados nesta revisão e os testes independentes passaram. Não é correto declarar o projeto livre de todos os erros antes da compilação Android completa e dos testes no dispositivo.
