> **Nota de versão:** Este documento contém registos históricos anteriores à migração Chromium v1.3.0. Para o estado atual, consultar `README.md` e `RELATORIO-MIGRACAO-CHROMIUM-v1.3.0.md`.

# Deff Browser A — Arquitetura modular v1.1

## Módulos Gradle

| Módulo | Responsabilidade | Implementação |
|---|---|---|
| `:app` | Aplicação Android e manifesto base | Identidade, permissões, tema e `FileProvider` |
| `:features:browser` | Interface e fluxo principal do navegador | `MainActivity`, navegação, separadores, histórico, favoritos, downloads e centro de mídia |
| `:core:common` | Regras comuns | Resolução de endereços e pesquisas |
| `:core:storage` | Persistência local | Fachada de preferências do browser |
| `:core:browser-engine` | Motor e ciclo de vida das tabs | `DeffGeckoRuntime`, `GeckoBrowserTab` |
| `:engines:security` | Segurança de navegação | Esquemas web permitidos e política de redirecionamento |
| `:engines:adblock` | Bloqueio por domínio | Correspondência exata/subdomínios e normalização |
| `:engines:media` | Classificação de recursos | Imagem, áudio, vídeo e ficheiro |
| `:features:downloads` | Transferências | `ResumableTransferManager` |
| `:features:privacy` | Navegação privada | `PrivateBrowsingActivity`, `PrivateSessionFactory` e manifesto do recurso |

## Dependências

O módulo `app` é a casca Android e depende de `:features:browser`. O recurso browser compõe os serviços. Os módulos de motor e domínio não dependem das Activities. O motor GeckoView é compartilhado pelo browser normal e pelo modo privado; as sessões continuam distintas. O gestor de transferências está separado da UI e mantém o callback de atualização.

## Correções desta versão

- O GeckoView 162 exige Android API minor 37.2. Todos os módulos Android usam `compileSdk 37` e `compileSdkMinor 2` (não `compileSdkExtension`). A toolchain é AGP 9.4.1, Gradle 9.6.0 e KGP 2.5.0.
- `readHttpText()` e `copyHttpTo()` foram simplificados, removendo `apply` e cadeias de safe-call/`takeIf`/`let` que disparavam o erro interno do backend Kotlin reportado.
- Endereço/pesquisa, armazenamento de preferências, política de navegação, bloqueio por domínio, classificação de mídia e criação de sessão privada foram extraídos e ligados à aplicação.
- Foram adicionados testes unitários focados aos módulos comuns, segurança, adblock e mídia.

## Limites atuais

A apresentação do browser está isolada em `:features:browser`; os ecrãs internos ainda são coordenados pela `MainActivity` e podem ser extraídos em subfeatures independentes numa fase posterior, sem reescrever a interface funcional de uma só vez. O adblock continua baseado em domínios, não num parser completo EasyList. Captura de mídia e downloads continuam sujeitos às limitações dos sites, do motor e de conteúdo protegido.

## Verificação

Foi feita verificação estrutural e de referências. A compilação Gradle real e os testes Android ainda precisam de ser executados no Codemagic; este ambiente não dispõe de Android SDK configurado.


## Atualização v1.2.0 — gestão de capturas e desempenho

- `engines/media/MediaCaptureCoordinator.kt`: limita a análise automática a uma ocorrência por URL e separador; utiliza referências fracas para não reter separadores fechados.
- `engines/media/MediaCaptureEngineRouter.kt`: seleciona a via de transferência direta, HLS VOD ou identificação DASH.
- A transferência HLS continua no `features/downloads/ResumableTransferManager.kt`.
- DASH é reconhecido, mas ainda não existe reconstrução/transferência DASH nesta versão.
- A análise automática fica desativada por padrão; o utilizador pode ativá-la em Definições ou iniciar uma análise manual.
- A WebExtension já não mantém um ciclo de polling permanente. As alterações do DOM são agrupadas com debounce e cada análise tem um limite de 250 recursos reportados.


## Revisão 1.3.0 — migração Chromium

A partir da revisão 1.3.0, o motor de navegação deixa de ser GeckoView e passa a utilizar Android System WebView (Chromium). O módulo `core:browser-engine` contém `BrowserTab`, baseado em `android.webkit.WebView`. Foram removidas as dependências e os fontes GeckoView, bem como a extensão WebExtension específica. O modo privado é executado em processo separado e utiliza `WebView.setDataDirectorySuffix("deff_private")` em Android 9 ou superior.

O gestor de transferências mantém HTTP/HTTPS com retoma Range e agora limita a três tarefas concorrentes. Os downloads disparados pelo WebView encaminham User-Agent, Referer e cookies da sessão. O Explorador de ficheiros usa Storage Access Framework e FileProvider.

Ainda não implementados: BitTorrent/aria2 nativo, segmentação HTTP paralela por ficheiro, DASH e serviço foreground persistente. A compilação deve ser confirmada no Codemagic; o ambiente desta revisão não conseguiu descarregar Gradle por falha DNS.
