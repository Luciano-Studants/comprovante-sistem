package br.com.comprovantesistem.ui.navegacao

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.com.comprovantesistem.ui.clientes.ClienteFormScreen
import br.com.comprovantesistem.ui.clientes.ClientesScreen
import br.com.comprovantesistem.ui.formas.FormasPagamentoScreen
import br.com.comprovantesistem.ui.home.HomeScreen
import br.com.comprovantesistem.ui.loja.LojaPerfilScreen
import br.com.comprovantesistem.ui.produtos.ProdutoFormScreen
import br.com.comprovantesistem.ui.produtos.ProdutosScreen

@Composable
fun AppNavigation() {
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
                onClientes = { nav.navigate("clientes") },
                onProdutos = { nav.navigate("produtos") },
                onFormas = { nav.navigate("formas") },
                onLoja = { nav.navigate("loja") },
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
            ClienteFormScreen(onVoltar = { nav.popBackStack() })
        }
        composable("produtos") {
            ProdutosScreen(
                onVoltar = { nav.popBackStack() },
                onNovo = { nav.navigate("produtos/form") },
                onAbrir = { id -> nav.navigate("produtos/form?id=$id") },
            )
        }
        composable("produtos/form?id={id}", arguments = argId) {
            ProdutoFormScreen(onVoltar = { nav.popBackStack() })
        }
        composable("formas") { FormasPagamentoScreen(onVoltar = { nav.popBackStack() }) }
        composable("loja") { LojaPerfilScreen(onVoltar = { nav.popBackStack() }) }
    }
}
