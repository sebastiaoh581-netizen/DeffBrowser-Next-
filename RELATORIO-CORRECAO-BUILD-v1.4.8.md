# Deff Browser A — correção v1.4.8

## Causa confirmada
O workflow Codemagic pesquisava literalmente `org.jetbrains.kotlin.android` em todos os ficheiros `*.gradle` e `*.gradle.kts`. A única ocorrência restante estava num comentário no `build.gradle` da raiz, explicando a migração para Kotlin integrado no AGP 9.6. O `grep` não distingue comentários de declarações de plugin e abortou incorretamente.

## Correção
- Reformulado o comentário no `build.gradle` para explicar a configuração sem repetir a assinatura do plugin legado.
- Mantida a proteção no `codemagic.yaml`: qualquer ocorrência residual nos scripts Gradle continua a interromper o workflow.
- Atualizados `versionName` para `1.4.8` e `versionCode` para `23`.

## Verificações locais
- A pesquisa exata nos ficheiros Gradle não encontra referências ao plugin legado.
- O bloco YAML do Codemagic é analisável.
- A estrutura e integridade do ZIP são verificadas antes da entrega.

## Limite desta validação
Esta correção elimina o falso positivo observado no log. Não equivale a um build Android completo: testes Gradle, APK e AAB só ficam confirmados depois de o Codemagic executar todas as etapas e publicar os artefactos.
