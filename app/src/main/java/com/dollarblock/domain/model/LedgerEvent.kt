package com.dollarblock.domain.model

/**
 * Uma linha do livro-razão (E28): toda alteração de configuração e todo momento de decisão do
 * usuário, gravados uma vez e nunca editados. Corrigir algo é gravar um evento novo.
 *
 * O sentido de [oldValue]/[newValue] depende do [type] — ver [LedgerType].
 */
data class LedgerEvent(
    val id: Long = 0,
    val timestamp: Long,
    /** Dia local no momento da escrita: congela o dia mesmo se o fuso mudar depois. */
    val epochDay: Long,
    val type: LedgerType,
    val packageName: String? = null,
    /** Nome do app na hora do evento (o app pode ser desinstalado depois). */
    val appLabel: String? = null,
    val oldValue: String? = null,
    val newValue: String? = null,
    /** Uso do app no dia no momento do evento, quando faz sentido (ex.: troca de limite). */
    val usedMillisAtEvent: Long? = null,
    val source: LedgerSource = LedgerSource.SYSTEM,
    /** JSON pequeno para detalhes raros, sem schema rígido. */
    val meta: String? = null,
)

/**
 * Tipos do livro-razão. Gravados pelo `name`: **nunca renomeie** um valor existente — o
 * histórico gravado deixaria de ser lido (eventos de tipo desconhecido são ignorados).
 */
enum class LedgerType {
    /** Passou a monitorar o app. */
    APP_MONITORED,

    /** Deixou de monitorar o app (continua na lista de desativados). */
    APP_UNMONITORED,

    /** Apagou o app da lista de desativados. */
    APP_REMOVED,

    /** Limite diário: [LedgerEvent.oldValue] → [LedgerEvent.newValue], em minutos; null = sem limite. */
    LIMIT_SET,

    /** Tela de bloqueio: tocou em pagar. `newValue` = valor do passe exibido. */
    BLOCK_PAY_TAPPED,

    /** Tela de bloqueio: abriu o pagamento e desistiu. */
    BLOCK_PAY_CANCELED,

    /** Tela de bloqueio: a cobrança falhou por erro (E17). */
    BLOCK_PAY_FAILED,

    /** Tela de bloqueio: saiu sem pagar. `newValue` = por onde ([BlockExit]). */
    BLOCK_LEFT,

    /** Uma permissão de guarda foi vista desligada. `newValue` = nome da permissão. */
    GUARD_OFF,

    /** Uma permissão de guarda foi vista ligada. `newValue` = nome da permissão. */
    GUARD_ON,

    /** Salário mensal: old → new (decimal); null = sem salário. Muda o preço do minuto. */
    SALARY_SET,

    /** Preferência de moeda: old → new (nome da `CurrencyPreference`). */
    CURRENCY_SET,

    /** O usuário apagou os dados. É sempre o primeiro evento depois de um reset. */
    DATA_RESET,
}

/** De onde partiu a alteração. Mesmo aviso de [LedgerType]: gravado pelo `name`. */
enum class LedgerSource {
    APPS_SCREEN,
    FREE_PASS_DIALOG,
    BLOCK_SCREEN,
    HOME,
    PROFILE,
    SYSTEM,

    /** Gerado na migração v4 → v5 a partir da configuração que existia: data aproximada. */
    MIGRATION,
}

/** Por onde o usuário saiu da tela de bloqueio sem pagar ([LedgerType.BLOCK_LEFT]). */
enum class BlockExit { BACK, EXIT, KEEP_MONEY, STAT }
