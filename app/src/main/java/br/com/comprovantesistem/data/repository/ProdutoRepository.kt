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
)

sealed interface ResultadoSalvarProduto {
    data class Sucesso(val id: String) : ResultadoSalvarProduto
    data class Invalido(val erros: Map<String, String>) : ResultadoSalvarProduto
}

@Singleton
class ProdutoRepository @Inject constructor(
    private val dao: ProdutoDao,
    private val dispositivo: DispositivoInfo,
) {
    fun buscar(termo: String): Flow<List<ProdutoEntity>> = dao.buscar(termo)

    suspend fun obter(id: String): ProdutoEntity? = dao.obter(id)

    suspend fun salvar(form: ProdutoForm): ResultadoSalvarProduto {
        val erros = mutableMapOf<String, String>()
        val nome = form.nome.trim()
        if (nome.isEmpty()) erros["nome"] = "Informe o nome do produto."
        val preco = Dinheiro.paraCentavos(form.preco)
        if (preco == null) erros["preco"] = "Informe um preço válido (ex.: 25,90)."
        val custo = if (form.custo.isBlank()) 0L else Dinheiro.paraCentavos(form.custo)
        if (custo == null) erros["custo"] = "Custo inválido (ex.: 12,50)."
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
            criadoEm = existente?.criadoEm ?: Instant.now().toString(),
            dispositivoId = existente?.dispositivoId ?: dispositivo.id,
        )
        return try {
            if (existente == null) dao.inserir(entidade) else dao.atualizar(entidade)
            ResultadoSalvarProduto.Sucesso(entidade.id)
        } catch (e: SQLiteConstraintException) {
            ResultadoSalvarProduto.Invalido(mapOf("codigo" to "Já existe um produto com este código."))
        }
    }
}
