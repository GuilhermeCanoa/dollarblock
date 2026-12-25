package com.dollarblock.core.analytics

/**
 * Única saída de métricas do app (E22). Nenhuma feature importa o SDK direto, e o
 * `DollarBlockAccessibilityService` não pode depender deste pacote — o `pre-release-check.sh`
 * confere as duas regras.
 */
interface Analytics {
    fun log(event: AnalyticsEvent)

    /** Quantos apps estão na conta, em faixa ([appCountBucket]). */
    fun setMonitoredApps(count: Int)

    /** Liga ou desliga o envio. Desligado, o SDK descarta os eventos. */
    fun setCollectionEnabled(enabled: Boolean)

    /** Troca o identificador da instalação e descarta o que ainda não foi enviado. */
    fun resetIdentity()
}
