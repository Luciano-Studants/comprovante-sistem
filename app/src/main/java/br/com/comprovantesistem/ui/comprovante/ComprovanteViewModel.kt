package br.com.comprovantesistem.ui.comprovante

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.comprovantesistem.comprovante.ComprovanteArquivos
import br.com.comprovantesistem.comprovante.FormatoArquivo
import br.com.comprovantesistem.data.local.entity.ComprovanteEntity
import br.com.comprovantesistem.data.repository.ComprovanteRepository
import br.com.comprovantesistem.domain.comprovante.ComprovanteDados
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class EstadoComprovante(
    val carregando: Boolean = true,
    val atual: ComprovanteEntity? = null,
    val dados: ComprovanteDados? = null,
    val versoes: List<ComprovanteEntity> = emptyList(),
    val imagem: Bitmap? = null,
    val mensagem: String? = null,
)

@HiltViewModel
class ComprovanteViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: ComprovanteRepository,
    private val arquivos: ComprovanteArquivos,
) : ViewModel() {
    private val _estado = MutableStateFlow(EstadoComprovante())
    val estado: StateFlow<EstadoComprovante> = _estado.asStateFlow()

    init {
        viewModelScope.launch { abrir(checkNotNull(savedStateHandle.get<String>("id"))) }
    }

    private suspend fun abrir(id: String) {
        val c = repo.obter(id)
        if (c == null) {
            _estado.update { it.copy(carregando = false, mensagem = "Comprovante não encontrado.") }
            return
        }
        val dados = repo.dados(c)
        val versoes = repo.versoesDe(c)
        val imagem = withContext(Dispatchers.Default) {
            runCatching { arquivos.bytes(dados, FormatoArquivo.PNG).let { BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull()
        }
        _estado.update { EstadoComprovante(false, c, dados, versoes, imagem, if (imagem == null) "Não foi possível desenhar o comprovante." else null) }
    }

    fun abrirVersao(id: String) {
        viewModelScope.launch { abrir(id) }
    }

    /** Gera o arquivo e devolve a Intent do seletor de compartilhamento (null em caso de falha). */
    suspend fun prepararCompartilhar(formato: FormatoArquivo) = estado.value.dados?.let { d ->
        withContext(Dispatchers.IO) { runCatching { arquivos.intentCompartilhar(d, formato) }.getOrNull() }
    }

    fun nomeSugerido(formato: FormatoArquivo): String =
        estado.value.dados?.let { arquivos.nomeArquivo(it, formato) } ?: "comprovante.${formato.extensao}"

    fun salvar(formato: FormatoArquivo, destino: Uri?) {
        val d = estado.value.dados ?: return
        if (destino == null) return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { arquivos.salvar(d, formato, destino) }
            _estado.update { it.copy(mensagem = if (ok) "Arquivo salvo." else "Não foi possível salvar o arquivo.") }
        }
    }

    fun mensagemLida() = _estado.update { it.copy(mensagem = null) }
}
