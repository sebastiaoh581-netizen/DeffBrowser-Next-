# Deff Browser A 1.5.12 — correção AndroidX Lifecycle

## Diagnóstico
O log da versão 1.5.11 falhou em `:features:browser:compileDebugKotlin` porque o classpath do módulo não conseguia resolver `androidx.lifecycle.LiveData` e `androidx.lifecycle.MutableLiveData`. O código usa essas classes indiretamente através de `AdFilter` (`filter.viewModel.isEnabled`, `filters` e `postValue`).

## Alterações
- Adicionada `androidx.lifecycle:lifecycle-livedata:2.9.4` ao `features/browser/build.gradle`.
- Atualizado `versionName` para `1.5.12` e `versionCode` para `37`.
- Atualizada a indicação de versão do Codemagic e acrescentado este registo ao README.
- Preservadas as alterações de FileProvider da versão 1.5.11.

## Validação
- Dependência declarada diretamente no módulo que compila `MainActivity.kt`.
- ZIP verificado quanto à integridade CRC e estrutura.
- Não foi executado um Build Android completo neste ambiente. O resultado de compilação deve ser confirmado no Codemagic.
