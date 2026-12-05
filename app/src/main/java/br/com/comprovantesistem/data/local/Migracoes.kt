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

    /** 2 -> 3: compras, itens de compra e histórico de custo do produto. Só acrescenta tabelas. */
    val DE_2_PARA_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""CREATE TABLE IF NOT EXISTS `compra` (`id` TEXT NOT NULL, `fornecedor_id` TEXT, `data_compra` TEXT NOT NULL, `frete_cent` INTEGER NOT NULL, `seguro_cent` INTEGER NOT NULL, `outros_cent` INTEGER NOT NULL, `desconto_geral_cent` INTEGER NOT NULL, `criterio_rateio` TEXT NOT NULL, `total_cent` INTEGER NOT NULL, `situacao` TEXT NOT NULL, `lancamento_id` TEXT, `observacoes` TEXT, `criado_em` TEXT NOT NULL, `dispositivo_id` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`fornecedor_id`) REFERENCES `fornecedor`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_compra_fornecedor_id` ON `compra` (`fornecedor_id`)""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_compra_data_compra` ON `compra` (`data_compra`)""")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `compra_item` (`id` TEXT NOT NULL, `compra_id` TEXT NOT NULL, `produto_id` TEXT NOT NULL, `qtd_milli` INTEGER NOT NULL, `preco_unit_cent` INTEGER NOT NULL, `desconto_item_cent` INTEGER NOT NULL, `entrada_rateada_cent` INTEGER NOT NULL, `desconto_geral_rateado_cent` INTEGER NOT NULL, `custo_total_cent` INTEGER NOT NULL, `custo_unit_cent` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`compra_id`) REFERENCES `compra`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`produto_id`) REFERENCES `produto`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_compra_item_compra_id` ON `compra_item` (`compra_id`)""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_compra_item_produto_id` ON `compra_item` (`produto_id`)""")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `custo_produto_historico` (`id` TEXT NOT NULL, `produto_id` TEXT NOT NULL, `compra_item_id` TEXT NOT NULL, `custo_unit_cent` INTEGER NOT NULL, `data_vigencia` TEXT NOT NULL, `criado_em` TEXT NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`produto_id`) REFERENCES `produto`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , FOREIGN KEY(`compra_item_id`) REFERENCES `compra_item`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_custo_produto_historico_produto_id` ON `custo_produto_historico` (`produto_id`)""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_custo_produto_historico_compra_item_id` ON `custo_produto_historico` (`compra_item_id`)""")
        }
    }

    val DE_3_PARA_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""CREATE TABLE IF NOT EXISTS `parametros_precificacao` (`id` TEXT NOT NULL, `impostos_bp` INTEGER NOT NULL, `comissao_bp` INTEGER NOT NULL, `taxa_pagamento_bp` INTEGER NOT NULL, `taxa_fixa_cent` INTEGER NOT NULL, `embalagem_cent` INTEGER NOT NULL, `margem_desejada_bp` INTEGER NOT NULL, `volume_previsto_milli` INTEGER NOT NULL, `fixas_mensais_cent` INTEGER, `atualizado_em` TEXT NOT NULL, PRIMARY KEY(`id`))""")
        }
    }

    /** 4 -> 5: produto ganha tamanho, cor, unidade e fornecedor. Só acrescenta colunas. */
    val DE_4_PARA_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `tamanho` TEXT""")
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `cor` TEXT""")
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `unidade` TEXT NOT NULL DEFAULT 'un'""")
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `fornecedor_id` TEXT""")
        }
    }

    /** 5 -> 6: estoque por produto (opcional) e histórico de movimentos. Só acrescenta. */
    val DE_5_PARA_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `controla_estoque` INTEGER NOT NULL DEFAULT 0""")
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `estoque_milli` INTEGER NOT NULL DEFAULT 0""")
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `estoque_minimo_milli` INTEGER NOT NULL DEFAULT 0""")
            db.execSQL("""CREATE TABLE IF NOT EXISTS `movimento_estoque` (`id` TEXT NOT NULL, `produto_id` TEXT NOT NULL, `tipo` TEXT NOT NULL, `qtd_milli` INTEGER NOT NULL, `saldo_apos_milli` INTEGER NOT NULL, `motivo` TEXT, `venda_id` TEXT, `compra_id` TEXT, `criado_em` TEXT NOT NULL, `dispositivo_id` TEXT NOT NULL, PRIMARY KEY(`id`))""")
            db.execSQL("""CREATE INDEX IF NOT EXISTS `index_movimento_estoque_produto_id` ON `movimento_estoque` (`produto_id`)""")
        }
    }

    /** 6 -> 7: meta de faturamento por mês. Só acrescenta. */
    val DE_6_PARA_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""CREATE TABLE IF NOT EXISTS `meta_mes` (`mes` TEXT NOT NULL, `valor_cent` INTEGER NOT NULL, `atualizado_em` TEXT NOT NULL, PRIMARY KEY(`mes`))""")
        }
    }

    /** 7 -> 8: foto do produto (nome do arquivo guardado no aparelho). Só acrescenta. */
    val DE_7_PARA_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""ALTER TABLE `produto` ADD COLUMN `foto_arquivo` TEXT""")
        }
    }

    /** 8 -> 9: controle da sincronização com a nuvem. Só acrescenta. */
    val DE_8_PARA_9 = object : Migration(8, 9) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("""CREATE TABLE IF NOT EXISTS `sync_estado` (`tabela` TEXT NOT NULL, `chave` TEXT NOT NULL, `hash` TEXT NOT NULL, PRIMARY KEY(`tabela`, `chave`))""")
        }
    }

    val TODAS: Array<Migration> = arrayOf(DE_1_PARA_2, DE_2_PARA_3, DE_3_PARA_4, DE_4_PARA_5, DE_5_PARA_6, DE_6_PARA_7, DE_7_PARA_8, DE_8_PARA_9)
}
