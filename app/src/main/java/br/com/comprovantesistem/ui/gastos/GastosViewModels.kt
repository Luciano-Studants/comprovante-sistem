package br.com.comprovantesistem.ui.gastos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.CategoriaGastoEntity
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import br.com.comprovantesistem.data.local.entity.FornecedorEntity
import br.com.comprovantesistem.data.local.entity.LancamentoEntity
import br.com.comprovantesistem.data.local.entity.SituacaoLancamento
import br.com.comprovantesistem.data.repository.FormaPagamentoRepository
import br.com.comprovantesistem.data.repository.GastosRepository
import br.com.comprovantesistem.data.repository.LancamentoParaSalvar
import br.com.comprovantesistem.data.repository.ResultadoGasto
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.gastos.CalculoGastos
import br.com.comprovantesistem.domain.gastos.GastoCalc
import br.com.comprovantesistem.domain.gastos.ResumoGastos
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LinhaGasto(
    val lancamento: LancamentoEntity,
    val categoria: String,
    val tipo: String,
    val fornecedor: String?,
    val vencido: Boolean,
)

data class EstadoGastos(
    val mes: YearMonth,
    val resumo: ResumoGastos,
    val linhas: List<LinhaGasto>,
    val aPagarTotalCent: Long,
    val aPagarVencidoCent: Long,
)

