> **Nota de versão:** Este documento contém registos históricos anteriores à migração Chromium v1.3.0. Para o estado atual, consultar `README.md` e `RELATORIO-MIGRACAO-CHROMIUM-v1.3.0.md`.

# Migração do Deff Browser para Deff Browser A

## Identidade

- Application ID e namespace: `com.deff.browsera`.
- Nome da aplicação: Deff Browser A.
- Versão declarada: 1.0.0.

## Motor GeckoView

A arquitetura atual substitui o motor anterior por GeckoView. Cada separador normal é um `GeckoBrowserTab`, com um `GeckoView` e uma `GeckoSession`. Todos partilham o runtime normal; as sessões não ativas são marcadas como inativas. O modo privado usa uma `GeckoSession` com `usePrivateMode(true)` dentro do runtime único do processo.

## Proteção de navegação

Navegações automáticas entre domínios são intercetadas pelo `GeckoSession.NavigationDelegate`. Redirecionamentos HTTP cross-domain pedem confirmação, enquanto cliques explícitos em ligações externas são permitidos.

## Funcionalidades integradas

- WebExtension local para pedidos de bloqueio de publicidade/rastreadores, detecção de multimédia e modo de leitura.
- Histórico e favoritos locais da aplicação.
- Transferências HTTP/HTTPS com pausa/retoma por Range e gestor HLS VOD legado.
- Fullscreen GeckoView e gestão de novas janelas através de delegados Gecko.

## Limitações técnicas

- A fila de transferências usa o cliente HTTP interno e não herda cookies do perfil Gecko. Conteúdo autenticado pode não ser transferido.
- HLS é limitado a playlists VOD não encriptadas e formatos simples validados; DASH é detetado, mas ainda não é reconstruído.
- A deteção multimédia não contorna DRM, autenticação, paywalls ou controlos de acesso.
- O bloqueio de publicidade não é universal.

## Validação

A dependência GeckoView, repositório Mozilla, fontes, manifest e extensão local foram integrados. O ZIP é verificado estruturalmente. A compilação Android e testes em dispositivo precisam de ser executados no ambiente de build com Android SDK e acesso à rede; não se afirma que a APK foi compilada/testada.
