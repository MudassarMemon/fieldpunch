package com.fieldpunch.app.ui

object ProjectCreateWizard {
    const val STEP_COUNT = 5
    const val NAME = 1
    const val DETAILS = 2
    const val COVER = 3
    const val TRADES = 4
    const val SUBCONTRACTORS = 5

    fun canAdvance(step: Int, projectName: String): Boolean =
        step != NAME || projectName.trim().isNotEmpty()

    fun canSkip(step: Int): Boolean = step == DETAILS || step == COVER

    fun next(step: Int): Int = (step + 1).coerceAtMost(STEP_COUNT)

    fun back(step: Int): Int = (step - 1).coerceAtLeast(NAME)

    fun isLast(step: Int): Boolean = step == STEP_COUNT

    fun progress(step: Int): Float = step.coerceIn(NAME, STEP_COUNT).toFloat() / STEP_COUNT.toFloat()

    fun title(step: Int): String = when (step) {
        NAME -> "Project name"
        DETAILS -> "Project details"
        COVER -> "Cover photo"
        TRADES -> "Trades"
        else -> "Subcontractors"
    }
}
