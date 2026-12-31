# DEFF Browser A 1.5.10 — correção de strings Kotlin no AdBlock

## Causa do Build falhado
O compilador Kotlin interpretava os marcadores ABP `$script`, `$domain` e `$unknown-option` em strings de testes como interpolação de variáveis Kotlin. Isso provocava referências não resolvidas, começando por `script`.

## Correção
Os três marcadores literais foram escapados como `\$script`, `\$domain` e `\$unknown-option` no ficheiro `engines/adblock/src/test/java/com/deff/browsera/engines/adblock/AdblockFilterEngineTest.kt`.

A versão Android foi incrementada para 1.5.10 / versionCode 35.

## Limites da validação
Foi feita inspeção estática das ocorrências e validação da integridade do ZIP. O Build Android completo no Codemagic ainda precisa de ser executado para confirmar a compilação e o empacotamento.
