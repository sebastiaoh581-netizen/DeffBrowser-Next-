# DEFF Browser A 1.5.9 — correção da dependência AdblockAndroid

O Build 1.5.8 falhou ao resolver `com.github.Edsuns.AdblockAndroid:ad-filter:1.0`.

A referência foi substituída por uma versão fixada no commit `2d819aed055e77d3538d00016a1ff7a359251a25` do fork `plateaukao/AdblockAndroid`, que contém atualizações de compatibilidade para ferramentas Android mais recentes. A coordenada usa o formato multi-módulo do JitPack (`grupo:artefacto:versão`).

Repositório JitPack já está configurado em `settings.gradle`.

**Importante:** esta correção resolve a coordenada inválida/indisponível do artefacto original como tentativa de substituição, mas a resolução do novo artefacto e a compilação Android ainda precisam de ser confirmadas no Codemagic. O fork tem alterações próprias; validar API e ABI ARM64 no Build.
