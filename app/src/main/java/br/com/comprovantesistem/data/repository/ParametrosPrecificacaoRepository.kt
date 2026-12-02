package br.com.comprovantesistem.data.repository

import br.com.comprovantesistem.data.local.dao.ParametrosPrecificacaoDao
import br.com.comprovantesistem.data.local.entity.ParametrosPrecificacaoEntity
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class ParametrosPrecificacaoRepository @Inject constructor(private val dao: ParametrosPrecificacaoDao) {
    /** Sempre devolve valores (padrões se nunca foram salvos). */
    fun atual(): Flow<ParametrosPrecificacaoEntity> =
        dao.atual().map { it ?: ParametrosPrecificacaoEntity(atualizadoEm = Instant.EPOCH.toString()) }

    suspend fun salvar(p: ParametrosPrecificacaoEntity): String? {
        if (p.margemDesejadaBp !in 0..9_900) return "A margem desejada deve ficar entre 0% e 99%."
        if (p.impostosBp + p.comissaoBp + p.taxaPagamentoBp >= 10_000) return "Impostos, comissão e taxas somam 100% ou mais do preço."
        if (listOf(p.impostosBp, p.comissaoBp, p.taxaPagamentoBp, p.taxaFixaCent, p.embalagemCent, p.volumePrevistoMilli).any { it < 0 }) {
            return "Valores não podem ser negativos."
        }
        dao.salvar(p.copy(id = ParametrosPrecificacaoEntity.ID_LOJA, atualizadoEm = Instant.now().toString()))
        return null
    }
}
