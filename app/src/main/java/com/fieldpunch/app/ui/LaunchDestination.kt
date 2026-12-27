package com.fieldpunch.app.ui

import android.os.Bundle

object LaunchDestination {
    const val PROJECTS = "projects"

    fun startDestination(): String = PROJECTS

    fun shouldReturnToProjectsOnLauncherReopen(
        action: String?,
        categories: Collection<String>,
    ): Boolean {
        return action == ACTION_MAIN && categories.contains(CATEGORY_LAUNCHER)
    }

    fun shouldResetOnCreate(
        savedInstanceStatePresent: Boolean,
        changingConfigurations: Boolean,
        pendingExternalResult: Boolean,
    ): Boolean {
        // Fresh process starts already open on the projects homepage.
        // Keep the current screen for rotation and for returning from camera/gallery pickers.
        // After process death, reopening the app should land on the projects homepage.
        return savedInstanceStatePresent && !changingConfigurations && !pendingExternalResult
    }

    fun hasPendingExternalResult(savedInstanceState: Bundle?): Boolean {
        if (savedInstanceState == null) return false
        return bundleHasPendingResult(savedInstanceState)
    }

    private fun bundleHasPendingResult(bundle: Bundle): Boolean {
        val launched = bundle.getStringArrayList(LAUNCHED_KEYS)
        if (!launched.isNullOrEmpty()) return true
        val pending = bundle.getBundle(PENDING_RESULT)
        if (pending != null && !pending.isEmpty) return true
        for (key in bundle.keySet()) {
            val child = runCatching { bundle.getBundle(key) }.getOrNull() ?: continue
            if (bundleHasPendingResult(child)) return true
        }
        return false
    }

    private const val ACTION_MAIN = "android.intent.action.MAIN"
    private const val CATEGORY_LAUNCHER = "android.intent.category.LAUNCHER"
    private const val LAUNCHED_KEYS = "KEY_COMPONENT_ACTIVITY_LAUNCHED_KEYS"
    private const val PENDING_RESULT = "KEY_COMPONENT_ACTIVITY_PENDING_RESULT"
}
