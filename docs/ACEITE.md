# Instalação de teste e roteiro de aceite (Fase 1)

## Instalar a versão de teste (APK de depuração)
1. No GitHub, abra **Actions** → o último run verde do workflow **CI** na branch `dev`.
2. Em **Artifacts**, baixe `app-debug` (zip) e extraia o `.apk`.
3. No celular, permita "instalar apps desconhecidos" para o navegador/gerenciador de arquivos e abra o `.apk`.
4. Versões de teste anteriores ao bloco F devem ser **desinstaladas antes** (o banco mudou; os dados de teste se perdem).
5. Esta versão é de depuração (assinada com a chave de debug do Android): serve para testar, não para uso definitivo.
   A versão assinada para uso real sai pelo Release (`docs/RELEASE.md`).

## Roteiro de aceite
Marque cada item; anote qualquer divergência com o passo em que ocorreu.

**Acesso**
- [ ] Primeira abertura pede e-mail e senha (mín. 8) e confirma; senha curta ou confirmação diferente é recusada.
- [ ] Fechar o app e reabrir pede a senha; senha errada mostra aviso; 5 erros seguidos impõem espera.
- [ ] Deixar o app em segundo plano por mais de 5 min e voltar pede a senha; voltar antes disso não pede.
- [ ] Botão "Bloquear o app" na tela inicial volta à tela de senha.

**Cadastros**
- [ ] Perfil da loja salvo (nome, documento, endereço, rodapé).
- [ ] Cliente criado; telefone repetido mostra alerta de duplicidade.
- [ ] Produto criado; formas de pagamento padrão presentes.

**Venda e financeiro**
- [ ] Venda com 2 itens, desconto no item e desconto geral: totais conferem na mão.
- [ ] Venda em 3 parcelas: soma das parcelas = total (centavos sobrantes nas primeiras).
- [ ] Venda finalizada não pode mais ser editada.
- [ ] Recebimento parcial reduz o saldo; recebimento acima do saldo é recusado.
- [ ] Parcela com data passada aparece como vencida, sem trocar a situação para algo diferente de "parcial/aguardando".
- [ ] Abatimento (crédito) reduz o saldo; ajuste a débito aumenta.
- [ ] Estorno parcial limitado ao valor do recebimento; cancelamento preserva todos os registros.

**Comprovantes e mensagens**
- [ ] Comprovante de venda: abre, mostra loja, itens, parcelas, saldo e "sem valor fiscal".
- [ ] Após um recebimento, novo comprovante cria a versão 2; a versão 1 continua abrindo com os valores antigos.
- [ ] Comprovante de pagamento mostra valor, forma e referência.
- [ ] Compartilhar PDF e PNG (por exemplo, WhatsApp) e salvar PDF/PNG no aparelho; arquivos abrem corretamente.
- [ ] "Quitada" só aparece com saldo zero.
- [ ] Mensagem ao cliente: texto sugerido, editável, copiar e compartilhar; fica registrada como preparada/compartilhada.
- [ ] Histórico do cliente: totais vendido/recebido/em aberto/vencido e indicador conferem com as vendas.


## Login local desligado nos testes

Enquanto o sistema está em teste, o login local está **desligado** (`ConfiguracaoApp.LOGIN_LOCAL = false`): o app abre direto na tela inicial e não há botão "Bloquear o app". Todo o código do login foi mantido; para reativar antes da publicação, mude a chave para `true`. Pule os itens de login/bloqueio do roteiro de aceite enquanto estiver desligado.
