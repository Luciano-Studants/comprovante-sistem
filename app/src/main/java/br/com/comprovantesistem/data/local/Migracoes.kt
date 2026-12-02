package br.com.comprovantesistem.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Migrações do banco, em ordem. A versão 1 é a base da primeira versão distribuída; qualquer mudança de
 * esquema depois dela precisa de uma Migration aqui (nunca apagar dados do usuário numa atualização).
 */
object Migracoes {
    /** 1 -> 2: gastos (categorias, fornecedores e lançamentos). Só acrescenta tabelas; dados existentes intactos. */
    val DE_1_PARA_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""CREATE TABLE IF NOT EXISTS `categoria_gasto` (`id` TEXT NOT NULL, `nome` TEXT NOT NULL, `tipo` TEXT NOT NULL, `ativa` INTEGER NOT NULL, `padrao` INTEGER NOT NULL, `criado_em` TEXT NOT NULL, PRIMARY KEY(`id`))""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_categoria_gasto_nome` ON `categoria_gasto` (`nome`)""")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `fornecedor` (`id` TEXT NOT NULL, `nome` TEXT NOT NULL, `telefone` TEXT, `observacoes` TEXT, `ativo` INTEGER NOT NULL, `criado_em` TEXT NOT NULL, `dispositivo_id` TEXT NOT NULL, PRIMARY KEY(`id`))""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_fornecedor_nome` ON `fornecedor` (`nome`)""")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `lancamento` (`id` TEXT NOT NULL, `categoria_id` TEXT NOT NULL, `fornecedor_id` TEXT, `descricao` TEXT NOT NULL, `valor_cent` INTEGER NOT NULL, `data_competencia` TEXT NOT NULL, `vencimento` TEXT NOT NULL, `situacao` TEXT NOT NULL, `data_pagamento` TEXT, `forma_pagamento_id` TEXT, `grupo_recorrencia_id` TEXT, `numero_recorrencia` INTEGER, `observacoes` TEXT, `criado_em` TEXT NOT NULL, `dispositivo_id` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`categoria_id`) REFERENCES `categoria_gasto`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`fornecedor_id`) REFERENCES `fornecedor`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`forma_pagamento_id`) REFERENCES `forma_pagamento`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_lancamento_categoria_id` ON `lancamento` (`categoria_id`)""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_lancamento_fornecedor_id` ON `lancamento` (`fornecedor_id`)""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_lancamento_forma_pagamento_id` ON `lancamento` (`forma_pagamento_id`)""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_lancamento_data_competencia` ON `lancamento` (`data_competencia`)""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_lancamento_situacao` ON `lancamento` (`situacao`)""")
        }
    }

    val TODAS: Array<Migration> = arrayOf(DE_1_PARA_2)
}
