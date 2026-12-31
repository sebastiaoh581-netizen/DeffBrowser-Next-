# Relatório de correção de build — Deff Browser A v1.5.1

## Origem
Baseado no ZIP v1.4.9 preservado na Biblioteca. A versão original não foi alterada.

## Causa confirmada
O log do Codemagic mostra que o Gradle Wrapper 9.9.3 iniciou corretamente, mas a configuração do projeto falhou ao resolver `com.android.application:9.6.0`. A versão estável publicada mais recente consultada para esta correção é AGP 9.5.3; AGP 9.6.0 ainda consta como pré-lançamento.

## Alterações
- AGP `9.6.0` → `9.5.3` em `build.gradle`.
- Gradle Wrapper `9.9.3` → `9.6.0`, versão indicada nas notas oficiais de compatibilidade do AGP 9.5.
- Removida a regra global que forçava todos os artefactos `org.jetbrains.kotlin:*` para `2.5.0`. AGP 9.5 fornece Kotlin integrado com KGP `2.2.10`; forçar KGP/runtime 2.5.0 criava uma combinação fora da matriz de compatibilidade.
- Atualizado o comentário de configuração e a identificação da versão no Codemagic.
- `versionName` atualizado para `1.5.0` e `versionCode` para `25`.
- Mantidos Chromium/WebView, módulos, ARM64-only (`arm64-v8a`), Java 17, minSdk 26 e funcionalidades de downloads.

## Verificações executadas
- Integridade do ZIP de origem: passou.
- Estrutura do projeto e ficheiros Gradle: inspecionados.
- YAML Codemagic, sintaxe Bash do wrapper, 6 ficheiros XML, configurações de versões e integridade do ZIP: passaram. ZIP com 78 ficheiros, `codemagic.yaml` na raiz, abaixo do limite de 120 ficheiros do DEFF BUILDER APK.
- Tentei executar `./gradlew --version` neste ambiente, mas a rede de execução não resolve `services.gradle.org` (`UnknownHostException`). Por isso não foi possível descarregar Gradle 9.6.0 nem testar a resolução do AGP/dependências aqui.

## Limitação importante
Esta entrega é uma correção de configuração preparada para novo build. Não é um APK/AAB compilado. A validação Gradle completa, testes unitários, `assembleDebug`, `bundleRelease` e testes no dispositivo continuam pendentes até execução num ambiente com acesso aos repositórios e Android SDK.
