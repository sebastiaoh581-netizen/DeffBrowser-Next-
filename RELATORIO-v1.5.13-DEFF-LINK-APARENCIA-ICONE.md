# Deff Browser A v1.5.13 — DEFF LINK, aparência e ícone

## Alterações
- Adicionada a área DEFF LINK na página inicial e nas Definições.
- Implementada análise de links HTTP/HTTPS para detetar URLs diretos de vídeo/áudio em metadados Open Graph e elementos HTML `video`/`source`.
- Endereços detetados são encaminhados para o gestor de transferências existente, preservando os motores de download já integrados.
- Adicionadas opções para personalizar a cor do fundo e do cabeçalho, com paleta e entrada de código HEX.
- Adicionada opção para repor as cores padrão.
- Cabeçalho e barra de pesquisa ocultos nas páginas de Definições, Aparência e Leitura.
- Ícone fornecido pelo utilizador integrado como ícone da aplicação e marca visual no cabeçalho/página inicial.
- Versão incrementada para 1.5.13 (versionCode 38).

## Limitações conhecidas
- A extração HTML não executa JavaScript da página. Sites que montam o vídeo dinamicamente, exigem autenticação, usam DRM ou não expõem o endereço direto podem não ser detetados.
- A validação Gradle/compilação não foi concluída neste ambiente porque o Gradle Wrapper tentou descarregar Gradle 9.6.0 e a ligação de rede a `services.gradle.org` falhou (`UnknownHostException`).
- Portanto, este pacote passou por verificações estáticas e de integridade do ZIP, mas ainda precisa de compilação no ambiente Android/CI para confirmar o build final.
