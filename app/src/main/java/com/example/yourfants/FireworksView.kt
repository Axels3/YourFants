
package com.example.yourfants

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import kotlin.random.Random

class FireworksView(context: Context) : View(context) {

    private data class Ray(
        val angle: Float,
        val length: Float,
        val color: Int,
        val width: Float
    )

    private data class Burst(
        val x: Float,
        val y: Float,
        val rays: List<Ray>
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val random = Random.Default

    private var progress = 0f
    private var currentBurst: Burst? = null
    private var burstNumber = 0
    private var totalBursts = 0

    private var animator: ValueAnimator? = null

    private val colors = listOf(
        Color.rgb(255, 80, 100),
        Color.rgb(255, 190, 60),
        Color.rgb(80, 220, 180),
        Color.rgb(100, 170, 255),
        Color.rgb(210, 130, 255),
        Color.rgb(255, 120, 210),
        Color.rgb(255, 245, 130)
    )

    fun start() {
        totalBursts = random.nextInt(3, 6)
        burstNumber = 0

        post {
            launchNextBurst()
        }
    }

    private fun launchNextBurst() {
        if (burstNumber >= totalBursts) {
            postDelayed({
                (parent as? ViewGroup)?.removeView(this)
            }, 400)
            return
        }

        val density = resources.displayMetrics.density
        val margin = 65f * density

        val availableWidth = (width - margin * 2).coerceAtLeast(1f)
        val availableHeight = (height - margin * 2).coerceAtLeast(1f)

        val centerX = margin + random.nextFloat() * availableWidth
        val centerY = margin + random.nextFloat() * availableHeight

        val rays = List(random.nextInt(15, 23)) {
            Ray(
                angle = random.nextFloat() * 360f,
                length = random.nextInt(35, 86) * density,
                color = colors.random(),
                width = random.nextInt(3, 5) * density
            )
        }

        currentBurst = Burst(centerX, centerY, rays)
        progress = 0f
        burstNumber++

        animator?.cancel()

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 650L

            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }

            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    postDelayed({
                        launchNextBurst()
                    }, 180)
                }
            })

            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val burst = currentBurst ?: return

        val alpha = ((1f - progress) * 255).toInt()
            .coerceIn(0, 255)

        burst.rays.forEach { ray ->

            val angle = Math.toRadians(ray.angle.toDouble())
            val currentLength = ray.length * progress

            val endX = burst.x +
                    kotlin.math.cos(angle).toFloat() * currentLength

            val endY = burst.y +
                    kotlin.math.sin(angle).toFloat() * currentLength

            paint.color = ray.color
            paint.alpha = alpha
            paint.strokeWidth = ray.width
            paint.strokeCap = Paint.Cap.ROUND

            canvas.drawLine(
                burst.x,
                burst.y,
                endX,
                endY,
                paint
            )
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        animator = null
        super.onDetachedFromWindow()
    }
}
