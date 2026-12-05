package br.com.comprovantesistem.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import br.com.comprovantesistem.data.local.dao.CategoriaGastoDao
import br.com.comprovantesistem.data.local.dao.ClienteDao
import br.com.comprovantesistem.data.local.dao.CompraDao
import br.com.comprovantesistem.data.local.dao.FornecedorDao
import br.com.comprovantesistem.data.local.dao.MovimentoEstoqueDao
import br.com.comprovantesistem.data.local.dao.LancamentoDao
import br.com.comprovantesistem.data.local.dao.ComprovanteDao
import br.com.comprovantesistem.data.local.dao.EstornoAjusteDao
import br.com.comprovantesistem.data.local.dao.FormaPagamentoDao
import br.com.comprovantesistem.data.local.dao.ItemVendaDao
import br.com.comprovantesistem.data.local.dao.LojaPerfilDao
import br.com.comprovantesistem.data.local.dao.MetaMesDao
import br.com.comprovantesistem.data.local.dao.ParametrosPrecificacaoDao
import br.com.comprovantesistem.data.local.dao.RelatorioDao
import br.com.comprovantesistem.data.local.dao.MensagemClienteDao
import br.com.comprovantesistem.data.local.dao.ProdutoDao
import br.com.comprovantesistem.data.local.dao.RecebimentoDao
import br.com.comprovantesistem.data.local.dao.VencimentoDao
import br.com.comprovantesistem.data.local.dao.VendaDao
import br.com.comprovantesistem.data.local.entity.CategoriaGastoEntity
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.CompraEntity
import br.com.comprovantesistem.data.local.entity.CompraItemEntity
import br.com.comprovantesistem.data.local.entity.CustoProdutoHistoricoEntity
import br.com.comprovantesistem.data.local.entity.ComprovanteEntity
import br.com.comprovantesistem.data.local.entity.EstornoAjusteEntity
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import br.com.comprovantesistem.data.local.entity.FornecedorEntity
import br.com.comprovantesistem.data.local.entity.LancamentoEntity
import br.com.comprovantesistem.data.local.entity.MovimentoEstoqueEntity
import br.com.comprovantesistem.data.local.entity.ItemVendaEntity
import br.com.comprovantesistem.data.local.entity.LojaPerfilEntity
import br.com.comprovantesistem.data.local.entity.MetaMesEntity
import br.com.comprovantesistem.data.local.entity.SyncEstadoEntity
import br.com.comprovantesistem.data.local.entity.ParametrosPrecificacaoEntity
import br.com.comprovantesistem.data.local.entity.MensagemClienteEntity
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.RecebimentoEntity
import br.com.comprovantesistem.data.local.entity.SaldoVenda
import br.com.comprovantesistem.data.local.entity.VencimentoEntity
import br.com.comprovantesistem.data.local.entity.VendaEntity
import java.time.Instant
import java.util.UUID

@Database(
    entities = [
        LojaPerfilEntity::class,
        ClienteEntity::class,
        ProdutoEntity::class,
        FormaPagamentoEntity::class,
        VendaEntity::class,
        ItemVendaEntity::class,
        VencimentoEntity::class,
        RecebimentoEntity::class,
        EstornoAjusteEntity::class,
        ComprovanteEntity::class,
        MensagemClienteEntity::class,
        CategoriaGastoEntity::class,
        FornecedorEntity::class,
        LancamentoEntity::class,
        CompraEntity::class,
        CompraItemEntity::class,
        CustoProdutoHistoricoEntity::class,
        ParametrosPrecificacaoEntity::class,
        MetaMesEntity::class,
        SyncEstadoEntity::class,
        MovimentoEstoqueEntity::class,
    ],
    views = [SaldoVenda::class],
    version = AppDatabase.VERSAO,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lojaPerfilDao(): LojaPerfilDao
    abstract fun clienteDao(): ClienteDao
    abstract fun produtoDao(): ProdutoDao
    abstract fun movimentoEstoqueDao(): MovimentoEstoqueDao
    abstract fun formaPagamentoDao(): FormaPagamentoDao
    abstract fun vendaDao(): VendaDao
    abstract fun itemVendaDao(): ItemVendaDao
    abstract fun vencimentoDao(): VencimentoDao
    abstract fun recebimentoDao(): RecebimentoDao
    abstract fun estornoAjusteDao(): EstornoAjusteDao
    abstract fun comprovanteDao(): ComprovanteDao
    abstract fun mensagemClienteDao(): MensagemClienteDao
    abstract fun categoriaGastoDao(): CategoriaGastoDao
    abstract fun fornecedorDao(): FornecedorDao
    abstract fun lancamentoDao(): LancamentoDao
    abstract fun compraDao(): CompraDao
    abstract fun parametrosPrecificacaoDao(): ParametrosPrecificacaoDao
    abstract fun metaMesDao(): MetaMesDao
    abstract fun relatorioDao(): RelatorioDao

    companion object {
        const val NOME = "comprovante.db"

        /** Versão do esquema. Ao aumentar: adicione a Migration em Migracoes e o novo schemas/N.json (ver docs/RELEASE.md). */
        const val VERSAO = 9
    }
}

/** Insere as formas de pagamento padrão na criação do banco (primeiro uso). */
class FormasPadraoCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        val agora = Instant.now().toString()
        NOMES_PADRAO.forEach { nome ->
            db.execSQL(
                "INSERT INTO forma_pagamento (id, nome, padrao, ativa, criado_em) VALUES (?, ?, 1, 1, ?)",
                arrayOf<Any>(UUID.randomUUID().toString(), nome, agora),
            )
        }
    }

    companion object {
        val NOMES_PADRAO = listOf(
            "Dinheiro",
            "PIX",
            "Cartão de crédito",
            "Cartão de débito",
            "Transferência bancária",
            "Outra",
        )
    }
}
