package br.com.comprovantesistem.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import br.com.comprovantesistem.data.local.entity.CategoriaGastoEntity
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.CompraEntity
import br.com.comprovantesistem.data.local.entity.CompraItemEntity
import br.com.comprovantesistem.data.local.entity.ComprovanteEntity
import br.com.comprovantesistem.data.local.entity.CustoProdutoHistoricoEntity
import br.com.comprovantesistem.data.local.entity.EstornoAjusteEntity
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import br.com.comprovantesistem.data.local.entity.FornecedorEntity
import br.com.comprovantesistem.data.local.entity.MovimentoEstoqueEntity
import br.com.comprovantesistem.data.local.entity.ItemVendaEntity
import br.com.comprovantesistem.data.local.entity.LancamentoEntity
import br.com.comprovantesistem.data.local.entity.LojaPerfilEntity
import br.com.comprovantesistem.data.local.entity.MensagemClienteEntity
import br.com.comprovantesistem.data.local.entity.MetaMesEntity
import br.com.comprovantesistem.data.local.entity.ParametrosPrecificacaoEntity
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.RecebimentoEntity
import br.com.comprovantesistem.data.local.entity.SaldoVenda
import br.com.comprovantesistem.data.local.entity.VencimentoEntity
import br.com.comprovantesistem.data.local.entity.VendaEntity
import br.com.comprovantesistem.data.local.entity.VendaListagem
import kotlinx.coroutines.flow.Flow

// Regra: não há métodos de exclusão para dados financeiros. Correções são feitas por estorno/ajuste.

@Dao
interface LojaPerfilDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(perfil: LojaPerfilEntity)

    /** Vale o registro de maior versão (cada alteração insere uma nova linha). */
    @Query("SELECT * FROM loja_perfil ORDER BY versao DESC LIMIT 1")
    fun atual(): Flow<LojaPerfilEntity?>

    @Query("SELECT * FROM loja_perfil ORDER BY versao DESC")
    suspend fun historico(): List<LojaPerfilEntity>
}

@Dao
interface ClienteDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(cliente: ClienteEntity)

    @Update
    suspend fun atualizar(cliente: ClienteEntity)

    @Query("SELECT * FROM cliente WHERE id = :id")
    suspend fun obter(id: String): ClienteEntity?

    @Query("SELECT * FROM cliente WHERE ativo = 1 ORDER BY nome COLLATE NOCASE")
    fun listarAtivos(): Flow<List<ClienteEntity>>

    @Query(
        "SELECT * FROM cliente WHERE (nome LIKE '%' || :termo || '%' OR telefone LIKE '%' || :termo || '%') " +
            "ORDER BY nome COLLATE NOCASE",
    )
    fun buscar(termo: String): Flow<List<ClienteEntity>>

    /** Para o alerta de possível duplicidade (sem bloqueio). */
    @Query("SELECT * FROM cliente WHERE telefone = :telefone")
    suspend fun porTelefone(telefone: String): List<ClienteEntity>
}

@Dao
interface ProdutoDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(produto: ProdutoEntity)

    @Update
    suspend fun atualizar(produto: ProdutoEntity)

    @Query("SELECT * FROM produto WHERE id = :id")
    suspend fun obter(id: String): ProdutoEntity?

    @Query("UPDATE produto SET foto_arquivo = :foto WHERE id = :id")
    suspend fun definirFoto(id: String, foto: String?)

    @Query("SELECT * FROM produto WHERE ativo = 1 ORDER BY nome COLLATE NOCASE")
    fun listarAtivos(): Flow<List<ProdutoEntity>>

    @Query(
        "SELECT * FROM produto WHERE (nome LIKE '%' || :termo || '%' OR codigo LIKE '%' || :termo || '%' " +
            "OR tamanho LIKE '%' || :termo || '%' OR cor LIKE '%' || :termo || '%') " +
            "ORDER BY nome COLLATE NOCASE",
    )
    fun buscar(termo: String): Flow<List<ProdutoEntity>>

    @Query("SELECT * FROM produto WHERE ativo = 1 AND controla_estoque = 1 ORDER BY nome COLLATE NOCASE")
    suspend fun comEstoqueControlado(): List<ProdutoEntity>
}

@Dao
interface MovimentoEstoqueDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(movimento: MovimentoEstoqueEntity)

    @Query("SELECT * FROM movimento_estoque WHERE produto_id = :produtoId ORDER BY criado_em DESC, rowid DESC")
    fun doProduto(produtoId: String): Flow<List<MovimentoEstoqueEntity>>

    @Query("SELECT * FROM movimento_estoque WHERE produto_id = :produtoId ORDER BY criado_em DESC, rowid DESC")
    suspend fun doProdutoUmaVez(produtoId: String): List<MovimentoEstoqueEntity>
}

