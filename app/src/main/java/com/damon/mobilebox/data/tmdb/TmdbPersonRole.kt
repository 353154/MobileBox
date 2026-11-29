package com.damon.mobilebox.data.tmdb

/**
 * TMDB `known_for_department` → 中文身份标签。
 *
 * 这份映射原先抄了三份：`TmdbPeople` 两处（热门人物、人物搜索）与 `TmdbSearch` 一处。
 * 三份的映射表本身一致，只有 `Production` 分支在搜索页漏了，同一个人在热门人物页显示
 * 「制片」、在搜索页却落到默认值（D-16）。现在只留这一份。
 *
 * [fallback] 由调用方给，**不在这里固定**：热门人物页的结果绝大多数是演员，默认「演员」；
 * 搜索页的结果可能是任何身份，用更中性的「影人」。两处语境不同，不强行合并成一个默认值。
 */
internal fun tmdbDepartmentLabel(department: String?, fallback: String): String =
    when (department?.trim()) {
        "Acting" -> "演员"
        "Directing" -> "导演"
        "Writing" -> "编剧"
        "Production" -> "制片"
        else -> fallback
    }
