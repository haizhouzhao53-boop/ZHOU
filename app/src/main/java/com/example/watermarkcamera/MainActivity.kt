package com.example.watermarkcamera

import android.Manifest
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Size
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import com.example.watermarkcamera.databinding.ActivityMainBinding
import com.example.watermarkcamera.widget.WatermarkCoreDrawer
import com.example.watermarkcamera.widget.WatermarkData
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var imageCapture: ImageCapture? = null
    private lateinit var cameraExecutor: ExecutorService

    data class ResolutionOption(
        val label: String,
        val width: Int,
        val height: Int,
        val ratioConstraint: String
    )

    private val resolutionOptions = listOf(
        ResolutionOption("超清 (2560×1920)", 2560, 1920, "H,4:3"),
        ResolutionOption("高清 (1920×1440)", 1920, 1440, "H,4:3"),
        ResolutionOption("宽屏 (1920×1080)", 1920, 1080, "H,16:9")
    )
    private var currentResolutionIdx = 1

    private var currentData = WatermarkData(
        timeText = SimpleDateFormat("yyyy.MM.dd HH:mm", Locale.getDefault()).format(Date()),
        antiFakeCode = generateAntiFakeCode()
    )

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.CAMERA] == true) {
            startCamera()
        } else {
            Toast.makeText(this, "需要相机权限才能使用水印相机", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        cameraExecutor = Executors.newSingleThreadExecutor()
        binding.watermarkOverlay.watermarkData = currentData

        setupListeners()
        checkPermissionsAndStart()
    }

    private fun setupListeners() {
        binding.btnCapture.setOnClickListener {
            takePhoto()
        }

        binding.btnResolution.setOnClickListener {
            currentResolutionIdx = (currentResolutionIdx + 1) % resolutionOptions.size
            val opt = resolutionOptions[currentResolutionIdx]
            binding.btnResolution.text = "分辨率: ${opt.label}"

            // 同步更新预览容器比例，保证预览与出图 100% 严格对齐
            val params = binding.cameraContainer.layoutParams as ConstraintLayout.LayoutParams
            params.dimensionRatio = opt.ratioConstraint
            binding.cameraContainer.layoutParams = params

            startCamera()
        }

        binding.btnEditInfo.setOnClickListener {
            showEditDialog()
        }
    }

    private fun checkPermissionsAndStart() {
        val perms = mutableListOf(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
        val allGranted = perms.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            startCamera()
        } else {
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val opt = resolutionOptions[currentResolutionIdx]
            val targetSize = Size(opt.width, opt.height)

            val preview = Preview.Builder()
                .setTargetResolution(targetSize)
                .build()
                .also {
                    it.setSurfaceProvider(binding.previewView.surfaceProvider)
                }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .setTargetResolution(targetSize)
                .build()

            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture)
            } catch (e: Exception) {
                Toast.makeText(this, "相机启动失败: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        binding.btnCapture.isEnabled = false

        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = imageProxyToBitmap(image)
                    image.close()

                    val watermarked = WatermarkCoreDrawer.drawToBitmap(bitmap, currentData)
                    val saved = saveBitmapToGallery(watermarked)

                    runOnUiThread {
                        binding.btnCapture.isEnabled = true
                        if (saved) {
                            Toast.makeText(this@MainActivity, "已保存至系统相册", Toast.LENGTH_SHORT).show()
                            // 每次拍照后自动刷新防伪码并同步预览
                            currentData = currentData.copy(antiFakeCode = generateAntiFakeCode())
                            binding.watermarkOverlay.watermarkData = currentData
                        } else {
                            Toast.makeText(this@MainActivity, "保存失败", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    runOnUiThread {
                        binding.btnCapture.isEnabled = true
                        Toast.makeText(this@MainActivity, "拍照失败: ${exception.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    private fun imageProxyToBitmap(image: ImageProxy): Bitmap {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        val rotation = image.imageInfo.rotationDegrees
        return if (rotation != 0) {
            val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        } else {
            raw
        }
    }

    private fun saveBitmapToGallery(bitmap: Bitmap): Boolean {
        val filename = "WM_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/WatermarkCamera")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val uri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        return try {
            val out: OutputStream? = contentResolver.openOutputStream(uri)
            out?.use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun showEditDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_watermark, null)
        val etTitle = dialogView.findViewById<EditText>(R.id.etTitle)
        val etSubTitle = dialogView.findViewById<EditText>(R.id.etSubTitle)
        val etTime = dialogView.findViewById<EditText>(R.id.etTime)
        val etRemark = dialogView.findViewById<EditText>(R.id.etRemark)
        val etLocation = dialogView.findViewById<EditText>(R.id.etLocation)
        val etAntiFake = dialogView.findViewById<EditText>(R.id.etAntiFake)

        etTitle.setText(currentData.projectTitle)
        etSubTitle.setText(currentData.projectSubTitle)
        etTime.setText(currentData.timeText)
        etRemark.setText(currentData.remarkText)
        etLocation.setText(currentData.footerLocation)
        etAntiFake.setText(currentData.antiFakeCode)

        AlertDialog.Builder(this)
            .setTitle("自定义水印信息")
            .setView(dialogView)
            .setPositiveButton("应用并刷新预览") { _, _ ->
                val newCode = etAntiFake.text.toString().trim().uppercase()
                currentData = currentData.copy(
                    projectTitle = etTitle.text.toString(),
                    projectSubTitle = etSubTitle.text.toString(),
                    timeText = etTime.text.toString(),
                    remarkText = etRemark.text.toString(),
                    footerLocation = etLocation.text.toString(),
                    antiFakeCode = if (newCode.isNotEmpty()) newCode else currentData.antiFakeCode
                )
                binding.watermarkOverlay.watermarkData = currentData
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }

    companion object {
        fun generateAntiFakeCode(): String {
            val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
            return (1..14).map { chars.random() }.joinToString("")
        }
    }
}
