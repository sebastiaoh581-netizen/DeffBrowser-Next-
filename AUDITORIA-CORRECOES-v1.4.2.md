# Correções v1.4.2 — Codemagic e compilação Kotlin

## Erros observados no log de 24/12/2026

1. O workflow solicitava `testReleaseUnitTest`, tarefa que não está registada neste projeto. O Android Gradle Plugin configura a variante de testes Debug; os testes existentes estão distribuídos pelos módulos Android. O workflow passa a executar `testDebugUnitTest`.
2. `MainActivity.kt` apresentava inferência recursiva no acesso ao motor aria2 e os campos da tarefa eram interpretados como `MatchGroup`. Foram declarados explicitamente os tipos de `aria2Transfers` (`Aria2TorrentEngine`) e da variável `task` (`Aria2TorrentEngine.Task?`).

## Alterações

- `features/browser/.../MainActivity.kt`: tipos explícitos para o motor e para a tarefa torrent.
- `codemagic.yaml`: removida a tarefa inexistente `testReleaseUnitTest`; mantém testes Debug, `assembleDebug` e `bundleRelease`.
- `README.md`: comando de build sincronizado com o workflow.

## Estado de validação

- Correções estáticas aplicadas ao código e ao workflow.
- ZIP será verificado quanto à integridade e conteúdo.
- Ainda não existe confirmação de compilação real nesta máquina; é necessário executar o workflow Codemagic para confirmar o APK/AAB.