@Dao
interface FormaPagamentoDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(forma: FormaPagamentoEntity)

    @Update
    suspend fun atualizar(forma: FormaPagamentoEntity)

    @Query("SELECT * FROM forma_pagamento ORDER BY padrao DESC, nome COLLATE NOCASE")
    fun listarTodas(): Flow<List<FormaPagamentoEntity>>

    @Query("SELECT * FROM forma_pagamento WHERE ativa = 1 ORDER BY padrao DESC, nome COLLATE NOCASE")
    fun listarAtivas(): Flow<List<FormaPagamentoEntity>>

    @Query("SELECT COUNT(*) FROM forma_pagamento")
    suspend fun contar(): Int

    @Query("SELECT * FROM forma_pagamento WHERE id = :id")
    suspend fun obter(id: String): FormaPagamentoEntity?
}

@Dao
interface VendaDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(venda: VendaEntity)

    @Update
    suspend fun atualizar(venda: VendaEntity)

    @Query("SELECT * FROM venda WHERE id = :id")
    suspend fun obter(id: String): VendaEntity?

    @Query("SELECT * FROM venda WHERE cliente_id = :clienteId ORDER BY data_venda DESC, criado_em DESC")
    fun listarPorCliente(clienteId: String): Flow<List<VendaEntity>>

    @Query("SELECT * FROM venda WHERE status <> 'rascunho' ORDER BY data_venda DESC, criado_em DESC")
    fun listarFinalizadas(): Flow<List<VendaEntity>>

    /** Vendas finalizadas (não rascunho) de um cliente, para o histórico. */
    @Query("SELECT * FROM venda WHERE cliente_id = :clienteId AND status <> 'rascunho' ORDER BY data_venda DESC, criado_em DESC")
    suspend fun finalizadasDoCliente(clienteId: String): List<VendaEntity>

    @Query("SELECT * FROM v_saldo_venda WHERE venda_id = :vendaId")
    suspend fun saldo(vendaId: String): SaldoVenda?

    @Query(
        """
        SELECT v.id AS id,
               COALESCE(CAST(v.numero_oficial AS TEXT), v.numero_local) AS numero,
               c.nome AS clienteNome,
               v.status AS status,
               v.total_cent AS totalCent,
               v.data_venda AS dataVenda,
               CASE WHEN v.status = 'cancelada' THEN 0
                    ELSE (s.total_cent - s.ajustes_liquidos_cent - s.recebido_liquido_cent) END AS saldoCent
        FROM venda v
        JOIN cliente c ON c.id = v.cliente_id
        JOIN v_saldo_venda s ON s.venda_id = v.id
        ORDER BY v.data_venda DESC, v.criado_em DESC
        """,
    )
    fun listagem(): Flow<List<VendaListagem>>

    /** Único UPDATE direto permitido em venda finalizada: mudança de status (ex.: cancelamento). */
    @Query("UPDATE venda SET status = :status, cancelada_em = :canceladaEm WHERE id = :id")
    suspend fun atualizarStatus(id: String, status: String, canceladaEm: String?)

    /** Só remove vendas em rascunho; venda finalizada nunca é apagada. */
    @Query("DELETE FROM venda WHERE id = :id AND status = 'rascunho'")
    suspend fun excluirRascunho(id: String): Int
}

@Dao
interface ItemVendaDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserirTodos(itens: List<ItemVendaEntity>)

    @Query("SELECT * FROM item_venda WHERE venda_id = :vendaId")
    suspend fun porVenda(vendaId: String): List<ItemVendaEntity>

    /** Só afeta itens de vendas em rascunho. */
    @Query("DELETE FROM item_venda WHERE venda_id = :vendaId AND venda_id IN (SELECT id FROM venda WHERE status = 'rascunho')")
    suspend fun excluirDoRascunho(vendaId: String)
}

@Dao
interface VencimentoDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserirTodos(vencimentos: List<VencimentoEntity>)

    @Query("SELECT * FROM vencimento WHERE venda_id = :vendaId ORDER BY numero_parcela")
    suspend fun porVenda(vendaId: String): List<VencimentoEntity>

    @Query("SELECT * FROM vencimento WHERE data_prevista <= :ate ORDER BY data_prevista")
    suspend fun ate(ate: String): List<VencimentoEntity>

    /** Só afeta vencimentos de vendas em rascunho. */
    @Query("DELETE FROM vencimento WHERE venda_id = :vendaId AND venda_id IN (SELECT id FROM venda WHERE status = 'rascunho')")
    suspend fun excluirDoRascunho(vendaId: String)
}

