package com.hyeonsu.billsplitter.presentation.camera

/**
 * ============================================================
 * 📷 카메라 촬영 화면 — CameraX + Jetpack Compose
 * ============================================================
 *
 * 영수증을 촬영하거나 갤러리에서 선택하는 화면입니다.
 *
 * [핵심 기술]
 * - CameraX: 카메라 프리뷰 & 이미지 캡처를 간편하게 구현
 * - AndroidView: Compose 내에서 기존 Android View(PreviewView) 사용
 * - LaunchedEffect: 카메라 바인딩을 Composition 생명주기에 맞춤
 *
 * [발표 포인트]
 * - CameraX는 기기별 카메라 호환성을 자동으로 처리해줍니다.
 * - MAXIMIZE_QUALITY 모드로 OCR 정확도를 높였습니다.
 * - 갤러리 선택도 지원하여 이미 찍어둔 영수증도 처리 가능합니다.
 * ============================================================
 */

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * 카메라 촬영 화면 Composable.
 *
 * @param onImageCaptured 이미지 캡처 완료 후 다음 화면으로 전환하는 콜백
 * @param onBack          뒤로 가기 콜백
 * @param viewModel       Hilt로 주입되는 CameraViewModel
 */
@Composable
fun CameraScreen(
    onImageCaptured: () -> Unit,
    onBack: () -> Unit,
    viewModel: CameraViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsState()

    // ── CameraX 인스턴스 관리 ──
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    // ── 갤러리에서 이미지 선택하는 런처 ──
    // ActivityResultContracts.GetContent()로 갤러리를 열고 URI를 받음
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            // 갤러리에서 선택한 이미지를 Bitmap으로 변환
            val bitmap = uriToBitmap(context, it)
            bitmap?.let { bmp -> viewModel.onImageCaptured(bmp) }
        }
    }

    // ── OCR 처리 완료 시 다음 화면으로 이동 ──
    LaunchedEffect(uiState.receipt) {
        if (uiState.receipt != null) {
            onImageCaptured()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // ── 카메라 프리뷰 (화면 전체) ──
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // ── 카메라 바인딩 ──
        // 주의: LaunchedEffect로 한 번만 실행되도록 함
        // (AndroidView의 update에서 하면 recomposition마다 반복 호출되는 문제 발생)
        LaunchedEffect(cameraProviderFuture) {
            val cameraProvider = cameraProviderFuture.get()

            // Preview: 화면에 카메라 피드를 보여줌
            val preview = Preview.Builder().build()

            // ImageCapture: 사진 촬영 설정
            // MAXIMIZE_QUALITY — OCR 정확도를 위해 고화질 캡처
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                .build()

            try {
                // 기존 바인딩 해제 후 새로 바인딩
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
            } catch (e: Exception) {
                // 카메라 바인딩 실패 (권한 없음 등)
            }
        }

        // ── 뒤로 가기 버튼 (좌상단) ──
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
        ) {
            Icon(
                Icons.Default.ArrowBack,
                contentDescription = "뒤로 가기",
                tint = Color.White
            )
        }

        // ── 로딩 인디케이터 (OCR 처리 중) ──
        if (uiState.isProcessing) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White
            )
        }

        // ── 하단 컨트롤 영역 ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 가이드 텍스트
            Text(
                text = "영수증을 프레임 안에 맞춰주세요",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ── 갤러리 버튼 ──
                IconButton(
                    onClick = {
                        // 갤러리 앱을 열어 이미지 선택
                        galleryLauncher.launch("image/*")
                    }
                ) {
                    Icon(
                        Icons.Default.PhotoLibrary,
                        contentDescription = "갤러리",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }

                // ── 촬영 버튼 (가운데, 가장 크게) ──
                FloatingActionButton(
                    onClick = {
                        // CameraX로 사진 촬영 → Bitmap 변환 → ViewModel로 전달
                        captureImage(context, imageCapture) { bitmap ->
                            viewModel.onImageCaptured(bitmap)
                        }
                    },
                    containerColor = Color.White,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape
                ) {
                    Icon(
                        Icons.Default.CameraAlt,
                        contentDescription = "촬영",
                        modifier = Modifier.size(36.dp),
                        tint = Color.Black
                    )
                }

                // ── 플래시 토글 ──
                IconButton(onClick = { /* TODO: 플래시 토글 구현 */ }) {
                    Icon(
                        Icons.Default.FlashOn,
                        contentDescription = "플래시",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }

        // ── 에러 스낵바 ──
        uiState.error?.let { errorMsg ->
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp),
                action = {
                    TextButton(onClick = { viewModel.clearError() }) {
                        Text("확인")
                    }
                }
            ) {
                Text(errorMsg)
            }
        }
    }
}

// ══════════════════════════════════════════════
// 📸 유틸리티 함수들
// ══════════════════════════════════════════════

/**
 * CameraX ImageCapture로 사진을 촬영하고 Bitmap으로 변환합니다.
 *
 * [동작 순서]
 * 1. ImageCapture.takePicture()로 메모리에 이미지 캡처
 * 2. ImageProxy에서 JPEG 바이트 배열 추출
 * 3. BitmapFactory로 Bitmap 디코딩
 * 4. 콜백으로 Bitmap 전달
 */
private fun captureImage(
    context: Context,
    imageCapture: ImageCapture?,
    onCaptured: (Bitmap) -> Unit
) {
    imageCapture ?: return

    imageCapture.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(imageProxy: ImageProxy) {
                // ImageProxy → Bitmap 변환
                val buffer = imageProxy.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                imageProxy.close()

                bitmap?.let { onCaptured(it) }
            }

            override fun onError(exception: ImageCaptureException) {
                // 촬영 실패 — 로그 기록
            }
        }
    )
}

/**
 * 갤러리에서 선택한 이미지 URI를 Bitmap으로 변환합니다.
 * ContentResolver를 통해 InputStream을 열고 디코딩합니다.
 */
private fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            BitmapFactory.decodeStream(inputStream)
        }
    } catch (e: Exception) {
        null
    }
}
