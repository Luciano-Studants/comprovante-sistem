package br.com.comprovantesistem.ui.vendas

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.data.local.entity.ClienteEntity
import br.com.comprovantesistem.data.local.entity.FormaPagamentoEntity
import br.com.comprovantesistem.data.local.entity.Sentido
import br.com.comprovantesistem.data.local.entity.ProdutoEntity
import br.com.comprovantesistem.data.local.entity.Status
import br.com.comprovantesistem.data.local.entity.TipoDesconto
import br.com.comprovantesistem.data.local.entity.VendaListagem
import br.com.comprovantesistem.data.local.dao.LojaPerfilDao
import br.com.comprovantesistem.data.local.entity.EstadoMensagem
import br.com.comprovantesistem.data.repository.ClienteRepository
import br.com.comprovantesistem.data.repository.ComprovanteRepository
import br.com.comprovantesistem.data.repository.MensagemRepository
import br.com.comprovantesistem.data.repository.ResultadoEmissao
import br.com.comprovantesistem.domain.mensagens.ContextoMensagem
import br.com.comprovantesistem.domain.mensagens.MensagensCliente
import br.com.comprovantesistem.domain.mensagens.TipoMensagem
import kotlinx.coroutines.flow.first
import br.com.comprovantesistem.data.repository.FormaPagamentoRepository
import br.com.comprovantesistem.data.repository.OperacaoFinanceiraRepository
import br.com.comprovantesistem.data.repository.ResultadoOperacao
import br.com.comprovantesistem.data.repository.TipoAjuste
import br.com.comprovantesistem.data.repository.ProdutoRepository
import br.com.comprovantesistem.data.repository.ResultadoVenda
import br.com.comprovantesistem.data.repository.VendaDetalhe
import br.com.comprovantesistem.data.repository.VendaRepository
import br.com.comprovantesistem.domain.Datas
import br.com.comprovantesistem.domain.Dinheiro
import br.com.comprovantesistem.domain.Numeros
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class VendasViewModel @Inject constructor(repo: VendaRepository, hoje: br.com.comprovantesistem.data.repository.HojeRepository) : ViewModel() {
    val situacoes: StateFlow<Map<String, br.com.comprovantesistem.domain.hoje.SituacaoVenda>> = hoje.situacoes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val vendas: StateFlow<List<VendaListagem>> = repo.listagem()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

/** Estado da tela além do formulário. */
data class EstadoTelaVenda(
    val carregando: Boolean = false,
    val mensagem: String? = null,
    val erro: String? = null,
    val finalizadaId: String? = null,
    val descartada: Boolean = false,
)

@HiltViewModel
class VendaFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: VendaRepository,
    private val clienteRepo: ClienteRepository,
    produtoRepo: ProdutoRepository,
    private val comprovantes: ComprovanteRepository,
    private val arquivos: br.com.comprovantesistem.comprovante.ComprovanteArquivos,
) : ViewModel() {

    private val _form = MutableStateFlow(VendaFormState())
    val form: StateFlow<VendaFormState> = _form.asStateFlow()

    private val _tela = MutableStateFlow(EstadoTelaVenda())
    val tela: StateFlow<EstadoTelaVenda> = _tela.asStateFlow()

    val termoCliente = MutableStateFlow("")
    val termoProduto = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    val clientes: StateFlow<List<ClienteEntity>> = termoCliente
        .flatMapLatest { clienteRepo.buscar(it.trim()) }
        .map { lista -> lista.filter { it.ativo } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    /** Avisos de estoque: itens da venda acima do que existe em estoque (só para produtos que controlam estoque). */
    val avisosEstoque: StateFlow<List<String>> = form
        .map { f ->
            f.itens.mapNotNull { item ->
                val p = item.produtoId?.let { produtoRepo.obter(it) } ?: return@mapNotNull null
                val qtd = Numeros.paraMilli(item.qtd) ?: return@mapNotNull null
                if (p.controlaEstoque && qtd > p.estoqueMilli) {
                    val tem = Numeros.milliParaCampo(maxOf(p.estoqueMilli, 0L))
                    "${p.nomeCompleto()}: você está vendendo ${Numeros.milliParaCampo(qtd)}, mas o estoque tem $tem."
                } else null
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val produtos: StateFlow<List<ProdutoEntity>> = termoProduto
        .flatMapLatest { produtoRepo.buscar(it.trim()) }
        .map { lista -> lista.filter { it.ativo } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        val id: String? = savedStateHandle["id"]
        if (id != null) carregarRascunho(id)
        val clienteInicial: String? = savedStateHandle["cliente"]
        if (clienteInicial != null) {
            viewModelScope.launch { clienteRepo.obter(clienteInicial)?.let { escolherCliente(it) } }
        }
    }

    /** Veio da pasta de um cliente: o passo "Quem está comprando?" já está respondido. */
    val clienteDaPasta: Boolean = savedStateHandle.get<String>("cliente") != null

    private fun carregarRascunho(id: String) {
        viewModelScope.launch {
            _tela.update { it.copy(carregando = true) }
            val c = repo.carregar(id)
            if (c == null || c.venda.status != Status.RASCUNHO) {
                _tela.update { it.copy(carregando = false, erro = "Venda em andamento não encontrada ou já concluída.") }
                return@launch
            }
            val venc = c.vencimentos
            val umaAVista = venc.size == 1 && venc[0].dataPrevista == c.venda.dataVenda
            val estado = VendaFormState(
                id = c.venda.id,
                cliente = c.cliente,
                dataVenda = Datas.isoParaTela(c.venda.dataVenda),
                itens = c.itens.map { i ->
                    ItemForm(
                        produtoId = i.produtoId,
                        descricao = i.descricao,
                        codigo = i.codigo,
                        custoUnitCent = i.custoUnitCent,
                        qtd = Numeros.milliParaCampo(i.qtdMilli),
                        preco = Dinheiro.paraCampo(i.precoUnitCent),
                        tipoDesconto = when (i.descontoItemTipo) {
                            TipoDesconto.PERCENTUAL -> TipoDescontoForm.PERCENTUAL
                            TipoDesconto.FIXO -> TipoDescontoForm.FIXO
                            else -> TipoDescontoForm.NENHUM
                        },
                        valorDesconto = textoDesconto(i.descontoItemTipo, i.descontoItemValor),
                    )
                },
                descontoGeralTipo = when (c.venda.descontoGeralTipo) {
                    TipoDesconto.PERCENTUAL -> TipoDescontoForm.PERCENTUAL
                    TipoDesconto.FIXO -> TipoDescontoForm.FIXO
                    else -> TipoDescontoForm.NENHUM
                },
                descontoGeral = textoDesconto(c.venda.descontoGeralTipo, c.venda.descontoGeralValor),
                modo = if (venc.isEmpty() || umaAVista) ModoPagamento.A_VISTA else ModoPagamento.PERSONALIZADO,
                vencimentos = if (venc.isEmpty() || umaAVista) {
                    emptyList()
                } else {
                    venc.map { VencimentoForm(valor = Dinheiro.paraCampo(it.valorCent), data = Datas.isoParaTela(it.dataPrevista)) }
                },
                observacoes = c.venda.observacoes.orEmpty(),
            )
            _form.value = estado
            _tela.update { it.copy(carregando = false) }
        }
    }

    private fun textoDesconto(tipo: String?, valor: Long?): String = when {
        valor == null -> ""
        tipo == TipoDesconto.PERCENTUAL -> Numeros.basisPointsParaCampo(valor)
        tipo == TipoDesconto.FIXO -> Dinheiro.paraCampo(valor)
        else -> ""
    }

    fun alterar(transformar: (VendaFormState) -> VendaFormState) {
        _form.update(transformar)
        _tela.update { it.copy(erro = null, mensagem = null) }
    }

    fun alterarItem(chave: String, transformar: (ItemForm) -> ItemForm) {
        alterar { f -> f.copy(itens = f.itens.map { if (it.chave == chave) transformar(it) else it }) }
    }

    fun removerItem(chave: String) {
        alterar { f -> f.copy(itens = f.itens.filterNot { it.chave == chave }) }
    }

    fun adicionarProduto(p: ProdutoEntity) {
        alterar { f ->
            f.copy(
                itens = f.itens + ItemForm(
                    produtoId = p.id,
                    descricao = p.nomeCompleto(),
                    codigo = p.codigo,
                    custoUnitCent = p.custoCent,
                    preco = Dinheiro.paraCampo(p.precoCent),
                ),
            )
        }
    }

    /** Devolve a mensagem de erro, ou null se o item avulso foi adicionado. Produto avulso não movimenta estoque. */
    fun adicionarAvulso(descricao: String, preco: String): String? {
        if (descricao.isBlank()) return "Informe a descrição."
        if (Dinheiro.paraCentavos(preco) == null) return "Informe um preço válido."
        alterar { f -> f.copy(itens = f.itens + ItemForm(descricao = descricao.trim(), preco = preco.trim())) }
        return null
    }

    fun adicionarParcelaPersonalizada() {
        alterar { f ->
            // Sugere o mês seguinte ao da última parcela (ou da venda); o usuário pode ajustar.
            val base = f.vencimentos.lastOrNull()?.data?.let { Datas.parse(it) } ?: Datas.parse(f.dataVenda)
            val sugerida = base?.plusMonths(1)?.let { Datas.formatar(it) }.orEmpty()
            f.copy(vencimentos = f.vencimentos + VencimentoForm(data = sugerida))
        }
    }

    fun alterarParcela(chave: String, transformar: (VencimentoForm) -> VencimentoForm) {
        alterar { f -> f.copy(vencimentos = f.vencimentos.map { if (it.chave == chave) transformar(it) else it }) }
    }

    fun removerParcela(chave: String) {
        alterar { f -> f.copy(vencimentos = f.vencimentos.filterNot { it.chave == chave }) }
    }

    fun escolherCliente(c: ClienteEntity) = alterar { it.copy(cliente = c) }

    fun usarClienteAvulso() {
        viewModelScope.launch { escolherCliente(clienteRepo.clienteAvulso()) }
    }

    /** Soma [delta] à quantidade do produto (adiciona se ainda não está na venda; remove se chegar a zero). */
    fun ajustarProduto(p: ProdutoEntity, delta: Int) {
        val atual = _form.value.itens.firstOrNull { it.produtoId == p.id }
        if (atual == null) {
            if (delta > 0) adicionarProduto(p)
        } else {
            ajustarItem(atual.chave, delta)
        }
    }

    fun ajustarItem(chave: String, delta: Int) {
        val item = _form.value.itens.firstOrNull { it.chave == chave } ?: return
        val novo = (Numeros.paraMilli(item.qtd) ?: 1000L) + delta * 1000L
        if (novo <= 0) removerItem(chave) else alterarItem(chave) { it.copy(qtd = Numeros.milliParaCampo(novo)) }
    }

    fun reiniciar() {
        _form.value = VendaFormState()
        _tela.value = EstadoTelaVenda()
    }

    /** Emite o comprovante da venda concluída e devolve os dados para compartilhar/salvar. */
    private suspend fun dadosDoComprovante(): br.com.comprovantesistem.domain.comprovante.ComprovanteDados? {
        val vid = _tela.value.finalizadaId ?: return null
        val r = comprovantes.emitirVenda(vid) as? ResultadoEmissao.Sucesso ?: return null
        val c = comprovantes.obter(r.comprovanteId) ?: return null
        return comprovantes.dados(c)
    }

    suspend fun intentComprovante(whatsapp: Boolean): android.content.Intent? {
        val d = dadosDoComprovante() ?: return null
        val fone = _form.value.cliente?.telefone?.takeIf { it.isNotBlank() }
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (whatsapp) arquivos.intentWhatsApp(d, br.com.comprovantesistem.comprovante.FormatoArquivo.PNG, fone)
                else arquivos.intentCompartilhar(d, br.com.comprovantesistem.comprovante.FormatoArquivo.PDF)
            }.getOrNull()
        }
    }

    suspend fun nomePdf(): String {
        val d = dadosDoComprovante() ?: return "comprovante.pdf"
        return arquivos.nomeArquivo(d, br.com.comprovantesistem.comprovante.FormatoArquivo.PDF)
    }

    fun salvarPdf(destino: android.net.Uri?) {
        if (destino == null) return
        viewModelScope.launch {
            val d = dadosDoComprovante()
            val ok = d != null && kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                arquivos.salvar(d, br.com.comprovantesistem.comprovante.FormatoArquivo.PDF, destino)
            }
            _tela.update { it.copy(mensagem = if (ok) "PDF salvo no aparelho." else "Não foi possível salvar o PDF.") }
        }
    }

    fun salvarRascunho() = persistir(finalizar = false)

    fun finalizar() = persistir(finalizar = true)

    private fun persistir(finalizar: Boolean) {
        val (venda, erro) = _form.value.paraSalvar()
        if (venda == null) {
            _tela.update { it.copy(erro = erro, mensagem = null) }
            return
        }
        viewModelScope.launch {
            _tela.update { it.copy(carregando = true, erro = null, mensagem = null) }
            val r = if (finalizar) repo.finalizar(venda) else repo.salvarRascunho(venda)
            when (r) {
                is ResultadoVenda.Sucesso -> {
                    if (finalizar) {
                        _tela.update { it.copy(carregando = false, finalizadaId = r.id) }
                    } else {
                        _form.update { it.copy(id = r.id) }
                        _tela.update { it.copy(carregando = false, mensagem = "Venda guardada.") }
                    }
                }
                is ResultadoVenda.Invalido -> _tela.update { it.copy(carregando = false, erro = r.mensagem) }
            }
        }
    }

    fun descartar() {
        val id = _form.value.id
        viewModelScope.launch {
            if (id != null) repo.descartarRascunho(id)
            _tela.update { it.copy(descartada = true) }
        }
    }
}

