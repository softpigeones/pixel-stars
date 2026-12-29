package com.example.pixelstars

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import kotlin.math.roundToInt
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
        private val handler = Handler(Looper.getMainLooper())
        private val paint = Paint().apply { isAntiAlias = false }
        private val stars = mutableListOf<Star>()
        private val sensorManager = this@PixelStarsWallpaperService.getSystemService(SensorManager::class.java)
        private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        private var accelerationX = 0f
        private var accelerationY = 0f
        private var visible = false
        private var width = 0
        private var height = 0
        private var lastFrameTime = 0L

        private val pixelSize = 6f
        private val frameDelayMs = 66L
        private val movingStarProbability = 0.35f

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
                accelerometer?.let {
                    sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
                }
                lastFrameTime = 0L
                handler.post(drawRunnable)
            } else {
                handler.removeCallbacks(drawRunnable)
                sensorManager?.unregisterListener(this)
            }
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            super.onSurfaceDestroyed(holder)
            visible = false
            handler.removeCallbacks(drawRunnable)
            sensorManager?.unregisterListener(this)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawRunnable)
            sensorManager?.unregisterListener(this)
            super.onDestroy()
        }

        override fun onSensorChanged(event: SensorEvent) {
            if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                accelerationX += (event.values[0] - accelerationX) * 0.25f
                accelerationY += (event.values[1] - accelerationY) * 0.25f
            }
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

        private fun drawFrame() {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = holder.lockCanvas() ?: return
                canvas.drawColor(Color.BLACK)

                val now = System.currentTimeMillis()
                val deltaSeconds = if (lastFrameTime == 0L) {
                    0f
                } else {
                    ((now - lastFrameTime) / 1000f).coerceIn(0f, 0.25f)
                }
                lastFrameTime = now
                val time = now / 16f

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

                    val offsetX = ((accelerationX / 9f) * star.depth * 2f).roundToInt() * pixelSize
                    val offsetY = ((accelerationY / 9f) * star.depth * 2f).roundToInt() * pixelSize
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
