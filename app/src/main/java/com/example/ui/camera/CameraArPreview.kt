package com.example.ui.camera

import android.content.Context
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ar.PersonTracker
import com.example.data.TargetBox
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions

private const val TAG = "CameraArPreview"

@Composable
fun CameraArPreview(
    modifier: Modifier = Modifier,
    enablePersonTracking: Boolean,
    useFrontCamera: Boolean,
    torchEnabled: Boolean,
    onTargetsDetected: (List<TargetBox>) -> Unit,
    onCameraError: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val cameraController = remember(context) {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(
                CameraController.IMAGE_ANALYSIS
            )
            imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
        }
    }

    val poseDetector = remember {
        val options = PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
        PoseDetection.getClient(options)
    }

    val faceDetector = remember {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .enableTracking()
            .build()
        FaceDetection.getClient(options)
    }

    // Bind camera selector and lifecycle
    LaunchedEffect(useFrontCamera, lifecycleOwner) {
        try {
            val lensFacing = if (useFrontCamera) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }
            cameraController.cameraSelector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()
            cameraController.unbind()
            cameraController.bindToLifecycle(lifecycleOwner)
            previewView.controller = cameraController
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind camera", e)
            onCameraError(e.message ?: "Camera error")
        }
    }

    // Control torch safely
    LaunchedEffect(torchEnabled, useFrontCamera) {
        try {
            cameraController.enableTorch(!useFrontCamera && torchEnabled)
        } catch (_: Exception) {
            // Device may lack flash unit
        }
    }

    // Configure real-time ML Kit analyzer when in AR_PEOPLE mode
    LaunchedEffect(enablePersonTracking, poseDetector, faceDetector) {
        if (!enablePersonTracking) {
            cameraController.clearImageAnalysisAnalyzer()
            onTargetsDetected(emptyList())
            return@LaunchedEffect
        }

        val executor = ContextCompat.getMainExecutor(context)
        try {
            val analyzer = MlKitAnalyzer(
                listOf(poseDetector, faceDetector),
                ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                executor,
            ) { result ->
                if (result == null) return@MlKitAnalyzer
                val pose = try {
                    result.getValue(poseDetector)
                } catch (_: Exception) {
                    null
                }
                val faces = try {
                    result.getValue(faceDetector).orEmpty()
                } catch (_: Exception) {
                    emptyList()
                }

                val targets = PersonTracker.extractTargets(
                    pose = pose,
                    faces = faces,
                    viewWidth = previewView.width.toFloat(),
                    viewHeight = previewView.height.toFloat(),
                )
                onTargetsDetected(targets)
            }
            cameraController.setImageAnalysisAnalyzer(executor, analyzer)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach ML Kit analyzer", e)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraController.clearImageAnalysisAnalyzer()
                cameraController.enableTorch(false)
                cameraController.unbind()
            } catch (_: Exception) {
            }
            try {
                poseDetector.close()
                faceDetector.close()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}

fun hasFlashSupport(context: Context): Boolean =
    context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_FLASH)
