# Relatório — preparação da próxima compilação

## Alterações
- `compileSdk`: 35 → 37.
- Android Gradle Plugin: 8.7.3 → 9.2.1.
- Gradle Wrapper: 8.9 → 9.4.1.
- Removido `org.jetbrains.kotlin.android` como plugin separado, usando o Kotlin integrado no AGP 9.2.x.
- `targetSdk` mantido em 35 para não ativar alterações de comportamento em execução nesta correção de toolchain.
- `minSdk` mantido em 23, Java 17 e AndroidX Core 1.15.0.

## Verificações
- Configurações Gradle e referências de versões revistas estaticamente.
- Estrutura do ZIP e ficheiros de configuração validados.
- A compilação Android ainda não foi executada neste ambiente; o resultado deve ser confirmado no próximo build do Codemagic.

## Nota
O projeto recebido contém AndroidX Core 1.15.0. Não foi substituído por 1.19.1, porque essa versão não consta do ZIP recebido. A correção foi aplicada à configuração efetivamente presente no pacote.


## Correção adicional — erro `kotlinOptions()`
- Removido o bloco legado `android { kotlinOptions { ... } }` de `app/build.gradle`.
- O projeto usa Kotlin integrado do Android Gradle Plugin 9.2.1. Nesse modo, o destino JVM do Kotlin acompanha `compileOptions.targetCompatibility` por padrão (Java 17), portanto a configuração duplicada não é necessária.
- Esta alteração corrige a falha de avaliação do projeto reportada no Codemagic; não representa confirmação de compilação completa.
