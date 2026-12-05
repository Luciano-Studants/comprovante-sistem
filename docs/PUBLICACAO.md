# Publicar a Caderneta e deixar pronta para uso (passo a passo)

Siga na ordem. Tempo total: cerca de 40 minutos. Você precisa de um computador (Windows, Mac ou Linux) para os passos 1 e 2.

## Antes de começar
- Conta no GitHub com acesso ao repositório `Luciano-Studants/comprovante-sistem`.
- Java 17 ou mais novo instalado no computador (para o comando `keytool`). Teste: abra o terminal e digite `keytool -help`. Se não existir, instale o "Temurin 17" (adoptium.net).
- **Faça um backup dos dados da versão de teste** (no app: Mais > Backup e restauração). Você vai trocar a versão de teste pela versão oficial, e o backup traz os dados junto.

## Passo 1 — Criar a chave de assinatura (uma única vez na vida)
A chave é o "RG" do app: sem ela, o celular recusa atualizações. Não pode ser trocada depois.

1. Crie uma pasta (ex.: `caderneta-chave`) e abra o terminal dentro dela.
2. Rode:
   `keytool -genkeypair -v -keystore release.jks -alias caderneta -keyalg RSA -keysize 2048 -validity 10000`
3. Escolha uma senha forte (use a mesma para o arquivo e para a chave quando perguntar) e **anote**. Nome, cidade etc. podem ser preenchidos livremente.
4. **Guarde `release.jks` e a senha em pelo menos dois lugares seguros** (pendrive e e-mail para você mesma / gerenciador de senhas). **Nunca coloque no GitHub.**

## Passo 2 — Cadastrar os segredos no GitHub
1. Gere o texto do arquivo:
   - Mac/Linux: `base64 -w0 release.jks` (no Mac: `base64 -i release.jks`)
   - Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.jks"))`
   Copie todo o texto que aparecer (é uma linha longa).
2. No GitHub, abra o repositório > **Settings** > **Secrets and variables** > **Actions** > **New repository secret**.
3. Crie quatro segredos (nome exatamente assim):
   | Nome | Valor |
   |---|---|
   | `KEYSTORE_BASE64` | o texto longo do item 1 |
   | `KEYSTORE_PASSWORD` | a senha do passo 1 |
   | `KEY_ALIAS` | `caderneta` |
   | `KEY_PASSWORD` | a mesma senha |
   | `SUPABASE_URL` | Project URL do Supabase (veja `docs/SUPABASE.md`, faça esse guia **antes** da tag) |
   | `SUPABASE_ANON_KEY` | chave anon public do Supabase |

## Passo 3 — Levar a versão fechada para a branch principal
1. No GitHub: **Pull requests** > **New pull request** > base: `main`, compare: `dev` > **Create pull request**.
2. Espere o CI (verificação automática) ficar verde e clique **Merge pull request**.

## Passo 4 — Publicar a versão 0.1.0
No terminal, dentro de uma cópia do repositório (`git clone https://github.com/Luciano-Studants/comprovante-sistem.git`):
```
git checkout main
git pull
git tag v0.1.0
git push origin v0.1.0
```
> Não crie o Release pelo botão "Draft a new release" do site: o robô cria o Release sozinho a partir da tag.

1. Abra a aba **Actions** > workflow **Release**. Espere ficar verde (uns 5 minutos). Se ficar vermelho com "Segredo KEYSTORE_BASE64 ausente", volte ao passo 2.
2. Abra **Releases**: deve haver `v0.1.0` com dois arquivos: `ComprovanteSistem-v0.1.0.apk` e `ComprovanteSistem-v0.1.0.apk.sha256`.

## Passo 5 — Instalar no celular
1. No celular, abra a página do Release no navegador e baixe o `.apk`.
2. Se existir a versão de teste instalada: com o backup já feito, **desinstale** a versão de teste (as chaves são diferentes).
3. Abra o `.apk` baixado, permita "instalar apps desconhecidos" para o navegador se o Android pedir, e instale.
4. Se tinha backup: abra o app > crie a senha (passo 6) > Mais > Backup e restauração > Restaurar, e escolha o arquivo `.cdb`.

## Passo 6 — Criar o acesso (login)
Com o Supabase ligado, o login é a **conta online** (e-mail e senha); a senha também fica guardada de forma segura no celular para abrir o app sem internet.
1. Na primeira abertura, informe e-mail e senha (mínimo 8 caracteres) e confirme.
2. Se esquecer a senha: na tela de acesso, toque em **Esqueci a senha** (precisa de internet); um código chega por e-mail. Sem o Supabase ligado, não há recuperação.
3. O app pede a senha ao reabrir, depois de 5 minutos em segundo plano e após o botão "Bloquear o app". Cinco erros seguidos impõem uma espera.
4. Depois: Mais > Dados da loja (nome, telefone, rodapé) e Mais > Personalizar comprovante (logo e cor).

## Passo 7 — Testar o botão de atualização
1. Em Mais > Atualizar o app, toque em **Verificar atualização**. Com só a v0.1.0 publicada, o app deve dizer que está em dia.
2. Para testar de verdade: faça qualquer mudança, crie a tag `v0.1.1` (`git tag v0.1.1 && git push origin v0.1.1`), espere o Release ficar verde e toque de novo. O app mostra as novidades, baixa, confere o SHA-256 e abre o instalador. Os dados continuam.
3. Mensagens possíveis: "Ainda não há nenhuma versão publicada" (nenhum Release público existe, ou o repositório é privado), "Sem conexão com a internet", "O GitHub limitou as consultas" (esperar alguns minutos).
> O repositório precisa ser **público** para o app consultar o Release.

## Passo 8 — Supabase (login online e dados na nuvem)
A versão atual já fala com o Supabase. Siga **`docs/SUPABASE.md`** (cerca de 15 minutos) antes de criar a tag no passo 4, para que o APK já saia com a nuvem ligada. Sem os dois segredos do Supabase, o app funciona normalmente, só que sem a conta online (a tela de acesso volta a ser local).

## Rotina de uso
- Backup toda semana (o app lembra após 15 dias).
- Para publicar melhorias: aumentar a tag (`v0.1.1`, `v0.2.0`...) e o celular se atualiza pelo botão.
- Guardar `release.jks` e a senha para sempre.
