package br.com.comprovantesistem.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.ui.tema.Cores
import br.com.comprovantesistem.ui.tema.Icones

private val FormaBotao = RoundedCornerShape(18.dp)

/** Botão principal: azul com gradiente suave, altura mínima de 56 dp. */
@Composable
fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val fundo = if (enabled) {
        Modifier.background(Brush.linearGradient(listOf(Cores.BotaoDe, Cores.BotaoPara)), FormaBotao)
    } else {
        Modifier.background(Cores.CampoFundo, FormaBotao)
    }
    androidx.compose.material3.Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp).then(fundo),
        enabled = enabled,
        shape = FormaBotao,
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = Cores.TextoSecundario,
        ),
        elevation = null,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        content = content,
    )
}

/** Botão secundário: branco com contorno suave. */
@Composable
fun OutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        enabled = enabled,
        shape = FormaBotao,
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Cores.Superficie, contentColor = Cores.Azul),
        border = BorderStroke(1.dp, Cores.Contorno),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        content = content,
    )
}

/** Cartão branco arredondado com sombra leve. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    androidx.compose.material3.Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = Cores.Superficie),
        border = BorderStroke(1.dp, Cores.ContornoSuave),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        content = content,
    )
}

enum class TipoEtiqueta { OK, AGUARDA, ATRASO, ATENCAO }

/** Etiqueta em pílula: sempre com palavra, nunca só cor. */
@Composable
fun Etiqueta(texto: String, tipo: TipoEtiqueta, modifier: Modifier = Modifier) {
    val (fg, bg) = when (tipo) {
        TipoEtiqueta.OK -> Cores.Verde to Cores.VerdeFundo
        TipoEtiqueta.AGUARDA -> Cores.Azul to Cores.AzulFundo
        TipoEtiqueta.ATRASO -> Cores.Vermelho to Cores.VermelhoFundo
        TipoEtiqueta.ATENCAO -> Cores.Ambar to Cores.AmbarFundo
    }
    Text(
        text = (if (tipo == TipoEtiqueta.ATRASO) "! " else "") + texto,
        color = fg,
        style = MaterialTheme.typography.labelSmall,
        modifier = modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 11.dp, vertical = 5.dp),
    )
}

/** Quadrado azul com o caderno: marca da Caderneta. */
@Composable
fun LogoCaderneta(tamanho: Int = 36) {
    Box(
        modifier = Modifier.size(tamanho.dp).clip(RoundedCornerShape((tamanho / 3).dp))
            .background(Brush.linearGradient(listOf(Cores.BotaoDe, Cores.BotaoPara))),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icones.Caderno, contentDescription = null, tint = Color.White, modifier = Modifier.size((tamanho * 0.58f).dp))
    }
}

@Composable
fun IconeBotao(icone: ImageVector, descricao: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icone, contentDescription = descricao, tint = Cores.Azul)
    }
}

/**
 * Estrutura padrão das telas: Voltar com palavra, "?" de ajuda opcional e título grande.
 * Sem [onVoltar], mostra a marca da Caderneta no topo.
 */
@Composable
fun Tela(
    titulo: String,
    onVoltar: (() -> Unit)? = null,
    acoes: @Composable RowScope.() -> Unit = {},
    ajuda: String? = null,
    conteudo: @Composable (PaddingValues) -> Unit,
) {
    var verAjuda by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (onVoltar != null) {
                        TextButton(onClick = onVoltar, modifier = Modifier.heightIn(min = 48.dp)) {
                            Icon(Icones.Voltar, contentDescription = null, modifier = Modifier.size(24.dp))
                            Text("Voltar", style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
                            LogoCaderneta()
                            Text("Caderneta", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        acoes()
                        if (ajuda != null) IconeBotao(Icones.Ajuda, "Ajuda desta tela") { verAjuda = true }
                    }
                }
                Text(
                    titulo,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                )
            }
        },
        content = conteudo,
    )
    if (verAjuda && ajuda != null) {
        AlertDialog(
            onDismissRequest = { verAjuda = false },
            title = { Text("Ajuda") },
            text = { Text(ajuda) },
            confirmButton = { TextButton(onClick = { verAjuda = false }) { Text("Entendi") } },
        )
    }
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
    aoMudar = { aoMudar(Datas.mascarar(it)) },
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
        shape = MaterialTheme.shapes.small,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Cores.Superficie,
            unfocusedContainerColor = Cores.Superficie,
            focusedTextColor = Cores.Texto,
            unfocusedTextColor = Cores.Texto,
            focusedBorderColor = Cores.Azul,
            unfocusedBorderColor = Cores.Contorno,
        ),
        modifier = modifier,
    )
}

/** Escolha entre 2–3 opções na mesma tela (ex.: Vendas | Clientes | Produtos). */
@Composable
fun Segmentado(
    opcoes: List<String>,
    selecionado: Int,
    aoSelecionar: (Int) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(18.dp)).background(Cores.CampoFundo).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        opcoes.forEachIndexed { i, texto ->
            val ativo = i == selecionado
            Box(
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (ativo) Cores.Superficie else Color.Transparent)
                    .clickable { aoSelecionar(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    texto,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (ativo) Cores.Azul else Cores.TextoSecundario,
                )
            }
        }
    }
}

/** Filtro em pílula (Todas / A receber / Atrasadas). */
@Composable
fun ChipFiltro(texto: String, ativo: Boolean, aoClicar: () -> Unit) {
    Text(
        texto,
        style = MaterialTheme.typography.labelMedium,
        color = if (ativo) Color.White else Cores.TextoSecundario,
        modifier = Modifier.heightIn(min = 40.dp)
            .clip(RoundedCornerShape(50))
            .background(if (ativo) Cores.BotaoPara else Cores.Superficie)
            .clickable { aoClicar() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

/** Linha de menu com ícone, título e seta (tela "Mais"). */
@Composable
fun LinhaMenu(icone: ImageVector, titulo: String, detalhe: String? = null, aoClicar: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { aoClicar() }.padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Cores.AzulFundo),
            contentAlignment = Alignment.Center,
        ) { Icon(icone, contentDescription = null, tint = Cores.Azul, modifier = Modifier.size(24.dp)) }
        Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleSmall)
            if (detalhe != null) Text(detalhe, style = MaterialTheme.typography.bodySmall, color = Cores.TextoSecundario)
        }
        Icon(Icones.Avancar, contentDescription = null, tint = Cores.TextoSecundario, modifier = Modifier.size(20.dp))
    }
}
