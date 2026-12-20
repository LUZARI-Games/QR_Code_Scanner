package com.luzari.qrscanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.method.LinkMovementMethod
import android.annotation.SuppressLint
import android.view.HapticFeedbackConstants
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var hintText: TextView
    private lateinit var viewfinder: View
    private lateinit var resultPanel: View
    private lateinit var resultText: TextView
    private lateinit var permissionPanel: View
    private lateinit var cameraExecutor: ExecutorService

    private val scanner by lazy {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }

    @Volatile
    private var scanning = true
    private var cameraStarted = false
    private var camera: Camera? = null

    private val requestPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else showPermissionPanel()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        previewView = findViewById(R.id.previewView)
        hintText = findViewById(R.id.hintText)
        viewfinder = findViewById(R.id.viewfinder)
        resultPanel = findViewById(R.id.resultPanel)
        resultText = findViewById(R.id.resultText)
        permissionPanel = findViewById(R.id.permissionPanel)
        cameraExecutor = Executors.newSingleThreadExecutor()

        // Inhalte nicht unter Status- und Navigationsleiste legen
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.overlay)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        setupPinchZoom()

        findViewById<Button>(R.id.scanAgainButton).setOnClickListener { resetScan() }
        findViewById<Button>(R.id.permissionButton).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            )
        }

        if (hasCameraPermission()) startCamera() else requestPermission.launch(Manifest.permission.CAMERA)
    }

    override fun onResume() {
        super.onResume()
        // Falls die Berechtigung in den Einstellungen erteilt wurde
        if (!cameraStarted && hasCameraPermission()) startCamera()
    }

    private fun hasCameraPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun showPermissionPanel() {
        permissionPanel.visibility = View.VISIBLE
        hintText.visibility = View.GONE
        viewfinder.visibility = View.GONE
    }

    private fun startCamera() {
        cameraStarted = true
        permissionPanel.visibility = View.GONE
        hintText.visibility = View.VISIBLE
        viewfinder.visibility = View.VISIBLE

        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()

            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            analysis.setAnalyzer(cameraExecutor) { proxy -> analyze(proxy) }

            provider.unbindAll()
            camera = provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
        }, ContextCompat.getMainExecutor(this))
    }

    // Zoom mit zwei Fingern: auseinanderziehen = näher ran, zusammenziehen = weiter weg
    @SuppressLint("ClickableViewAccessibility")
    private fun setupPinchZoom() {
        val detector = ScaleGestureDetector(this, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(d: ScaleGestureDetector): Boolean {
                val cam = camera ?: return false
                val state = cam.cameraInfo.zoomState.value ?: return false
                val target = (state.zoomRatio * d.scaleFactor).coerceIn(state.minZoomRatio, state.maxZoomRatio)
                cam.cameraControl.setZoomRatio(target)
                return true
            }
        })
        previewView.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            true
        }
    }

    @OptIn(ExperimentalGetImage::class)
    private fun analyze(proxy: ImageProxy) {
        val mediaImage = proxy.image
        if (!scanning || mediaImage == null) {
            proxy.close()
            return
        }
        val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
        scanner.process(input)
            .addOnSuccessListener { codes ->
                val value = codes.firstOrNull { !it.rawValue.isNullOrEmpty() }?.rawValue
                if (value != null && scanning) {
                    scanning = false
                    showResult(value)
                }
            }
            .addOnCompleteListener { proxy.close() }
    }

    private fun showResult(value: String) {
        resultText.text = value
        resultText.scrollTo(0, 0)
        // Links antippbar + Text markierbar + Scrollen bei langen Inhalten
        resultText.movementMethod = LinkMovementMethod.getInstance()
        resultPanel.visibility = View.VISIBLE
        hintText.visibility = View.GONE
        viewfinder.visibility = View.GONE
        previewView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    private fun resetScan() {
        resultPanel.visibility = View.GONE
        hintText.visibility = View.VISIBLE
        viewfinder.visibility = View.VISIBLE
        scanning = true
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        scanner.close()
    }
}
