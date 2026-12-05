# Ligar a Caderneta ao Supabase (login online + dados na nuvem)

Como funciona: o app continua guardando tudo no celular (funciona sem internet). Com a conta online, cada alteração é enviada ao Supabase quando há internet, e outro aparelho com a mesma conta recebe os mesmos dados. Mesmo padrão do Rotina Noturna: e-mail e senha no Supabase, dados na nuvem, login que fica salvo.

## 1. Criar o projeto
1. Entre em supabase.com e crie a conta (pode ser com o GitHub).
2. **New project**: nome `caderneta`, região **South America (São Paulo)**, crie uma senha do banco e **guarde** (não é usada no app).
3. Espere o projeto ficar pronto (1 a 2 minutos).

## 2. Criar a tabela de dados
1. Menu **SQL Editor** > **New query**.
2. Cole todo o conteúdo do arquivo `supabase/schema.sql` do repositório e clique em **Run**. Deve aparecer "Success". Pode rodar de novo sem problema.
3. O arquivo cria a tabela `sync_rows` com regras de segurança: cada pessoa só enxerga e grava as próprias linhas, e ninguém consegue apagar.

## 3. Ajustar o login por e-mail
1. **Authentication** > **Sign In / Providers** (ou "Providers") > **Email**: deixe ligado.
2. Desligue **Confirm email** para a conta já entrar logo depois de criada (como no Rotina Noturna). Se preferir manter ligado, o app avisa para abrir o link do e-mail e depois entrar.
3. **E-mails de recuperação (opcional, pode pular agora):** o Supabase só deixa editar os modelos de e-mail depois de configurar um **SMTP próprio** (aviso "Set up custom SMTP to edit templates" na tela Authentication > Emails). Sem isso, o e-mail padrão não traz o código que o app pede, e o envio padrão do Supabase é limitado (poucos e-mails por hora, só para membros da organização). Por isso, **o "Esqueci a senha" por e-mail só funciona depois de configurar o SMTP** e trocar o modelo **Reset password** para:
   ```
   <h2>Nova senha da Caderneta</h2>
   <p>Digite este código no app: <b>{{ .Token }}</b></p>
   ```
   Entrar e criar conta funcionam normalmente sem isso (com "Confirm email" desligado, nenhum e-mail é necessário).
   - Enquanto o SMTP não estiver pronto, se alguém esquecer a senha, no Supabase abra **SQL Editor** e rode (trocando e-mail e senha nova): `update auth.users set encrypted_password = crypt('NOVA_SENHA_AQUI', gen_salt('bf')) where email = 'email@da.conta';`. Depois entre no app com a nova senha.

## 4. Copiar as chaves
1. **Project Settings** (engrenagem) > **API** (ou **API Keys**).
2. Em **API Keys**, copie a **Publishable key** (`sb_publishable_...`; em projetos mais antigos pode ser a chave `anon` `eyJ...`, que também serve). A **Project URL** é `https://` + o código do projeto + `.supabase.co` (o código aparece na barra de endereço do dashboard, depois de `/project/`; também está em Project Settings > General / Data API).
3. **Nunca** use a chave `service_role` / secret: ela dá acesso total e não pode ir para o app nem para o GitHub.

## 5. Cadastrar no GitHub
Repositório > **Settings** > **Secrets and variables** > **Actions** > **New repository secret**:

| Nome | Valor |
|---|---|
| `SUPABASE_URL` | a Project URL |
| `SUPABASE_ANON_KEY` | a chave anon public |

A chave anon é pública por desenho; quem protege os dados são as regras do passo 2.

## 6. Gerar o app e usar
1. Gere um APK novo: crie uma tag (`git tag v0.1.1 && git push origin v0.1.1`) ou baixe o `app-debug` de um novo run do CI na branch `dev`. Os segredos entram na compilação.
2. Instale por cima. Na tela de acesso aparece **Entrar na Caderneta** (entrar / criar conta / esqueci a senha). Primeira vez: é preciso internet.
3. Quem já usava a versão local: em **Mais > Nuvem e sincronização**, entre ou crie a conta; tudo que já está no celular é enviado.
4. Para conferir: no Supabase, **Table Editor** > `sync_rows` deve mostrar as linhas (clientes, produtos, vendas...).
5. Segundo aparelho: instale o app, entre com o mesmo e-mail e senha; os dados chegam em seguida.

## O que acontece no dia a dia
- Abre sem internet: usa a senha salva no aparelho. Sincroniza sozinha quando a internet volta (a cada alteração e a cada ~2 minutos).
- Conflito (mesma linha mudada nos dois aparelhos antes de sincronizar): vale a última alteração enviada; o que foi mudado neste aparelho e ainda não enviado vence aqui.
- Sair da conta (Mais > Nuvem) não apaga dados.
- **Ainda não vão para a nuvem:** fotos dos produtos, logo do comprovante, tamanho da letra e modo escuro (ficam no aparelho). O backup `.cdb` continua útil.
- Dados apagados só em rascunhos locais não se propagam (os registros financeiros nunca são apagados, só cancelados).
