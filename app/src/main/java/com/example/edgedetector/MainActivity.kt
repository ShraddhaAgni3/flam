package com.example.edgedetector

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.Image
import android.media.ImageReader
import android.os.Bundle
import android.util.Size
import android.widget.Button
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.hardware.camera2.*
import android.opengl.GLSurfaceView
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {
    companion object { init { System.loadLibrary("edgedetector") }; private const val CAMERA_PERMISSION = 1001 }
    external fun processFrameNative(inputNV21: ByteArray, width: Int, height: Int, edgeMode: Int): ByteArray

    private lateinit var glView: GLSurfaceView
    private lateinit var renderer: GLRenderer
    private lateinit var fpsText: TextView
    private lateinit var toggleBtn: Button
    private var edgeMode = 1

    private val cameraManager by lazy { getSystemService(Context.CAMERA_SERVICE) as CameraManager }
    private var cameraDevice: CameraDevice? = null
    private var captureSession: CameraCaptureSession? = null
    private val backgroundExecutor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        glView = GLSurfaceView(this)
        glView.setEGLContextClientVersion(2)
        renderer = GLRenderer(this)
        glView.setRenderer(renderer)
        glView.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY

        fpsText = TextView(this).apply {
            setBackgroundColor(0x88000000.toInt()); setTextColor(Color.WHITE); text = "FPS: --"; setPadding(8,8,8,8)
        }

        toggleBtn = Button(this).apply {
            text = "Mode: Edge"
            setOnClickListener {
                edgeMode = if (edgeMode==1) 0 else 1
                text = if (edgeMode==1) "Mode: Edge" else "Mode: Raw"
            }
        }

        root.addView(glView, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val overlay = FrameLayout(this).apply { addView(fpsText); addView(toggleBtn, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = 120 }) }
        root.addView(overlay)
        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION)
        } else { startCamera() }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        if (requestCode == CAMERA_PERMISSION && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) startCamera()
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
    }

    private fun startCamera() {
        try {
            val cameraId = cameraManager.cameraIdList.first()
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val streamConfig = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!
            val size = chooseSize(streamConfig.getOutputSizes(ImageFormat.YUV_420_888).toList())

            val imageReader = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2)
            imageReader.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                handleImage(image)
                image.close()
            }, null)

            cameraManager.openCamera(cameraId, object: CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    cameraDevice = camera
                    val previewSurface = imageReader.surface
                    camera.createCaptureSession(listOf(previewSurface), object: CameraCaptureSession.StateCallback() {
                        override fun onConfigured(session: CameraCaptureSession) {
                            captureSession = session
                            val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW)
                            request.addTarget(previewSurface)
                            request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                            session.setRepeatingRequest(request.build(), null, null)
                        }
                        override fun onConfigureFailed(session: CameraCaptureSession) {}
                    }, null)
                }
                override fun onDisconnected(camera: CameraDevice) { camera.close() }
                override fun onError(camera: CameraDevice, error: Int) { camera.close() }
            }, null)
        } catch (e: Exception) { e.printStackTrace() }
    }

    private fun chooseSize(sizes: List<Size>): Size = sizes.firstOrNull { it.width <= 1280 } ?: sizes[0]

    private var lastTime = System.nanoTime(); private var frames = 0
    private fun updateFPS() {
        frames++; val now = System.nanoTime(); val delta = (now - lastTime) / 1_000_000_000.0
        if (delta >= 1.0) { val fps = (frames / delta).roundToInt(); runOnUiThread { fpsText.text = "FPS: $fps" }; frames = 0; lastTime = now }
    }

    private fun handleImage(image: Image) {
        val nv21 = yuv420ToNV21(image)
        backgroundExecutor.execute {
            val processed = processFrameNative(nv21, image.width, image.height, edgeMode)
            renderer.updateFrame(processed, image.width, image.height)
            glView.requestRender()
            updateFPS()
        }
    }

    private fun yuv420ToNV21(image: Image): ByteArray {
        val width = image.width; val height = image.height; val ySize = width * height; val uvSize = width * height / 2
        val nv21 = ByteArray(ySize + uvSize)
        val yBuffer = image.planes[0].buffer; val uBuffer = image.planes[1].buffer; val vBuffer = image.planes[2].buffer
        val rowStride = image.planes[0].rowStride
        if (rowStride == width) { yBuffer.get(nv21, 0, ySize) } else {
            var pos = 0; val row = ByteArray(rowStride)
            for (i in 0 until height) { yBuffer.get(row, 0, rowStride); System.arraycopy(row, 0, nv21, pos, width); pos += width }
        }
        val v = ByteArray(vBuffer.remaining()); vBuffer.get(v)
        val u = ByteArray(uBuffer.remaining()); uBuffer.get(u)
        var pos = ySize; val uvHeight = height / 2; val uvWidth = width / 2; var indexV = 0; var indexU = 0
        for (i in 0 until uvHeight) {
            for (j in 0 until uvWidth) {
                nv21[pos++] = v[indexV]; nv21[pos++] = u[indexU]
                indexV += image.planes[2].pixelStride; indexU += image.planes[1].pixelStride
            }
            indexV += (image.planes[2].rowStride - image.planes[2].pixelStride * uvWidth)
            indexU += (image.planes[1].rowStride - image.planes[1].pixelStride * uvWidth)
        }
        return nv21
    }

    override fun onDestroy() { captureSession?.close(); cameraDevice?.close(); super.onDestroy() }
}
