package br.com.comprovantesistem.ui.acesso

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import br.com.comprovantesistem.ui.componentes.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela

@Composable
private fun CampoSenha(valor: String, aoMudar: (String) -> Unit, rotulo: String, erro: String? = null) {
    OutlinedTextField(
        value = valor,
        onValueChange = aoMudar,
        label = { Text(rotulo) },
        isError = erro != null,
        supportingText = erro?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun AcessoScreen(estado: EstadoAcesso, vm: AcessoViewModel) {
    var email by remember { mutableStateOf("") }
    var senha by remember { mutableStateOf("") }
    var confirmacao by remember { mutableStateOf("") }
    val criando = estado.fase == FaseAcesso.CRIAR
    val nuvemVm: br.com.comprovantesistem.ui.nuvem.NuvemViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    val comNuvem = nuvemVm.configurada
    var recuperando by remember { mutableStateOf(false) }

    Tela(if (criando) "Criar acesso" else "Caderneta") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (comNuvem && (criando || recuperando)) {
                Text(
                    if (criando) "Entre com a sua conta para usar a Caderneta. Na primeira vez é preciso internet; depois o app abre mesmo sem conexão."
                    else "Vamos enviar um código para o seu e-mail para você criar uma nova senha.",
                )
                br.com.comprovantesistem.ui.nuvem.FormularioConta(
                    nuvemVm,
                    emailInicial = estado.email.orEmpty(),
                    modoInicial = if (recuperando) br.com.comprovantesistem.ui.nuvem.ModoConta.PEDIR_CODIGO else br.com.comprovantesistem.ui.nuvem.ModoConta.ENTRAR,
                    aoSucesso = { recuperando = false; vm.liberar() },
                )
                if (recuperando) androidx.compose.material3.TextButton(onClick = { recuperando = false }) { Text("Voltar") }
            } else if (criando) {
                Text("Defina o e-mail e a senha do proprietário. Eles ficam apenas neste aparelho; não há recuperação de senha na versão local.")
                CampoTexto(email, { email = it }, "E-mail", estado.erros["email"], KeyboardType.Email)
                CampoSenha(senha, { senha = it }, "Senha (mín. 8 caracteres)", estado.erros["senha"])
                CampoSenha(confirmacao, { confirmacao = it }, "Confirmar senha")
                estado.erros["geral"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = { vm.criar(email, senha, confirmacao) }, modifier = Modifier.fillMaxWidth()) { Text("Criar e entrar") }
            } else {
                estado.email?.let { Text("Acesso de $it") }
                CampoSenha(senha, { senha = it }, "Senha")
                estado.aviso?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(
                    onClick = { vm.entrar(senha); senha = "" },
                    enabled = senha.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Entrar") }
                if (comNuvem) androidx.compose.material3.TextButton(onClick = { recuperando = true }) { Text("Esqueci a senha") }
            }
        }
    }
}
