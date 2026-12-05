package br.com.comprovantesistem.ui.nuvem

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Cores

@Composable
private fun Senha(valor: String, aoMudar: (String) -> Unit, rotulo: String) {
    OutlinedTextField(
        value = valor, onValueChange = aoMudar, label = { Text(rotulo) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Entrar, criar conta ou recuperar a senha. Usado na abertura do app e em Mais > Nuvem. */
@Composable
fun FormularioConta(vm: NuvemViewModel, emailInicial: String = "", modoInicial: ModoConta = ModoConta.ENTRAR, aoSucesso: () -> Unit) {
    val c by vm.conta.collectAsStateWithLifecycle()
    var email by remember { mutableStateOf(emailInicial) }
    var senha by remember { mutableStateOf("") }
    var confirmacao by remember { mutableStateOf("") }
    var codigo by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(modoInicial) { if (modoInicial != ModoConta.ENTRAR) vm.mudarModo(modoInicial) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        CampoTexto(email, { email = it }, "E-mail", null, KeyboardType.Email)
        when (c.modo) {
            ModoConta.ENTRAR -> {
                Senha(senha, { senha = it }, "Senha")
                Button(onClick = { vm.entrar(email, senha, aoSucesso) }, enabled = !c.ocupado, modifier = Modifier.fillMaxWidth()) {
                    Text(if (c.ocupado) "Entrando..." else "Entrar")
                }
                TextButton(onClick = { vm.mudarModo(ModoConta.CRIAR) }) { Text("Ainda não tenho conta: criar") }
                TextButton(onClick = { vm.mudarModo(ModoConta.PEDIR_CODIGO) }) { Text("Esqueci a senha") }
            }
            ModoConta.CRIAR -> {
                Senha(senha, { senha = it }, "Senha (mín. 8 caracteres)")
                Senha(confirmacao, { confirmacao = it }, "Confirmar senha")
                Button(onClick = { vm.criar(email, senha, confirmacao, aoSucesso) }, enabled = !c.ocupado, modifier = Modifier.fillMaxWidth()) {
                    Text(if (c.ocupado) "Criando..." else "Criar conta e entrar")
                }
                TextButton(onClick = { vm.mudarModo(ModoConta.ENTRAR) }) { Text("Já tenho conta: entrar") }
            }
            ModoConta.PEDIR_CODIGO -> {
                Text("Vamos enviar um código de 6 dígitos para o seu e-mail.", color = Cores.TextoSecundario)
                Button(onClick = { vm.pedirCodigo(email) }, enabled = !c.ocupado, modifier = Modifier.fillMaxWidth()) {
                    Text(if (c.ocupado) "Enviando..." else "Enviar código")
                }
                TextButton(onClick = { vm.mudarModo(ModoConta.ENTRAR) }) { Text("Voltar") }
            }
            ModoConta.DIGITAR_CODIGO -> {
                CampoTexto(codigo, { codigo = it }, "Código do e-mail", null, KeyboardType.Number)
                Senha(senha, { senha = it }, "Nova senha (mín. 8 caracteres)")
                Button(onClick = { vm.redefinir(email, codigo, senha, aoSucesso) }, enabled = !c.ocupado, modifier = Modifier.fillMaxWidth()) {
                    Text(if (c.ocupado) "Salvando..." else "Trocar a senha e entrar")
                }
                TextButton(onClick = { vm.mudarModo(ModoConta.ENTRAR) }) { Text("Voltar") }
            }
        }
        c.info?.let { Text(it, color = Cores.Verde) }
        c.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
fun NuvemScreen(onVoltar: () -> Unit, vm: NuvemViewModel = hiltViewModel()) {
    val conectado by vm.conectado.collectAsStateWithLifecycle()
    val email by vm.email.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    Tela(
        "Nuvem e sincronização", onVoltar,
        ajuda = "Com a conta, seus dados ficam guardados também na nuvem. O app continua funcionando sem internet e envia tudo quando a conexão voltar.",
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!vm.configurada) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("Esta versão do app foi gerada sem a nuvem ligada. Ela funciona normalmente neste aparelho.", modifier = Modifier.padding(18.dp))
                }
            } else if (!conectado) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Entrar na nuvem", style = MaterialTheme.typography.titleMedium)
                        Text("Use o mesmo e-mail e a mesma senha em todos os aparelhos. Os dados que já estão neste aparelho serão enviados.", color = Cores.TextoSecundario)
                        FormularioConta(vm) {}
                    }
                }
            } else {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Conectada como", style = MaterialTheme.typography.labelMedium, color = Cores.TextoSecundario)
                        Text(email.orEmpty(), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (sync.ultimaEm > 0) "Última sincronização: " + java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale("pt", "BR")).format(java.util.Date(sync.ultimaEm))
                            else "Ainda não sincronizou.",
                        )
                        if (sync.ultimaEm > 0 && sync.erro == null && !sync.sincronizando) {
                            Text("Enviadas: ${sync.enviadas} · Recebidas: ${sync.recebidas}", color = Cores.TextoSecundario)
                        }
                        sync.erro?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Button(onClick = vm::sincronizarAgora, enabled = !sync.sincronizando, modifier = Modifier.fillMaxWidth()) {
                            Text(if (sync.sincronizando) "Sincronizando..." else "Sincronizar agora")
                        }
                        Text(
                            "A sincronização também acontece sozinha depois de cada alteração e a cada poucos minutos, quando há internet.",
                            style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario,
                        )
                    }
                }
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Sair da conta", style = MaterialTheme.typography.titleSmall)
                        Text("Os dados continuam neste aparelho e na nuvem. Só deixa de sincronizar até você entrar de novo.", style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
                        TextButton(onClick = vm::sair) { Text("Sair da conta da nuvem") }
                    }
                }
            }
        }
    }
}
