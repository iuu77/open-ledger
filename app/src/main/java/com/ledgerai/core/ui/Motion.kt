package com.ledgerai.core.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object LedgerMotion {
    // 统一使用高阻尼 + 中刚度，减少视觉弹跳和重绘开销，提升帧率
    val StandardEasing = CubicBezierEasing(0.22f, 0.72f, 0f, 1f)
    val DecelerateEasing = CubicBezierEasing(0f, 0f, 0f, 1f)

    const val Fast = 110
    const val Medium = 190
    const val Slow = 280

    // 统一长按等待时间倍数
    const val LONG_PRESS_TIMEOUT_MULTIPLIER = 2.0f

    // ===== 按压反馈弹簧 =====
    // 阻尼 0.80（原来 0.70），减少视觉弹跳
    val pressSpring = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMedium,
    )

    // ===== 稳定/弹入弹簧 =====
    // 阻尼 0.85（原来 0.80），更快稳定
    val settleSpring = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = Spring.StiffnessMedium,
    )

    // ===== 页面切换弹簧 =====
    // 阻尼 0.80（原来 0.72），删除极低刚度避免卡顿
    val pageSpring = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMediumLow,
    )

    // ===== 卡片滑动操作弹簧 =====
    val swipeActionSpring = spring<Float>(
        dampingRatio = 0.75f,
        stiffness = Spring.StiffnessMedium,
    )

    // ===== 卡片行缩放弹簧 =====
    val swipeRowSpring = spring<Float>(
        dampingRatio = 0.80f,
        stiffness = Spring.StiffnessMedium,
    )

    // ===== 转场 tween 保留 =====
    fun fastTween() = tween<Float>(
        durationMillis = Fast,
        easing = StandardEasing,
    )

    fun mediumTween() = tween<Float>(
        durationMillis = Medium,
        easing = StandardEasing,
    )
}
