package com.example.pixelstars

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.SurfaceHolder
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class PixelStarsWallpaperService : WallpaperService() {

    private data class Star(
        var x: Float,
        var y: Float,
        val color: Int,
        val type: Int,
        val phase: Float,
        val speed: Float,
        val depth: Float,
        val twinkle: Boolean,
        val velocityX: Float,
        val velocityY: Float
    )

    override fun onCreateEngine(): Engine = StarsEngine()

    private inner class StarsEngine : Engine(), SensorEventListener {
        private val choreographer = Choreographer.getInstance()
        private val paint = Paint().apply { isAntiAlias = false }
        private val stars = mutableListOf<Star>()
        private val sensorManager = this@PixelStarsWallpaperService.getSystemService(SensorManager::class.java)
        private val tiltSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        private var targetX = 0f
        private var targetY = 0f
        private var baseX = 0f
        private var baseY = 0f
        private var hasTilt = false
        private var accelerationX = 0f
        private var accelerationY = 0f
        private var visible = false
        private var width = 0
        private var height = 0
        private var lastFrameTime = 0L

        private val pixelSize = 6f
        private val displayDensity = resources.displayMetrics.density
        // Амплитуда параллакса в dp: заметно выше, чем раньше (было ~2*pixelSize в сырых px)
        private val parallaxAmplitude = 32f * displayDensity
        private val minFrameNanos = 15_000_000L // не чаще ~60 FPS
        private val smoothingSeconds = 0.12f
        private val movingStarProbability = 0.35f

        private val colors = intArrayOf(
            Color.rgb(255, 255, 255),
            Color.rgb(180, 235, 255),
            Color.rgb(255, 235, 170)
        )

        private val frameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!visible) return
                choreographer.postFrameCallback(this)
                if (lastFrameTime != 0L && frameTimeNanos - lastFrameTime < minFrameNanos) return
                val delta = if (lastFrameTime == 0L) {
                    0f
                } else {
                    ((frameTimeNanos - lastFrameTime) / 1e9f).coerceAtMost(0.25f)
                }
                lastFrameTime = frameTimeNanos
                drawFrame(delta)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            this.width = width
            this.height = height
            lastFrameTime = 0L
            generateStars()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                sensorManager?.unregisterListener(this)
                tiltSensor?.let {
                    sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
                }
                lastFrameTime = 0L
                choreographer.removeFrameCallback(frameCallback)
                choreographer.postFrameCallback(frameCallback)
            } else {
                choreographer.removeFrameCallback(frameCallback)
                sensorManager?.unregisterListener(this)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            choreographer.removeFrameCallback(frameCallback)
            sensorManager?.unregisterListener(this)
        }

        override fun onDestroy() {
            visible = false
            choreographer.removeFrameCallback(frameCallback)
            sensorManager?.unregisterListener(this)
            super.onDestroy()
        }

        override fun onSensorChanged(event: SensorEvent) {
            if (!hasTilt) {
                // Фиксируем «нулевое» положение телефона, параллакс считается относительно него
                baseX = event.values[0]
                baseY = event.values[1]
                accelerationX = 0f
                accelerationY = 0f
                hasTilt = true
            }
            targetX = event.values[0] - baseX
            targetY = event.values[1] - baseY
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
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
                val moving = rng.nextFloat() < movingStarProbability
                stars.add(
                    Star(
                        x = gx,
                        y = gy,
                        color = colors[rng.nextInt(colors.size)],
                        type = type,
                        phase = rng.nextFloat() * Math.PI.toFloat() * 2f,
                        speed = 0.03f + rng.nextFloat() * 0.06f,
                        depth = 0.25f + rng.nextFloat() * 0.75f,
                        twinkle = !moving,
                        velocityX = if (moving) (rng.nextFloat() - 0.5f) * 24f else 0f,
                        velocityY = if (moving) 12f + rng.nextFloat() * 24f else 0f
                    )
                )
            }
        }

        private fun drawFrame(deltaSeconds: Float) {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockHardwareCanvas() ?: return
                canvas.drawColor(Color.BLACK)

                // Double: во Float большие значения времени теряют точность и мерцание замирает
                val time = SystemClock.uptimeMillis() / 16.0

                // Экспоненциальное сглаживание, не зависящее от частоты кадров
                val blend = 1f - exp(-deltaSeconds / smoothingSeconds)
                accelerationX += (targetX - accelerationX) * blend
                accelerationY += (targetY - accelerationY) * blend

                for (star in stars) {
                    if (!star.twinkle) {
                        star.x += star.velocityX * deltaSeconds
                        star.y += star.velocityY * deltaSeconds
                        wrapStar(star)
                    }

                    val wave = (sin((time * star.speed + star.phase).toDouble()) + 1.0) / 2.0
                    val alpha = if (star.twinkle) {
                        (40 + wave * 215).toInt().coerceIn(0, 255)
                    } else {
                        220
                    }

                    val offsetX = (accelerationX / SensorManager.GRAVITY_EARTH) * star.depth * parallaxAmplitude
                    val offsetY = (accelerationY / SensorManager.GRAVITY_EARTH) * star.depth * parallaxAmplitude
                    val x = star.x + offsetX
                    val y = star.y + offsetY

                    paint.color = star.color
                    paint.alpha = alpha

                    when (star.type) {
                        0 -> drawPx(canvas, x, y)
                        1 -> {
                            drawPx(canvas, x, y)
                            paint.alpha = (alpha * 0.6f).toInt()
                            drawPx(canvas, x - pixelSize, y)
                            drawPx(canvas, x + pixelSize, y)
                            drawPx(canvas, x, y - pixelSize)
                            drawPx(canvas, x, y + pixelSize)
                        }
                        2 -> {
                            drawPx(canvas, x, y)
                            paint.alpha = (alpha * 0.8f).toInt()
                            drawPx(canvas, x - pixelSize, y)
                            drawPx(canvas, x + pixelSize, y)
                            drawPx(canvas, x, y - pixelSize)
                            drawPx(canvas, x, y + pixelSize)
                            paint.alpha = (alpha * 0.35f).toInt()
                            drawPx(canvas, x - 2 * pixelSize, y)
                            drawPx(canvas, x + 2 * pixelSize, y)
                            drawPx(canvas, x, y - 2 * pixelSize)
                            drawPx(canvas, x, y + 2 * pixelSize)
                        }
                    }
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas)
                }
            }
        }

        private fun wrapStar(star: Star) {
            val margin = pixelSize * 3
            if (star.y > height + margin) {
                star.y = -margin
                star.x = Random.Default.nextFloat() * width
            }
            if (star.x < -margin) {
                star.x = width + margin
            } else if (star.x > width + margin) {
                star.x = -margin
            }
        }

        private fun drawPx(canvas: Canvas, x: Float, y: Float) {
            canvas.drawRect(x, y, x + pixelSize, y + pixelSize, paint)
        }
    }
}
