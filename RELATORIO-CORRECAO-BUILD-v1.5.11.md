# Deff Browser A 1.5.11 — correção do Manifest merger

## Causa confirmada no log 1.5.10
O manifesto da aplicação declarava `androidx.core.content.FileProvider` duas vezes, enquanto Downpour 0.13.0 também declara a mesma classe. O Manifest Merger agrupou as declarações pela classe do provider e encontrou conflito nos atributos `android:authorities` e `android.support.FILE_PROVIDER_PATHS`.

## Alterações
- O provider da aplicação passou a usar a subclasse `com.deff.browsera.DeffFileProvider`, mantendo a autoridade `${applicationId}.fileprovider` e `@xml/file_paths`.
- Removida a segunda declaração Downpour do manifesto da aplicação. A declaração própria fornecida pela biblioteca Downpour fica preservada no manifesto final, com a sua autoridade e os seus caminhos.
- Atualizados `versionName` para `1.5.11`, `versionCode` para `36` e a indicação do Codemagic.

## Validação e limites
- O log 1.5.10 confirma que o Kotlin compilou e que os testes unitários iniciaram; a falha fatal ocorreu em `:app:processDebugMainManifest`.
- XML do manifesto será validado localmente e o ZIP será verificado por CRC.
- Não foi executado um Build Android completo neste ambiente. O sucesso final depende da execução do Codemagic.
