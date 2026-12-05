// Which battery settings each phone brand needs changed so Android keeps WAReply running.
// Pure logic, no Android APIs. The screen turns each [Step] into text.
package com.wareply.app.battery

/** Phone brands whose battery managers stop background apps in their own way. */
enum class Brand {
    SAMSUNG,
    XIAOMI,
    HUAWEI,
    OPPO,
    ONEPLUS,
    VIVO,
    REALME,
    GOOGLE,
    OTHER,
}

/** One change to make in the phone's settings. */
enum class Step {
    /** Battery usage set to unrestricted, or "don't optimize". */
    UNRESTRICTED,

    /** The brand's autostart or auto-launch switch. */
    AUTOSTART,

    /** Lock the app in the recent apps screen so "clean up" does not close it. */
    LOCK_RECENTS,

    /** Samsung's sleeping and deep sleeping app lists. */
    SAMSUNG_SLEEP,

    /** Allow background activity in the app's battery page. */
    BACKGROUND_ACTIVITY,

    /** Battery saver off while replies are needed. */
    BATTERY_SAVER,
}

object BrandGuide {
    /**
     * The brand for the values in `Build.MANUFACTURER` and `Build.BRAND`. Sub-brands that share
     * a manufacturer's battery manager map to it, for example Redmi and POCO to Xiaomi.
     */
    fun detect(manufacturer: String?, brand: String? = null): Brand {
        val names = listOf(manufacturer, brand).map { it.orEmpty().trim().lowercase() }
        fun has(vararg words: String) = names.any { name -> words.any { name == it || name.startsWith("$it ") } }
        return when {
            has("samsung") -> Brand.SAMSUNG
            has("xiaomi", "redmi", "poco", "blackshark") -> Brand.XIAOMI
            has("huawei", "honor") -> Brand.HUAWEI
            has("realme") -> Brand.REALME
            has("oneplus") -> Brand.ONEPLUS
            has("oppo") -> Brand.OPPO
            has("vivo", "iqoo") -> Brand.VIVO
            has("google") -> Brand.GOOGLE
            else -> Brand.OTHER
        }
    }

    /** The steps for [brand], in the order to do them. */
    fun steps(brand: Brand): List<Step> = buildList {
        add(Step.UNRESTRICTED)
        when (brand) {
            Brand.SAMSUNG -> {
                add(Step.SAMSUNG_SLEEP)
                add(Step.LOCK_RECENTS)
            }

            Brand.XIAOMI, Brand.HUAWEI, Brand.OPPO, Brand.VIVO, Brand.REALME, Brand.ONEPLUS -> {
                add(Step.AUTOSTART)
                add(Step.BACKGROUND_ACTIVITY)
                add(Step.LOCK_RECENTS)
            }

            Brand.GOOGLE, Brand.OTHER -> Unit
        }
        add(Step.BATTERY_SAVER)
    }

    /**
     * How many of [steps] are done. The battery step counts when Android reports it unrestricted;
     * the others cannot be read from the phone, so they count when the user ticked them.
     */
    fun doneCount(steps: List<Step>, ticked: Set<Step>, unrestricted: Boolean): Int =
        steps.count { isDone(it, ticked, unrestricted) }

    fun isDone(step: Step, ticked: Set<Step>, unrestricted: Boolean): Boolean =
        if (step == Step.UNRESTRICTED) unrestricted else step in ticked

    /** Reads the ticked steps saved as comma separated names, ignoring any it does not know. */
    fun parseTicked(saved: String): Set<Step> =
        saved.split(',').mapNotNull { name -> Step.entries.firstOrNull { it.name == name } }.toSet()

    fun formatTicked(ticked: Set<Step>): String = ticked.joinToString(",") { it.name }
}
