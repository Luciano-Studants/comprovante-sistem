package br.com.comprovantesistem.data.repository

import android.database.sqlite.SQLiteConstraintException
import br.com.comprovantesistem.data.local.dao.ProdutoDao
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.domain.Dinheiro
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

data class ProdutoForm(
    val id: String? = null,
    val codigo: String = "",
    val nome: String = "",
    val categoria: String = "",
    val descricao: String = "",
    val custo: String = "",
    val preco: String = "",
    val ativo: Boolean = true,
    val tamanho: String = "",
    val cor: String = "",
    val unidade: String = "un",
    val fornecedorId: String? = null,
    val controlaEstoque: Boolean = false,
    /** Quantidade em estoque ao ligar o controle (ignorada se o produto já controlava; use o ajuste). */
    val estoque: String = "",
    val estoqueMinimo: String = "",
)

sealed interface ResultadoSalvarProduto {
    data class Sucesso(val id: String) : ResultadoSalvarProduto
    data class Invalido(val erros: Map<String, String>) : ResultadoSalvarProduto
}

@Singleton
class ProdutoRepository @Inject constructor(
    private val dao: ProdutoDao,
    private val dispositivo: DispositivoInfo,
    private val estoque: EstoqueRepository,
) {
    fun buscar(termo: String): Flow<List<ProdutoEntity>> = dao.buscar(termo)

    suspend fun obter(id: String): ProdutoEntity? = dao.obter(id)

    fun ativos(): Flow<List<ProdutoEntity>> = dao.listarAtivos()

    suspend fun definirFoto(id: String, arquivo: String?) = dao.definirFoto(id, arquivo)

    suspend fun salvar(form: ProdutoForm): ResultadoSalvarProduto {
        val erros = mutableMapOf<String, String>()
        val nome = form.nome.trim()
        if (nome.isEmpty()) erros["nome"] = "Informe o nome do produto."
        val preco = Dinheiro.paraCentavos(form.preco)
        if (preco == null) erros["preco"] = "Informe um preço válido (ex.: 25,90)."
        val custo = if (form.custo.isBlank()) 0L else Dinheiro.paraCentavos(form.custo)
        if (custo == null) erros["custo"] = "Custo inválido (ex.: 12,50)."
        val estoqueInformado = if (form.estoque.isBlank()) 0L else br.com.comprovantesistem.domain.Numeros.paraMilli(form.estoque)
        val minimo = if (form.estoqueMinimo.isBlank()) 0L else br.com.comprovantesistem.domain.Numeros.paraMilli(form.estoqueMinimo)
        if (form.controlaEstoque) {
            if (estoqueInformado == null || estoqueInformado < 0) erros["estoque"] = "Quantidade em estoque inválida (ex.: 5)."
            if (minimo == null || minimo < 0) erros["estoqueMinimo"] = "Quantidade mínima inválida (ex.: 2)."
        }
        if (erros.isNotEmpty() || preco == null || custo == null) return ResultadoSalvarProduto.Invalido(erros)

        val existente = form.id?.let { dao.obter(it) }
        val entidade = ProdutoEntity(
            id = existente?.id ?: UUID.randomUUID().toString(),
            codigo = form.codigo.trim().ifEmpty { null },
            nome = nome,
            categoria = form.categoria.trim().ifEmpty { null },
            descricao = form.descricao.trim().ifEmpty { null },
            custoCent = custo,
            precoCent = preco,
            ativo = form.ativo,
            tamanho = form.tamanho.trim().ifEmpty { null },
            cor = form.cor.trim().ifEmpty { null },
            unidade = form.unidade.trim().ifEmpty { "un" },
            fornecedorId = form.fornecedorId,
            controlaEstoque = form.controlaEstoque,
            // quem já controlava mantém o saldo (muda só por venda, compra ou ajuste); quem está começando usa o informado
            estoqueMilli = when {
                !form.controlaEstoque -> existente?.estoqueMilli ?: 0L
                existente?.controlaEstoque == true -> existente.estoqueMilli
                else -> estoqueInformado ?: 0L
            },
            estoqueMinimoMilli = if (form.controlaEstoque) (minimo ?: 0L) else (existente?.estoqueMinimoMilli ?: 0L),
            criadoEm = existente?.criadoEm ?: Instant.now().toString(),
            dispositivoId = existente?.dispositivoId ?: dispositivo.id,
        )
        return try {
            if (existente == null) dao.inserir(entidade) else dao.atualizar(entidade)
            if (form.controlaEstoque && existente?.controlaEstoque != true) estoque.registrarInicial(entidade.id, entidade.estoqueMilli)
            ResultadoSalvarProduto.Sucesso(entidade.id)
        } catch (e: SQLiteConstraintException) {
            ResultadoSalvarProduto.Invalido(mapOf("codigo" to "Já existe um produto com este código."))
        }
    }
}