@HiltViewModel
class GastosViewModel @Inject constructor(
    private val repo: GastosRepository,
    formasRepo: FormaPagamentoRepository,
) : ViewModel() {
    private val _mes = MutableStateFlow(YearMonth.from(br.com.comprovantesistem.domain.Datas.hoje()))
    val mensagem = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch { repo.garantirCategoriasPadrao() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val estado: StateFlow<EstadoGastos> = _mes.flatMapLatest { mes ->
        combine(repo.doMes(mes), repo.categorias(), repo.fornecedores(), repo.emAberto()) { lancs, cats, forns, abertos ->
            val hoje = Datas.hoje()
            val catPorId = cats.associateBy { it.id }
            val fornPorId = forns.associateBy { it.id }
            val linhas = lancs.map { l ->
                val c = catPorId[l.categoriaId]
                LinhaGasto(
                    l, c?.nome ?: "—", c?.tipo ?: "", l.fornecedorId?.let { fornPorId[it]?.nome },
                    CalculoGastos.vencido(l.situacao, LocalDate.parse(l.vencimento), hoje),
                )
            }
            val resumo = CalculoGastos.resumir(
                linhas.map { GastoCalc(it.lancamento.valorCent, it.tipo, it.lancamento.situacao, LocalDate.parse(it.lancamento.vencimento)) },
                hoje,
            )
            val pendentes = abertos.filter { it.situacao == SituacaoLancamento.PENDENTE }
            EstadoGastos(
                mes, resumo, linhas,
                aPagarTotalCent = pendentes.sumOf { it.valorCent },
                aPagarVencidoCent = pendentes.filter { LocalDate.parse(it.vencimento).isBefore(hoje) }.sumOf { it.valorCent },
            )
        }
    }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        EstadoGastos(YearMonth.from(br.com.comprovantesistem.domain.Datas.hoje()), CalculoGastos.resumir(emptyList(), br.com.comprovantesistem.domain.Datas.hoje()), emptyList(), 0, 0),
    )

    val formas: StateFlow<List<FormaPagamentoEntity>> = formasRepo.listarTodas()
        .map { l -> l.filter { it.ativa } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun mesAnterior() = _mes.update { it.minusMonths(1) }
    fun mesSeguinte() = _mes.update { it.plusMonths(1) }

    private fun resultado(erro: String?, ok: String) {
        mensagem.value = erro ?: ok
    }

    fun pagar(id: String, data: String, formaId: String?, aoConcluir: (String?) -> Unit) {
        val dia = Datas.parse(data) ?: return aoConcluir("Data inválida (use DD/MM/AAAA).")
        viewModelScope.launch {
            val erro = repo.pagar(id, dia, formaId)
            if (erro == null) resultado(null, "Pagamento registrado.")
            aoConcluir(erro)
        }
    }

    fun desfazerPagamento(id: String) = viewModelScope.launch { resultado(repo.desfazerPagamento(id), "Pagamento desfeito.") }
    fun confirmarPrevisao(id: String) = viewModelScope.launch { resultado(repo.confirmarPrevisao(id), "Previsão confirmada como conta a pagar.") }
    fun cancelar(id: String) = viewModelScope.launch { resultado(repo.cancelar(id), "Lançamento cancelado.") }
}

data class GastoForm(
    val categoriaId: String? = null,
    val fornecedorId: String? = null,
    val descricao: String = "",
    val valor: String = "",
    val competencia: String = Datas.formatar(Datas.hoje()),
    val vencimento: String = Datas.formatar(Datas.hoje()),
    val situacao: String = SituacaoLancamento.PENDENTE,
    val formaId: String? = null,
    val repeticoes: String = "1",
    val observacoes: String = "",
)

data class EstadoGastoForm(
    val form: GastoForm = GastoForm(),
    /** true quando está editando uma conta já salva. */
    val editando: Boolean = false,
    /** true quando a conta editada já está paga (só nome, fornecedor e observações mudam). */
    val editandoPaga: Boolean = false,
    val erros: Map<String, String> = emptyMap(),
    val salvo: Boolean = false,
    val aviso: String? = null,
)

@HiltViewModel
class GastoFormViewModel @Inject constructor(
    private val repo: GastosRepository,
    formasRepo: FormaPagamentoRepository,
    estadoSalvo: androidx.lifecycle.SavedStateHandle,
) : ViewModel() {
    private val idEditado: String? = estadoSalvo.get<String>("id")?.takeIf { it.isNotBlank() }

    private val _estado = MutableStateFlow(EstadoGastoForm())
    val estado: StateFlow<EstadoGastoForm> = _estado.asStateFlow()

    val categorias: StateFlow<List<CategoriaGastoEntity>> = repo.categorias()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val fornecedores: StateFlow<List<FornecedorEntity>> = repo.fornecedores()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val formas: StateFlow<List<FormaPagamentoEntity>> = formasRepo.listarTodas()
        .map { l -> l.filter { it.ativa } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            repo.garantirCategoriasPadrao()
            idEditado?.let { id ->
                repo.obter(id)?.let { l ->
                    _estado.update {
                        it.copy(
                            editando = true,
                            editandoPaga = l.situacao == SituacaoLancamento.PAGA,
                            form = GastoForm(
                                categoriaId = l.categoriaId, fornecedorId = l.fornecedorId, descricao = l.descricao,
                                valor = Dinheiro.paraCampo(l.valorCent),
                                competencia = Datas.isoParaTela(l.dataCompetencia), vencimento = Datas.isoParaTela(l.vencimento),
                                situacao = l.situacao, formaId = l.formaPagamentoId, repeticoes = "1",
                                observacoes = l.observacoes.orEmpty(),
                            ),
                        )
                    }
                }
            }
        }
    }

    fun alterar(bloco: (GastoForm) -> GastoForm) = _estado.update { it.copy(form = bloco(it.form)) }

    fun novaCategoria(nome: String, tipo: String, aoConcluir: (String?) -> Unit) {
        viewModelScope.launch { aoConcluir(repo.criarCategoria(nome, tipo)) }
    }

    fun novoFornecedor(nome: String, aoConcluir: (String?) -> Unit) {
        viewModelScope.launch { aoConcluir(repo.criarFornecedor(nome)) }
    }

    fun salvar() {
        val f = _estado.value.form
        if (_estado.value.editandoPaga) {
            // conta paga: só nome, fornecedor e observações mudam; os demais campos são ignorados
            viewModelScope.launch {
                val hoje = Datas.hoje()
                val r = repo.editar(idEditado!!, LancamentoParaSalvar(f.categoriaId, f.fornecedorId, f.descricao, 1, hoje, hoje, f.situacao, null, 1, f.observacoes))
                when (r) {
                    ResultadoGasto.Sucesso -> _estado.update { it.copy(salvo = true, erros = emptyMap()) }
                    is ResultadoGasto.Invalido -> _estado.update { it.copy(erros = r.erros) }
                }
            }
            return
        }
        val erros = mutableMapOf<String, String>()
        val competencia = Datas.parse(f.competencia) ?: run { erros["competencia"] = "Data inválida (DD/MM/AAAA)."; null }
        val vencimento = Datas.parse(f.vencimento) ?: run { erros["vencimento"] = "Data inválida (DD/MM/AAAA)."; null }
        val valor = Dinheiro.paraCentavos(f.valor)
        if (valor == null) erros["valor"] = "Valor inválido (ex.: 1500,00)."
        val repeticoes = f.repeticoes.trim().toIntOrNull()
        if (repeticoes == null) erros["repeticoes"] = "Informe um número de meses."
        if (erros.isNotEmpty() || competencia == null || vencimento == null) {
            _estado.update { it.copy(erros = erros) }
            return
        }
        viewModelScope.launch {
            val dados = LancamentoParaSalvar(
                f.categoriaId, f.fornecedorId, f.descricao, valor, competencia, vencimento,
                f.situacao, f.formaId, repeticoes ?: 1, f.observacoes,
            )
            val r = if (idEditado != null) repo.editar(idEditado, dados) else repo.criar(dados, dataPagamentoInicial = vencimento)
            when (r) {
                ResultadoGasto.Sucesso -> _estado.update { it.copy(salvo = true, erros = emptyMap()) }
                is ResultadoGasto.Invalido -> _estado.update { it.copy(erros = r.erros) }
            }
        }
    }
}
