package br.com.comprovantesistem.ui.navegacao

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.com.comprovantesistem.ui.atualizacao.AtualizacaoScreen
import br.com.comprovantesistem.ui.clientes.ClienteFormScreen
import br.com.comprovantesistem.ui.compras.CompraFormScreen
import br.com.comprovantesistem.ui.compras.ComprasScreen
import br.com.comprovantesistem.ui.compras.ProdutoCustosScreen
import br.com.comprovantesistem.ui.comprovante.ComprovanteScreen
import br.com.comprovantesistem.ui.formas.FormasPagamentoScreen
import br.com.comprovantesistem.ui.historico.ClienteHistoricoScreen
import br.com.comprovantesistem.ui.gastos.GastoFormScreen
import br.com.comprovantesistem.ui.gastos.GastosScreen
import br.com.comprovantesistem.ui.home.HomeScreen
import br.com.comprovantesistem.ui.precificacao.ParametrosPrecificacaoScreen
import br.com.comprovantesistem.ui.precificacao.PrecificacaoScreen
import br.com.comprovantesistem.ui.caixa.MetaCaixaScreen
import br.com.comprovantesistem.ui.relatorios.RelatoriosScreen
import br.com.comprovantesistem.ui.alertas.AlertasScreen
import br.com.comprovantesistem.ui.loja.LojaPerfilScreen
import br.com.comprovantesistem.ui.comprovante.PersonalizarComprovanteScreen
import br.com.comprovantesistem.ui.produtos.ProdutoFormScreen
import br.com.comprovantesistem.ui.vendas.VendaDetalheScreen
import br.com.comprovantesistem.ui.vendas.VendaFormScreen
import br.com.comprovantesistem.ui.vendas.VendasHubScreen
import br.com.comprovantesistem.ui.vendas.ReceberQuemScreen
import br.com.comprovantesistem.ui.vendas.ReceberRegistrarScreen
import br.com.comprovantesistem.ui.home.DinheiroScreen
import br.com.comprovantesistem.ui.home.MaisScreen
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavGraph.Companion.findStartDestination

