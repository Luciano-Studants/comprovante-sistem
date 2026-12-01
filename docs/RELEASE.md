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