@Dao
interface RecebimentoDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(recebimento: RecebimentoEntity)

    @Query("SELECT * FROM recebimento WHERE venda_id = :vendaId ORDER BY data_efetiva, criado_em")
    suspend fun porVenda(vendaId: String): List<RecebimentoEntity>

    @Query("SELECT * FROM recebimento WHERE id = :id")
    suspend fun obter(id: String): RecebimentoEntity?
}

@Dao
interface EstornoAjusteDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(estornoAjuste: EstornoAjusteEntity)

    @Query("SELECT * FROM estorno_ajuste WHERE venda_id = :vendaId ORDER BY data_operacao, criado_em")
    suspend fun porVenda(vendaId: String): List<EstornoAjusteEntity>

    @Query("SELECT COALESCE(SUM(valor_cent), 0) FROM estorno_ajuste WHERE recebimento_id = :recebimentoId AND tipo = 'estorno_recebimento'")
    suspend fun totalEstornado(recebimentoId: String): Long
}

@Dao
interface ComprovanteDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(comprovante: ComprovanteEntity)

    @Query("SELECT * FROM comprovante WHERE venda_id = :vendaId ORDER BY gerado_em DESC")
    suspend fun porVenda(vendaId: String): List<ComprovanteEntity>

    @Query("SELECT * FROM comprovante WHERE id = :id")
    suspend fun obter(id: String): ComprovanteEntity?
}

@Dao
interface MensagemClienteDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(mensagem: MensagemClienteEntity)

    @Query("SELECT * FROM mensagem_cliente WHERE venda_id = :vendaId ORDER BY criado_em DESC")
    fun porVenda(vendaId: String): Flow<List<MensagemClienteEntity>>
}

@Dao
interface CategoriaGastoDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(categoria: CategoriaGastoEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserirTodas(categorias: List<CategoriaGastoEntity>)

    @Update
    suspend fun atualizar(categoria: CategoriaGastoEntity)

    @Query("SELECT * FROM categoria_gasto ORDER BY tipo, nome COLLATE NOCASE")
    fun listarTodas(): Flow<List<CategoriaGastoEntity>>

    @Query("SELECT COUNT(*) FROM categoria_gasto")
    suspend fun contar(): Int

    @Query("SELECT * FROM categoria_gasto WHERE nome = :nome COLLATE NOCASE LIMIT 1")
    suspend fun porNome(nome: String): CategoriaGastoEntity?

    @Query("SELECT * FROM categoria_gasto WHERE id = :id")
    suspend fun obter(id: String): CategoriaGastoEntity?
}

@Dao
interface FornecedorDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(fornecedor: FornecedorEntity)

    @Query("SELECT * FROM fornecedor WHERE ativo = 1 ORDER BY nome COLLATE NOCASE")
    fun listarAtivos(): Flow<List<FornecedorEntity>>

    @Query("SELECT * FROM fornecedor WHERE ativo = 1 ORDER BY nome COLLATE NOCASE")
    suspend fun listarAtivosUmaVez(): List<FornecedorEntity>

    @Query("SELECT * FROM fornecedor WHERE nome = :nome COLLATE NOCASE LIMIT 1")
    suspend fun porNome(nome: String): FornecedorEntity?
}

@Dao
interface LancamentoDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserirTodos(lancamentos: List<LancamentoEntity>)

    @Update
    suspend fun atualizar(lancamento: LancamentoEntity)

    @Query("SELECT * FROM lancamento WHERE id = :id")
    suspend fun obter(id: String): LancamentoEntity?

    /** Lançamentos do período (datas de competência AAAA-MM-DD, inclusive). */
    @Query("SELECT * FROM lancamento WHERE data_competencia BETWEEN :inicio AND :fim ORDER BY vencimento, criado_em")
    fun doPeriodo(inicio: String, fim: String): Flow<List<LancamentoEntity>>

    /** Contas a pagar em qualquer período (pendentes e previstas). */
    @Query("SELECT * FROM lancamento WHERE situacao IN ('pendente', 'prevista') ORDER BY vencimento")
    fun emAberto(): Flow<List<LancamentoEntity>>

    @Query("SELECT * FROM lancamento WHERE data_competencia BETWEEN :inicio AND :fim ORDER BY vencimento, criado_em")
    suspend fun doPeriodoUmaVez(inicio: String, fim: String): List<LancamentoEntity>
}