@Composable
fun AppNavigation(onBloquear: (() -> Unit)? = null) {
    val nav = rememberNavController()
    val argId = listOf(
        navArgument("id") {
            type = NavType.StringType
            nullable = true
            defaultValue = null
        },
    )
    val entrada by nav.currentBackStackEntryAsState()
    val rotaAtual = entrada?.destination?.route
    val naBarra = Aba.entries.any { it.rota == rotaAtual }
    Scaffold(
        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (naBarra) {
                BarraInferior(rotaAtual) { aba ->
                    nav.navigate(if (aba == Aba.VENDAS) "vendas?filtro=todas" else aba.rota) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        },
    ) { pad ->
    NavHost(navController = nav, startDestination = "home", modifier = Modifier.padding(pad).consumeWindowInsets(pad)) {
        composable("home") {
            HomeScreen(
                onVender = { nav.navigate("vendas/form") },
                onReceber = { nav.navigate("receber") },
                onPagarConta = { nav.navigate("gastos/form") },
                onComprar = { nav.navigate("compras/form") },
                onAvisos = { nav.navigate("alertas") },
                onRelatorios = { nav.navigate("relatorios") },
                onBackup = { nav.navigate("backup") },
                onMetaCaixa = { nav.navigate("meta-caixa") },
            )
        }
        composable("dinheiro") {
            DinheiroScreen(
                onAReceber = { nav.navigate("receber") },
                onAPagar = { nav.navigate("gastos") },
                onCompras = { nav.navigate("compras") },
                onPrecoDeVenda = { nav.navigate("precificacao") },
                onMetaCaixa = { nav.navigate("meta-caixa") },
            )
        }
        composable("mais") {
            MaisScreen(
                onRelatorios = { nav.navigate("relatorios") },
                onAvisos = { nav.navigate("alertas") },
                onLoja = { nav.navigate("loja") },
                onFormas = { nav.navigate("formas") },
                onPersonalizar = { nav.navigate("personalizar-comprovante") },
                onBackup = { nav.navigate("backup") },
                onCatalogo = { nav.navigate("catalogo") },
                onNuvem = { nav.navigate("nuvem") },
                onAtualizacao = { nav.navigate("atualizacao") },
                onBloquear = onBloquear,
            )
        }
        composable(
            "vendas?filtro={filtro}",
            arguments = listOf(navArgument("filtro") { type = NavType.StringType; defaultValue = "todas" }),
        ) { entry ->
            VendasHubScreen(
                filtroInicial = entry.arguments?.getString("filtro") ?: "todas",
                onNovaVenda = { nav.navigate("vendas/form") },
                onAbrirRascunho = { id -> nav.navigate("vendas/form?id=$id") },
                onAbrirDetalhe = { id -> nav.navigate("vendas/detalhe/$id") },
                onNovoCliente = { nav.navigate("clientes/form") },
                onAbrirCliente = { id -> nav.navigate("clientes/historico/$id") },
                onNovoProduto = { nav.navigate("produtos/form") },
                onAbrirProduto = { id -> nav.navigate("produtos/form?id=$id") },
            )
        }
        composable(
            "vendas/form?id={id}&cliente={cliente}",
            arguments = argId + listOf(navArgument("cliente") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) {
            VendaFormScreen(
                onVoltar = { nav.popBackStack() },
                onDetalhe = { id -> nav.navigate("vendas/detalhe/$id") },
                onNovoCliente = { nav.navigate("clientes/form") },
                onInicio = { nav.popBackStack("home", false) },
            )
        }
        composable("receber") {
            ReceberQuemScreen(onVoltar = { nav.popBackStack() }, onEscolher = { id -> nav.navigate("receber/$id") })
        }
        composable(
            "receber/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { ReceberRegistrarScreen(onVoltar = { nav.popBackStack() }) }
        composable(
            "vendas/detalhe/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) {
            VendaDetalheScreen(
                onVoltar = { nav.popBackStack() },
                onComprovante = { cid -> nav.navigate("comprovante/$cid") },
            )
        }
        composable(
            "comprovante/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) {
            ComprovanteScreen(onVoltar = { nav.popBackStack() })
        }
        composable(
            "clientes/historico/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) {
            ClienteHistoricoScreen(
                onVoltar = { nav.popBackStack() },
                onAbrirVenda = { vid -> nav.navigate("vendas/detalhe/$vid") },
                onEditar = { cid -> nav.navigate("clientes/form?id=$cid") },
                onNovaVenda = { cid -> nav.navigate("vendas/form?cliente=$cid") },
            )
        }
        composable("clientes/form?id={id}", arguments = argId) {
            ClienteFormScreen(
                onVoltar = { nav.popBackStack() },
                onHistorico = { cid -> nav.navigate("clientes/historico/$cid") },
            )
        }
        composable("produtos/form?id={id}", arguments = argId) {
            ProdutoFormScreen(
                onVoltar = { nav.popBackStack() },
                onCustos = { pid -> nav.navigate("produtos/custos/$pid") },
                onPrecificar = { pid -> nav.navigate("precificacao?id=$pid") },
            )
        }
        composable("formas") { FormasPagamentoScreen(onVoltar = { nav.popBackStack() }) }
        composable(
            "precificacao?id={id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }),
        ) { PrecificacaoScreen(onVoltar = { nav.popBackStack() }, onParametros = { nav.navigate("precificacao/parametros") }) }
        composable("alertas") { AlertasScreen(onVoltar = { nav.popBackStack() }, onPrecificar = { id -> nav.navigate("precificacao?id=$id") }) }
        composable("catalogo") { br.com.comprovantesistem.ui.catalogo.CatalogoScreen(onVoltar = { nav.popBackStack() }) }
        composable("nuvem") { br.com.comprovantesistem.ui.nuvem.NuvemScreen(onVoltar = { nav.popBackStack() }) }
        composable("meta-caixa") { MetaCaixaScreen(onVoltar = { nav.popBackStack() }) }
        composable("relatorios") { RelatoriosScreen(onVoltar = { nav.popBackStack() }) }
        composable("precificacao/parametros") { ParametrosPrecificacaoScreen(onVoltar = { nav.popBackStack() }) }
        composable("compras") { ComprasScreen(onVoltar = { nav.popBackStack() }, onNova = { nav.navigate("compras/form") }, onCorrigir = { nav.navigate("compras/form?corrigir=$it") }) }
        composable(
            "compras/form?corrigir={corrigir}",
            arguments = listOf(navArgument("corrigir") { type = NavType.StringType; defaultValue = "" }),
        ) { CompraFormScreen(onVoltar = { nav.popBackStack() }) }
        composable(
            "produtos/custos/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { ProdutoCustosScreen(onVoltar = { nav.popBackStack() }) }
        composable("gastos") { GastosScreen(onVoltar = { nav.popBackStack() }, onNovo = { nav.navigate("gastos/form") }, onEditar = { nav.navigate("gastos/form?id=$it") }) }
        composable(
            "gastos/form?id={id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" }),
        ) { GastoFormScreen(onVoltar = { nav.popBackStack() }) }
        composable("atualizacao") { AtualizacaoScreen(onVoltar = { nav.popBackStack() }) }
        composable("personalizar-comprovante") { PersonalizarComprovanteScreen(onVoltar = { nav.popBackStack() }) }
        composable("backup") { br.com.comprovantesistem.ui.backup.BackupScreen(onVoltar = { nav.popBackStack() }) }
        composable("loja") { LojaPerfilScreen(onVoltar = { nav.popBackStack() }) }
    }
    }
}
