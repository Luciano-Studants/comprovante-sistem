package br.com.comprovantesistem.di

import android.content.Context
import androidx.room.Room
import br.com.comprovantesistem.data.local.AppDatabase
import br.com.comprovantesistem.data.local.FormasPadraoCallback
import br.com.comprovantesistem.data.local.Migracoes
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun banco(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NOME)
            .addMigrations(*Migracoes.TODAS)
            .addCallback(FormasPadraoCallback())
            .build()

    @Provides fun lojaPerfilDao(db: AppDatabase): LojaPerfilDao = db.lojaPerfilDao()
    @Provides fun clienteDao(db: AppDatabase): ClienteDao = db.clienteDao()
    @Provides fun produtoDao(db: AppDatabase): ProdutoDao = db.produtoDao()
    @Provides fun movimentoEstoqueDao(db: AppDatabase): MovimentoEstoqueDao = db.movimentoEstoqueDao()
    @Provides fun formaPagamentoDao(db: AppDatabase): FormaPagamentoDao = db.formaPagamentoDao()
    @Provides fun vendaDao(db: AppDatabase): VendaDao = db.vendaDao()
    @Provides fun itemVendaDao(db: AppDatabase): ItemVendaDao = db.itemVendaDao()
    @Provides fun vencimentoDao(db: AppDatabase): VencimentoDao = db.vencimentoDao()
    @Provides fun recebimentoDao(db: AppDatabase): RecebimentoDao = db.recebimentoDao()
    @Provides fun estornoAjusteDao(db: AppDatabase): EstornoAjusteDao = db.estornoAjusteDao()
    @Provides fun comprovanteDao(db: AppDatabase): ComprovanteDao = db.comprovanteDao()
    @Provides fun mensagemClienteDao(db: AppDatabase): MensagemClienteDao = db.mensagemClienteDao()
    @Provides fun categoriaGastoDao(db: AppDatabase): CategoriaGastoDao = db.categoriaGastoDao()
    @Provides fun fornecedorDao(db: AppDatabase): FornecedorDao = db.fornecedorDao()
    @Provides fun lancamentoDao(db: AppDatabase): LancamentoDao = db.lancamentoDao()
    @Provides fun compraDao(db: AppDatabase): CompraDao = db.compraDao()
    @Provides fun parametrosPrecificacaoDao(db: AppDatabase): ParametrosPrecificacaoDao = db.parametrosPrecificacaoDao()
    @Provides fun metaMesDao(db: AppDatabase): MetaMesDao = db.metaMesDao()
    @Provides fun relatorioDao(db: AppDatabase): RelatorioDao = db.relatorioDao()
}
