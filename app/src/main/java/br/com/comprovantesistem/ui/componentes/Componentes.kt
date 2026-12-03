package br.com.comprovantesistem.ui.componentes

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Tela(
    titulo: String,
    onVoltar: (() -> Unit)? = null,
    acoes: @Composable RowScope.() -> Unit = {},
    conteudo: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(titulo) },
                navigationIcon = {
                    if (onVoltar != null) {
                        TextButton(onClick = onVoltar) { Text("Voltar") }
                    }
                },
                actions = acoes,
            )
        },
        content = conteudo,
    )
}

/** Campo de data DD/MM/AAAA: teclado numérico e barras automáticas. */
@Composable
fun CampoData(
    valor: String,
    aoMudar: (String) -> Unit,
    rotulo: String,
    erro: String? = null,
    modifier: Modifier = Modifier.fillMaxWidth(),
) = CampoTexto(
    valor = valor,
    aoMudar = { aoMudar(br.com.comprovantesistem.domain.Datas.mascarar(it)) },
    rotulo = rotulo,
    erro = erro,
    teclado = KeyboardType.Number,
    modifier = modifier,
)

@Composable
fun CampoTexto(
    valor: String,
    aoMudar: (String) -> Unit,
    rotulo: String,
    erro: String? = null,
    teclado: KeyboardType = KeyboardType.Text,
    linhas: Int = 1,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    OutlinedTextField(
        value = valor,
        onValueChange = aoMudar,
        label = { Text(rotulo) },
        isError = erro != null,
        supportingText = if (erro != null) {
            { Text(erro) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        minLines = linhas,
        singleLine = linhas == 1,
        modifier = modifier,
    )
}
