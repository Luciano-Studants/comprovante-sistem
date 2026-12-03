package br.com.comprovantesistem.ui.navegacao

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.com.comprovantesistem.ui.atualizacao.AtualizacaoScreen
import br.com.comprovantesistem.ui.clientes.ClienteFormScreen
import br.com.comprovantesistem.ui.clientes.ClientesScreen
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
import br.com.comprovantesistem.ui.relatorios.RelatoriosScreen
import br.com.comprovantesistem.ui.alertas.AlertasScreen
import br.com.comprovantesistem.ui.loja.LojaPerfilScreen
import br.com.comprovantesistem.ui.produtos.ProdutoFormScreen
import br.com.comprovantesistem.ui.produtos.ProdutosScreen
import br.com.comprovantesistem.ui.vendas.VendaDetalheScreen
import br.com.comprovantesistem.ui.vendas.VendaFormScreen
import br.com.comprovantesistem.ui.vendas.VendasScreen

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
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                onVendas = { nav.navigate("vendas") },
                onClientes = { nav.navigate("clientes") },
                onProdutos = { nav.navigate("produtos") },
                onFormas = { nav.navigate("formas") },
                onLoja = { nav.navigate("loja") },
                onGastos = { nav.navigate("gastos") },
                onCompras = { nav.navigate("compras") },
                onPrecificacao = { nav.navigate("precificacao") },
                onRelatorios = { nav.navigate("relatorios") },
                onAlertas = { nav.navigate("alertas") },
                onAtualizacao = { nav.navigate("atualizacao") },
                onBloquear = onBloquear,
            )
        }
        composable("vendas") {
            VendasScreen(
                onVoltar = { nav.popBackStack() },
                onNova = { nav.navigate("vendas/form") },
                onAbrirRascunho = { id -> nav.navigate("vendas/form?id=$id") },
                onAbrirDetalhe = { id -> nav.navigate("vendas/detalhe/$id") },
            )
        }
        composable("vendas/form?id={id}", arguments = argId) {
            VendaFormScreen(
                onVoltar = { nav.popBackStack() },
                onFinalizada = { id ->
                    nav.navigate("vendas/detalhe/$id") { popUpTo("vendas") }
                },
            )
        }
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
            )
        }
        composable("clientes") {
            ClientesScreen(
                onVoltar = { nav.popBackStack() },
                onNovo = { nav.navigate("clientes/form") },
                onAbrir = { id -> nav.navigate("clientes/form?id=$id") },
            )
        }
        composable("clientes/form?id={id}", arguments = argId) {
            ClienteFormScreen(
                onVoltar = { nav.popBackStack() },
                onHistorico = { cid -> nav.navigate("clientes/historico/$cid") },
            )
        }
        composable("produtos") {
            ProdutosScreen(
                onVoltar = { nav.popBackStack() },
                onNovo = { nav.navigate("produtos/form") },
                onAbrir = { id -> nav.navigate("produtos/form?id=$id") },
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
        composable("relatorios") { RelatoriosScreen(onVoltar = { nav.popBackStack() }) }
        composable("precificacao/parametros") { ParametrosPrecificacaoScreen(onVoltar = { nav.popBackStack() }) }
        composable("compras") { ComprasScreen(onVoltar = { nav.popBackStack() }, onNova = { nav.navigate("compras/form") }) }
        composable("compras/form") { CompraFormScreen(onVoltar = { nav.popBackStack() }) }
        composable(
            "produtos/custos/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { ProdutoCustosScreen(onVoltar = { nav.popBackStack() }) }
        composable("gastos") { GastosScreen(onVoltar = { nav.popBackStack() }, onNovo = { nav.navigate("gastos/form") }) }
        composable("gastos/form") { GastoFormScreen(onVoltar = { nav.popBackStack() }) }
        composable("atualizacao") { AtualizacaoScreen(onVoltar = { nav.popBackStack() }) }
        composable("loja") { LojaPerfilScreen(onVoltar = { nav.popBackStack() }) }
    }
}
