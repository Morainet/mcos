package com.morainet.mcos.android.demo

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.view.View
import androidx.core.animation.doOnEnd
import androidx.core.splashscreen.SplashScreenViewProvider

private const val FADE_DURATION_MS = 160L

internal fun SplashScreenViewProvider.animateToWorkspace(onFinished: () -> Unit) {
    if (!ValueAnimator.areAnimatorsEnabled()) {
        remove()
        onFinished()
        return
    }

    ObjectAnimator.ofFloat(view, View.ALPHA, 0f).apply {
        duration = FADE_DURATION_MS
        doOnEnd {
            remove()
            onFinished()
        }
        start()
    }
}