enum class OpcaoAjuste { ABATIMENTO, AJUSTE_CREDITO, AJUSTE_DEBITO }

data class EstadoDetalhe(
    val carregando: Boolean = true,
    val detalhe: VendaDetalhe? = null,
    val mensagem: String? = null,
    val processando: Boolean = false,
)

@HiltViewModel
class VendaDetalheViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: VendaRepository,
    private val operacoes: OperacaoFinanceiraRepository,
    private val comprovantes: ComprovanteRepository,
    private val mensagens: MensagemRepository,
    private val perfilDao: LojaPerfilDao,
    formasRepo: FormaPagamentoRepository,
) : ViewModel() {
    private val id: String = checkNotNull(savedStateHandle.get<String>("id"))

    val mensagensRegistradas = mensagens.porVenda(id)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Emite (ou reaproveita) o comprovante de venda; [aoPronto] recebe o id do comprovante. */
    fun emitirVenda(aoPronto: (String) -> Unit) = emitir(aoPronto) { comprovantes.emitirVenda(id) }

    fun emitirPagamento(recebimentoId: String, aoPronto: (String) -> Unit) =
        emitir(aoPronto) { comprovantes.emitirPagamento(id, recebimentoId) }

    private fun emitir(aoPronto: (String) -> Unit, acao: suspend () -> ResultadoEmissao) {
        viewModelScope.launch {
            when (val r = acao()) {
                is ResultadoEmissao.Sucesso -> aoPronto(r.comprovanteId)
                is ResultadoEmissao.Invalido -> _estado.update { it.copy(mensagem = r.mensagem) }
            }
        }
    }

    /** Texto sugerido para o cliente, a partir da situação atual da venda. */
    suspend fun sugerirMensagem(tipo: TipoMensagem): String {
        val d = _estado.value.detalhe ?: return ""
        val loja = perfilDao.atual().first()?.nome ?: "nossa loja"
        val cancelada = d.venda.status == Status.CANCELADA
        val r = d.resumo
        return MensagensCliente.gerar(
            tipo,
            ContextoMensagem(
                lojaNome = loja,
                clienteNome = d.cliente?.nome ?: "",
                vendaNumero = d.venda.numeroOficial?.toString() ?: d.venda.numeroLocal,
                totalCent = d.venda.totalCent,
                recebidoCent = r.recebidoLiquidoCent,
                saldoCent = if (cancelada) 0L else r.saldoCent,
                proximoVencimento = r.proximoVencimento,
                vencidoCent = r.vencidoCent,
                parcelasAtrasadas = r.vencimentosAtrasados,
                maiorAtrasoDias = r.maiorAtrasoDias,
            ),
        )
    }

    fun telefoneCliente(): String? = _estado.value.detalhe?.cliente?.telefone

    fun registrarMensagem(tipo: TipoMensagem, texto: String, compartilhada: Boolean) {
        val d = _estado.value.detalhe ?: return
        viewModelScope.launch {
            mensagens.registrar(
                d.venda.clienteId, d.venda.id, tipo.name, texto,
                if (compartilhada) EstadoMensagem.COMPARTILHADA else EstadoMensagem.PREPARADA,
            )
        }
    }
    private val _estado = MutableStateFlow(EstadoDetalhe())
    val estado: StateFlow<EstadoDetalhe> = _estado.asStateFlow()

    val formas: StateFlow<List<FormaPagamentoEntity>> = formasRepo.listarTodas()
        .map { lista -> lista.filter { it.ativa } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Evita executar a mesma operação duas vezes (toques repetidos). */
    private var ocupado = false

    init {
        viewModelScope.launch { recarregar() }
    }

    private suspend fun recarregar() {
        _estado.update { it.copy(carregando = false, detalhe = repo.detalhe(id)) }
    }

    /** Executa [operacao]; chama [aoConcluir] com a mensagem de erro, ou null em caso de sucesso. */
    private fun executar(
        aoConcluir: (String?) -> Unit,
        mensagemSucesso: String,
        operacao: suspend () -> ResultadoOperacao,
    ) {
        if (ocupado) return
        ocupado = true
        _estado.update { it.copy(processando = true, mensagem = null) }
        viewModelScope.launch {
            try {
                when (val r = operacao()) {
                    is ResultadoOperacao.Sucesso -> {
                        recarregar()
                        _estado.update { it.copy(mensagem = mensagemSucesso) }
                        aoConcluir(null)
                    }
                    is ResultadoOperacao.Invalido -> aoConcluir(r.mensagem)
                }
            } finally {
                ocupado = false
                _estado.update { it.copy(processando = false) }
            }
        }
    }

    fun receber(valor: String, data: String, formaId: String?, referencia: String, aoConcluir: (String?) -> Unit) {
        val cent = Dinheiro.paraCentavos(valor) ?: return aoConcluir("Valor inválido (ex.: 150,00).")
        val dia = Datas.parse(data) ?: return aoConcluir("Data inválida (use DD/MM/AAAA).")
        if (formaId == null) return aoConcluir("Escolha a forma de pagamento.")
        executar(aoConcluir, "Recebimento registrado.") {
            operacoes.registrarRecebimento(id, cent, dia, formaId, referencia)
        }
    }

    fun ajustar(opcao: OpcaoAjuste, valor: String, motivo: String, aoConcluir: (String?) -> Unit) {
        val cent = Dinheiro.paraCentavos(valor) ?: return aoConcluir("Valor inválido (ex.: 20,00).")
        val tipo = if (opcao == OpcaoAjuste.ABATIMENTO) TipoAjuste.ABATIMENTO else TipoAjuste.AJUSTE
        val sentido = if (opcao == OpcaoAjuste.AJUSTE_DEBITO) Sentido.DEBITO else Sentido.CREDITO
        executar(aoConcluir, "Registrado.") {
            operacoes.registrarAjuste(id, tipo, sentido, cent, motivo, Datas.hoje())
        }
    }

    fun cancelar(motivo: String, aoConcluir: (String?) -> Unit) {
        executar(aoConcluir, "Venda cancelada.") { operacoes.cancelarVenda(id, motivo, Datas.hoje()) }
    }

    fun estornar(recebimentoId: String, valor: String, motivo: String, aoConcluir: (String?) -> Unit) {
        val cent = Dinheiro.paraCentavos(valor) ?: return aoConcluir("Valor inválido (ex.: 50,00).")
        executar(aoConcluir, "Recebimento desfeito.") {
            operacoes.estornarRecebimento(recebimentoId, cent, motivo, Datas.hoje())
        }
    }
}
