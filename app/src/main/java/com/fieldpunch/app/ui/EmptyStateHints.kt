package com.fieldpunch.app.ui

object EmptyStateHints {
    const val PROJECTS_HINT = "Click to create new project"
    const val PUNCH_HINT = "Click + to add a punch list item"

    fun showProjectsHint(loaded: Boolean, projectCount: Int): Boolean =
        loaded && projectCount == 0

    fun showPunchListHint(activeItemCount: Int): Boolean = activeItemCount == 0
}