@Dao
interface CompraDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserir(compra: CompraEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserirItens(itens: List<CompraItemEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun inserirHistorico(historico: List<CustoProdutoHistoricoEntity>)

    @Update
    suspend fun atualizar(compra: CompraEntity)

    @Query("SELECT * FROM compra WHERE id = :id")
    suspend fun obter(id: String): CompraEntity?

    @Query("SELECT * FROM compra_item WHERE compra_id = :compraId ORDER BY rowid")
    suspend fun itens(compraId: String): List<CompraItemEntity>

    @Query("SELECT * FROM compra ORDER BY data_compra DESC, criado_em DESC")
    fun listar(): Flow<List<CompraEntity>>

    /** Histórico de custo do produto considerando só compras ativas, do mais recente para o mais antigo. */
    @Query(
        """
        SELECT h.* FROM custo_produto_historico h
        JOIN compra_item i ON i.id = h.compra_item_id
        JOIN compra c ON c.id = i.compra_id
        WHERE h.produto_id = :produtoId AND c.situacao = 'ativa'
        ORDER BY h.data_vigencia DESC, h.criado_em DESC
        """,
    )
    fun historicoAtivo(produtoId: String): Flow<List<CustoProdutoHistoricoEntity>>

    @Query(
        """
        SELECT h.* FROM custo_produto_historico h
        JOIN compra_item i ON i.id = h.compra_item_id
        JOIN compra c ON c.id = i.compra_id
        WHERE h.produto_id = :produtoId AND c.situacao = 'ativa'
        ORDER BY h.data_vigencia DESC, h.criado_em DESC
        """,
    )
    suspend fun historicoAtivoUmaVez(produtoId: String): List<CustoProdutoHistoricoEntity>

    @Query(
        """
        SELECT i.* FROM compra_item i JOIN compra c ON c.id = i.compra_id
        WHERE i.produto_id = :produtoId AND c.situacao = 'ativa'
        """,
    )
    fun itensAtivosDoProduto(produtoId: String): Flow<List<CompraItemEntity>>
}

@Dao
interface ParametrosPrecificacaoDao {
    @Query("SELECT * FROM parametros_precificacao WHERE id = 'loja'")
    fun atual(): Flow<ParametrosPrecificacaoEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvar(parametros: ParametrosPrecificacaoEntity)
}


@Dao
interface MetaMesDao {
    /** Meta do mês pedido ou, se não houver, a mais recente definida antes dele. */
    @Query("SELECT * FROM meta_mes WHERE mes <= :mes ORDER BY mes DESC LIMIT 1")
    fun vigente(mes: String): Flow<MetaMesEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun salvar(meta: MetaMesEntity)

    @Query("DELETE FROM meta_mes WHERE mes = :mes")
    suspend fun remover(mes: String)
}

/** Consultas só de leitura para os relatórios. */
@Dao
interface RelatorioDao {
    @Query("SELECT total_cent FROM venda WHERE status IN ('ativa', 'concluida') AND data_venda BETWEEN :inicio AND :fim")
    suspend fun totaisVendas(inicio: String, fim: String): List<Long>

    @Query(
        """
        SELECT i.qtd_milli AS qtdMilli, i.custo_unit_cent AS custoUnitCent FROM item_venda i
        JOIN venda v ON v.id = i.venda_id
        WHERE v.status IN ('ativa', 'concluida') AND v.data_venda BETWEEN :inicio AND :fim
        """,
    )
    suspend fun itensVendidos(inicio: String, fim: String): List<ItemVendidoLinha>

    /** Custos de compra de todos os produtos (só compras ativas), do mais recente para o mais antigo. */
    @Query(
        """
        SELECT h.produto_id AS produtoId, h.custo_unit_cent AS custoUnitCent, h.data_vigencia AS dataVigencia
        FROM custo_produto_historico h
        JOIN compra_item i ON i.id = h.compra_item_id
        JOIN compra c ON c.id = i.compra_id
        WHERE c.situacao = 'ativa'
        ORDER BY h.data_vigencia DESC, h.criado_em DESC
        """,
    )
    suspend fun historicoCustos(): List<HistoricoCustoLinha>

    @Query("SELECT frete_cent AS freteCent, total_cent AS totalCent FROM compra WHERE situacao = 'ativa' ORDER BY data_compra DESC, criado_em DESC")
    suspend fun comprasAtivas(): List<CompraFreteLinha>

    @Query("SELECT COALESCE(SUM(valor_cent), 0) FROM recebimento WHERE data_efetiva BETWEEN :inicio AND :fim")
    suspend fun recebido(inicio: String, fim: String): Long

    @Query("SELECT COALESCE(SUM(valor_cent), 0) FROM estorno_ajuste WHERE tipo = 'estorno_recebimento' AND data_operacao BETWEEN :inicio AND :fim")
    suspend fun estornado(inicio: String, fim: String): Long
}

data class ItemVendidoLinha(val qtdMilli: Long, val custoUnitCent: Long?)

data class HistoricoCustoLinha(val produtoId: String, val custoUnitCent: Long, val dataVigencia: String)

data class CompraFreteLinha(val freteCent: Long, val totalCent: Long)
