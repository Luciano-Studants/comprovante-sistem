# Como publicar uma atualização

O app é atualizado pelo próprio celular a partir dos Releases deste repositório.

## Configuração única (segredos de assinatura)

1. Gerar o keystore **uma única vez** e guardar um backup seguro fora do repositório:
   `keytool -genkeypair -v -keystore release.jks -alias comprovante -keyalg RSA -keysize 2048 -validity 10000`
2. Em *Settings → Secrets and variables → Actions*, criar:
   - `KEYSTORE_BASE64`: conteúdo de `base64 -w0 release.jks`
   - `KEYSTORE_PASSWORD`
   - `KEY_ALIAS` (ex.: `comprovante`)
   - `KEY_PASSWORD`

> Perder ou trocar essa chave impede atualizações sobre o app instalado.

## Publicar

```
git tag v0.1.0
git push origin v0.1.0
```

O workflow `Release` compila, assina e cria o Release com o APK e o arquivo `.sha256`.

## Atualização pelo app (como funciona)
- Em *Atualização do app*, o app consulta o último Release **público** deste repositório e compara a versão da tag (`v0.2.0`) com a instalada.
- Só oferece a atualização se o Release tiver o `.apk` e o `.apk.sha256` (gerados pelo workflow). O APK baixado é conferido pelo SHA-256 antes de a instalação ser oferecida.
- O Android só aceita a atualização se o APK for assinado com **a mesma chave** do app instalado. A versão de teste (debug) e a versão de Release têm chaves diferentes: para trocar de uma pela outra é preciso desinstalar (os dados locais se perdem).
- Cada tag nova precisa ser maior que a anterior (o `versionCode` vem do número do run, sempre crescente).

## Alterar o banco de dados sem perder dados
1. Aumentar `AppDatabase.VERSAO` e ajustar as entidades.
2. Escrever a `Migration(N, N+1)` em `data/local/Migracoes.kt`.
3. Rodar o build (gera `app/schemas/.../N+1.json`) e fazer commit desse arquivo junto.
O teste `MigracoesTest` falha no CI se faltar o schema ou a migração.
