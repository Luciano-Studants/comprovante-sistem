package br.com.comprovantesistem.data.local

import androidx.room.migration.Migration

/**
 * Migrações do banco, em ordem. A versão 1 é a base da primeira versão distribuída; qualquer mudança de
 * esquema depois dela precisa de uma Migration aqui (nunca apagar dados do usuário numa atualização).
 */
object Migracoes {
    val TODAS: Array<Migration> = arrayOf()
}
