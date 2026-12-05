package br.com.comprovantesistem.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.com.comprovantesistem.ui.componentes.Card
import br.com.comprovantesistem.ui.componentes.LinhaMenu
import br.com.comprovantesistem.ui.componentes.Tela
import br.com.comprovantesistem.ui.tema.Icones

@Composable
fun MaisScreen(
    onRelatorios: () -> Unit,
    onAvisos: () -> Unit,
    onLoja: () -> Unit,
    onFormas: () -> Unit,
    onPersonalizar: () -> Unit,
    onBackup: () -> Unit,
    onCatalogo: () -> Unit = {},
    onNuvem: () -> Unit = {},
    onAtualizacao: () -> Unit,
    onBloquear: (() -> Unit)? = null,
    prefs: br.com.comprovantesistem.ui.preferencias.PreferenciasViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
) {
    val tamanho by prefs.tamanhoLetra.collectAsStateWithLifecycle()
    val modoTema by prefs.modoTema.collectAsStateWithLifecycle()
    var dialogo by remember { mutableStateOf<String?>(null) }
    Tela(titulo = "Mais") { padding ->
        Column(
            modifier = Modifier.padding(padding).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(modifier = Modifier.padding(0.dp)) {
                Column {
                    LinhaMenu(Icones.Grafico, "Relatórios", "Como foi a semana, o mês, o semestre e o ano", onRelatorios)
                    LinhaMenu(Icones.Sino, "Avisos", "Recomendações para o seu negócio", onAvisos)
                    LinhaMenu(Icones.Pessoa, "Dados da loja", "Nome, telefone, endereço e rodapé", onLoja)
                    LinhaMenu(Icones.Recibo, "Personalizar comprovante", "Logo e cor de fundo do comprovante", onPersonalizar)
                    LinhaMenu(Icones.Caixa, "Nuvem e sincronização", "Conta online e dados guardados na nuvem", onNuvem)
                    LinhaMenu(Icones.Etiqueta, "Catálogo de produtos", "PDF com fotos e preços para enviar", onCatalogo)
                    LinhaMenu(Icones.Caixa, "Backup e restauração", "Guardar uma cópia dos seus dados", onBackup)
                    LinhaMenu(Icones.Dinheiro, "Formas de pagamento", "Dinheiro, Pix, cartão e outras", onFormas)
                    LinhaMenu(Icones.Caderno, "Modo escuro", "Tema: " + br.com.comprovantesistem.data.PreferenciasApp.ROTULOS_TEMA[modoTema]) { dialogo = "tema" }
                    LinhaMenu(Icones.Busca, "Tamanho da letra", br.com.comprovantesistem.data.PreferenciasApp.ROTULOS[tamanho]) { dialogo = "letra" }
                    LinhaMenu(Icones.Caminhao, "Atualizar o app", "Buscar a versão mais nova", onAtualizacao)
                    LinhaMenu(Icones.Ajuda, "Ajuda", "Como usar a Caderneta") { dialogo = "ajuda" }
                    LinhaMenu(Icones.Caderno, "Sobre", "Caderneta") { dialogo = "sobre" }
                }
            }
            onBloquear?.let { LinhaMenuCard("Bloquear o app", it) }
        }
    }
    dialogo?.let { qual ->
        AlertDialog(
            onDismissRequest = { dialogo = null },
            title = { Text(when (qual) { "ajuda" -> "Ajuda"; "letra" -> "Tamanho da letra"; "tema" -> "Modo escuro"; else -> "Sobre" }) },
            text = {
                if (qual == "tema") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        br.com.comprovantesistem.data.PreferenciasApp.ROTULOS_TEMA.forEachIndexed { i, rotulo ->
                            br.com.comprovantesistem.ui.componentes.ChipFiltro(rotulo, modoTema == i) { prefs.definirModoTema(i) }
                        }
                        Text("O modo escuro deixa a tela mais confortável à noite e gasta menos bateria.")
                    }
                } else if (qual == "letra") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        br.com.comprovantesistem.data.PreferenciasApp.ROTULOS.forEachIndexed { i, rotulo ->
                            br.com.comprovantesistem.ui.componentes.ChipFiltro(rotulo, tamanho == i) { prefs.definirTamanhoLetra(i) }
                        }
                        Text("Exemplo: Caderneta — suas vendas e contas em dia.")
                    }
                } else Text(
                    if (qual == "ajuda") {
                        "Use os botões grandes da tela Início: Vender, Receber, Pagar uma conta e Comprar mercadoria. " +
                            "Em cada tela, o botão \"?\" no alto explica o que fazer. Seus dados ficam guardados só neste celular."
                    } else {
                        "Caderneta — controle de vendas, recebimentos, gastos e preços para o seu negócio. Funciona sem internet."
                    },
                )
            },
            confirmButton = { TextButton(onClick = { dialogo = null }) { Text("Entendi") } },
        )
    }
}

@Composable
private fun LinhaMenuCard(titulo: String, aoClicar: () -> Unit) {
    Card(modifier = Modifier.padding(0.dp)) { LinhaMenu(Icones.Voltar, titulo, null, aoClicar) }
}
