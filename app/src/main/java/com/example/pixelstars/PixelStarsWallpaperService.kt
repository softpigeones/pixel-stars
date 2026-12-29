package com.example.pixelstars

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.sin
import kotlin.random.Random

class PixelStarsWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = StarsEngine()

    private inner class StarsEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint().apply { isAntiAlias = false }
        private val stars = mutableListOf<Star>()
        private var visible = false
        private var width = 0
        private var height = 0

        private val pixelSize = 6f
        private val frameDelayMs = 66L

        private val colors = intArrayOf(
            Color.rgb(255, 255, 255),
            Color.rgb(180, 235, 255),
            Color.rgb(255, 235, 170)
        )

        private val drawRunnable = object : Runnable {
            override fun run() {
                drawFrame()
                if (visible) {
                    handler.postDelayed(this, frameDelayMs)
                }
            }
        }

        private data class Star(
            val x: Float,
            val y: Float,
            val color: Int,
            val type: Int,
            val phase: Float,
            val speed: Float
        )

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            this.width = width
            this.height = height
            generateStars()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                handler.post(drawRunnable)
            } else {
                handler.removeCallbacks(drawRunnable)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            handler.removeCallbacks(drawRunnable)
        }

        private fun generateStars() {
            stars.clear()
            if (width <= 0 || height <= 0) return

            val rng = Random(System.currentTimeMillis())
            val cols = (width / pixelSize).toInt()
            val rows = (height / pixelSize).toInt()
            val count = 90

            repeat(count) {
                val gx = rng.nextInt(2, (cols - 2).coerceAtLeast(3)) * pixelSize
                val gy = rng.nextInt(2, (rows - 2).coerceAtLeast(3)) * pixelSize
                val roll = rng.nextInt(100)
                val type = when {
                    roll < 70 -> 0
                    roll < 92 -> 1
                    else -> 2
                }
                stars.add(
                    Star(
                        x = gx,
                        y = gy,
                        color = colors[rng.nextInt(colors.size)],
                        type = type,
                        phase = rng.nextFloat() * Math.PI.toFloat() * 2f,
                        speed = 0.03f + rng.nextFloat() * 0.06f
                    )
                )
            }
        }

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas() ?: return
                canvas.drawColor(Color.BLACK)

                val time = System.currentTimeMillis() / 16f
                for (star in stars) {
                    val wave = (sin((time * star.speed + star.phase).toDouble()) + 1.0) / 2.0
                    val alpha = (40 + wave * 215).toInt().coerceIn(0, 255)

                    paint.color = star.color
                    paint.alpha = alpha

                    when (star.type) {
                        0 -> drawPx(canvas, star.x, star.y)
                        1 -> {
                            drawPx(canvas, star.x, star.y)
                            paint.alpha = (alpha * 0.6f).toInt()
                            drawPx(canvas, star.x - pixelSize, star.y)
                            drawPx(canvas, star.x + pixelSize, star.y)
                            drawPx(canvas, star.x, star.y - pixelSize)
                            drawPx(canvas, star.x, star.y + pixelSize)
                        }
                        2 -> {
                            drawPx(canvas, star.x, star.y)
                            paint.alpha = (alpha * 0.8f).toInt()
                            drawPx(canvas, star.x - pixelSize, star.y)
                            drawPx(canvas, star.x + pixelSize, star.y)
                            drawPx(canvas, star.x, star.y - pixelSize)
                            drawPx(canvas, star.x, star.y + pixelSize)
                            paint.alpha = (alpha * 0.35f).toInt()
                            drawPx(canvas, star.x - 2 * pixelSize, star.y)
                            drawPx(canvas, star.x + 2 * pixelSize, star.y)
                            drawPx(canvas, star.x, star.y - 2 * pixelSize)
                            drawPx(canvas, star.x, star.y + 2 * pixelSize)
                        }
                    }
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
        }

        private fun drawPx(canvas: Canvas, x: Float, y: Float) {
            canvas.drawRect(x, y, x + pixelSize, y + pixelSize, paint)
        }
    }
}
