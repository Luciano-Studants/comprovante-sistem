package br.com.comprovantesistem.ui.clientes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import br.com.comprovantesistem.ui.componentes.Button
import br.com.comprovantesistem.ui.componentes.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import br.com.comprovantesistem.domain.validacao.Telefone
import br.com.comprovantesistem.ui.componentes.CampoTexto
import br.com.comprovantesistem.ui.componentes.Tela

@Composable
fun ClientesScreen(
    onVoltar: () -> Unit,
    onNovo: () -> Unit,
    onAbrir: (String) -> Unit,
    vm: ClientesViewModel = hiltViewModel(),
) {
    val termo by vm.termo.collectAsStateWithLifecycle()
    val clientes by vm.clientes.collectAsStateWithLifecycle()
    Tela(
        titulo = "Clientes",
        onVoltar = onVoltar,
        acoes = { TextButton(onClick = onNovo) { Text("Novo") } },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            CampoTexto(
                valor = termo,
                aoMudar = { vm.termo.value = it },
                rotulo = "Buscar por nome ou telefone",
                modifier = Modifier.fillMaxWidth().padding(16.dp),
            )
            if (clientes.isEmpty()) {
                Text("Nenhum cliente encontrado.", modifier = Modifier.padding(16.dp))
            }
            LazyColumn {
                items(clientes, key = { it.id }) { c ->
                    ListItem(
                        headlineContent = { Text(c.nome) },
                        supportingContent = {
                            Text(Telefone.formatar(c.telefone) + if (c.ativo) "" else " · inativo")
                        },
                        modifier = Modifier.clickable { onAbrir(c.id) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun ClienteFormScreen(
    onVoltar: () -> Unit,
    onHistorico: (String) -> Unit = {},
    vm: ClienteFormViewModel = hiltViewModel(),
) {
    val e by vm.estado.collectAsStateWithLifecycle()
    LaunchedEffect(e.salvo) { if (e.salvo) onVoltar() }

    Tela(if (e.id == null) "Novo cliente" else "Editar cliente", onVoltar) { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CampoTexto(e.form.nome, { v -> vm.alterar { it.copy(nome = v) } }, "Nome completo *", e.erros["nome"])
            CampoTexto(
                e.form.telefone, { v -> vm.alterar { it.copy(telefone = v) } }, "Telefone (com DDD) *",
                e.erros["telefone"], KeyboardType.Phone,
            )
            CampoTexto(
                e.form.email, { v -> vm.alterar { it.copy(email = v) } }, "E-mail",
                e.erros["email"], KeyboardType.Email,
            )
            CampoTexto(
                e.form.cpf, { v -> vm.alterar { it.copy(cpf = v) } }, "CPF",
                e.erros["cpf"], KeyboardType.Number,
            )
            CampoTexto(e.form.endereco, { v -> vm.alterar { it.copy(endereco = v) } }, "Endereço", linhas = 2)
            CampoTexto(e.form.observacoes, { v -> vm.alterar { it.copy(observacoes = v) } }, "Observações", linhas = 3)
            if (e.id != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Switch(checked = e.form.ativo, onCheckedChange = { v -> vm.alterar { it.copy(ativo = v) } })
                    Text(if (e.form.ativo) "Cliente ativo" else "Cliente inativo (histórico preservado)")
                }
            }
            Button(onClick = { vm.salvar() }, modifier = Modifier.fillMaxWidth()) { Text("Salvar") }
            e.id?.let { cid ->
                OutlinedButton(onClick = { onHistorico(cid) }, modifier = Modifier.fillMaxWidth()) { Text("Histórico do cliente") }
            }
        }
    }

    if (e.duplicados.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = vm::descartarAlerta,
            title = { Text("Possível cliente duplicado") },
            text = {
                Text(
                    "Já existe cliente com este telefone: " + e.duplicados.joinToString { it.nome } +
                        ". Deseja salvar mesmo assim?",
                )
            },
            confirmButton = { TextButton(onClick = { vm.salvar(ignorarDuplicidade = true) }) { Text("Salvar mesmo assim") } },
            dismissButton = { TextButton(onClick = vm::descartarAlerta) { Text("Revisar") } },
        )
    }
}
