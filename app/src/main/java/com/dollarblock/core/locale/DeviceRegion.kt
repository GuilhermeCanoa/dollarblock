package com.dollarblock.core.locale

import android.content.Context
import android.content.res.Resources
import android.telephony.TelephonyManager
import com.dollarblock.BuildConfig
import java.io.File

/**
 * País onde o aparelho está, para escolher a moeda (ver
 * [com.dollarblock.domain.model.AppCurrency.forRegion]).
 *
 * Ordem: país do chip → país da rede celular → região do idioma do celular. O idioma vem
 * por último porque muito brasileiro usa o celular em inglês (en-US) — pelo idioma, ele
 * viraria americano. Nenhuma das leituras pede permissão.
 *
 * Só em debug, um país forçado em `files/debug_region` vence tudo (o emulador vem com chip
 * "us" e sem root): `adb shell run-as com.dollarblock sh -c 'echo BR > files/debug_region'`.
 */
object DeviceRegion {

    private const val DEBUG_REGION_FILE = "debug_region"

    fun current(context: Context): String {
        debugOverride(context)?.let { return it }
        val telephony = context.getSystemService(TelephonyManager::class.java)
        return pick(
            telephony?.simCountryIso,
            telephony?.networkCountryIso,
            // `Resources.getSystem()` ignora o override de idioma por app (ver LocaleManager).
            Resources.getSystem().configuration.locales[0]?.country,
        )
    }

    /** Primeiro código não vazio, em maiúsculas; vazio se nenhum. Puro, para teste em JVM. */
    fun pick(vararg candidates: String?): String =
        candidates.firstOrNull { !it.isNullOrBlank() }?.trim()?.uppercase().orEmpty()

    private fun debugOverride(context: Context): String? {
        if (!BuildConfig.DEBUG) return null
        val file = File(context.filesDir, DEBUG_REGION_FILE)
        return runCatching { if (file.exists()) file.readText() else null }.getOrNull()
            ?.let { pick(it) }
            ?.takeIf { it.isNotEmpty() }
    }
}
