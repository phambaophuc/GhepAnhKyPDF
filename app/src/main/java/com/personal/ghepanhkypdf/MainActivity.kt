package com.personal.ghepanhkypdf

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFFF2F2F7)
                ) {
                    PdfSignerScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfSignerScreen() {
    val context = LocalContext.current

    var baseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var rawOverlayBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var processedOverlayBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Tọa độ chuẩn hóa (0..1) theo khung ảnh gốc
    var normX by remember { mutableFloatStateOf(0.65f) }
    var normY by remember { mutableFloatStateOf(0.78f) }
    var overlayWidthRatio by remember { mutableFloatStateOf(0.35f) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var overlayAlpha by remember { mutableFloatStateOf(1f) }
    var removeWhiteBg by remember { mutableStateOf(false) }

    var showSignatureDialog by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val basePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            loadBitmapWithExif(context, it)?.let { bmp ->
                baseBitmap = bmp
            }
        }
    }

    val overlayPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            loadBitmapWithExif(context, it)?.let { bmp ->
                rawOverlayBitmap = bmp
                normX = 0.65f
                normY = 0.78f
                overlayWidthRatio = 0.35f
                rotationDeg = 0f
                processedOverlayBitmap = if (removeWhiteBg) removeWhiteBackground(bmp) else bmp
            }
        }
    }

    // Lưu PDF ra thư mục Người dùng chọn (Save As)
    var pendingPdfFile by remember { mutableStateOf<File?>(null) }
    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { destUri: Uri? ->
        val src = pendingPdfFile
        if (destUri != null && src != null && src.exists()) {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                src.inputStream().use { input -> input.copyTo(out) }
            }
            Toast.makeText(context, "Đã lưu file PDF thành công!", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text("Ghép Ảnh & Xuất PDF", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Hàng nút chọn ảnh & ký tay
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        basePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("1. Ảnh gốc", fontSize = 13.sp)
                }

                FilledTonalButton(
                    onClick = {
                        overlayPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("2. Chèn ảnh", fontSize = 13.sp)
                }

                FilledTonalButton(
                    onClick = { showSignatureDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Default.Draw, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ký tay", fontSize = 13.sp)
                }
            }

            // Vùng hiển thị và kéo thả trực quan
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFFDCDCE2))
                    .onSizeChanged { containerSize = it },
                contentAlignment = Alignment.Center
            ) {
                val base = baseBitmap
                if (base == null) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Description,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = Color.Gray
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Chọn '1. Ảnh gốc' để bắt đầu",
                            fontWeight = FontWeight.SemiBold,
                            color = Color.DarkGray
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Sau đó chèn ảnh chữ ký hoặc ký tay trực tiếp, dùng 1 ngón kéo di chuyển và 2 ngón phóng to/thu nhỏ.",
                            fontSize = 12.sp,
                            color = Color.Gray,
                            textAlign = TextAlign.Center
                        )
                    }
                } else if (containerSize.width > 0 && containerSize.height > 0) {
                    val scaleFit = min(
                        containerSize.width.toFloat() / base.width.toFloat(),
                        containerSize.height.toFloat() / base.height.toFloat()
                    )
                    val fittedW = (base.width * scaleFit).roundToInt()
                    val fittedH = (base.height * scaleFit).roundToInt()
                    val density = androidx.compose.ui.platform.LocalDensity.current

                    Box(
                        modifier = Modifier
                            .size(
                                width = with(density) { fittedW.toDp() },
                                height = with(density) { fittedH.toDp() }
                            )
                            .background(Color.White)
                            .pointerInput(processedOverlayBitmap) {
                                detectTransformGestures { _, pan, zoom, rotationChange ->
                                    if (processedOverlayBitmap != null && fittedW > 0 && fittedH > 0) {
                                        normX = (normX + pan.x / fittedW).coerceIn(0f, 1f)
                                        normY = (normY + pan.y / fittedH).coerceIn(0f, 1f)
                                        overlayWidthRatio = (overlayWidthRatio * zoom).coerceIn(0.05f, 1.5f)
                                        if (kotlin.math.abs(rotationChange) > 0.2f) {
                                            rotationDeg = ((rotationDeg + rotationChange + 180f) % 360f) - 180f
                                        }
                                    }
                                }
                            }
                    ) {
                        Image(
                            bitmap = base.asImageBitmap(),
                            contentDescription = "Ảnh gốc",
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize()
                        )

                        val overlay = processedOverlayBitmap
                        if (overlay != null) {
                            val owPx = (fittedW * overlayWidthRatio).coerceAtLeast(16f)
                            val ohPx = owPx * (overlay.height.toFloat() / overlay.width.coerceAtLeast(1).toFloat())
                            val leftPx = (normX * fittedW - owPx / 2f).roundToInt()
                            val topPx = (normY * fittedH - ohPx / 2f).roundToInt()

                            Image(
                                bitmap = overlay.asImageBitmap(),
                                contentDescription = "Ảnh chèn",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier
                                    .offset { IntOffset(leftPx, topPx) }
                                    .size(
                                        width = with(density) { owPx.toDp() },
                                        height = with(density) { ohPx.toDp() }
                                    )
                                    .graphicsLayer(
                                        rotationZ = rotationDeg,
                                        alpha = overlayAlpha
                                    )
                                    .border(1.5.dp, Color(0xFF007AFF), RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }

            // Bảng điều khiển chữ ký / ảnh chèn
            if (rawOverlayBitmap != null) {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "Tách nền giấy trắng",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = removeWhiteBg,
                                onCheckedChange = { checked ->
                                    removeWhiteBg = checked
                                    rawOverlayBitmap?.let { raw ->
                                        processedOverlayBitmap = if (checked) removeWhiteBackground(raw) else raw
                                    }
                                }
                            )
                            IconButton(onClick = {
                                rawOverlayBitmap = null
                                processedOverlayBitmap = null
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Xóa", tint = Color.Red)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Cỡ ảnh", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.width(56.dp))
                            Slider(
                                value = overlayWidthRatio,
                                onValueChange = { overlayWidthRatio = it },
                                valueRange = 0.05f..1.2f,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Xoay", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.width(56.dp))
                            Slider(
                                value = rotationDeg,
                                onValueChange = { rotationDeg = it },
                                valueRange = -180f..180f,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { rotationDeg = 0f }) {
                                Text("0°", fontSize = 12.sp)
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Độ đậm", fontSize = 12.sp, color = Color.Gray, modifier = Modifier.width(56.dp))
                            Slider(
                                value = overlayAlpha,
                                onValueChange = { overlayAlpha = it },
                                valueRange = 0.15f..1f,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Hàng nút Xuất PDF (Chia sẻ Zalo/Mail hoặc Lưu thẳng vào máy)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        val base = baseBitmap ?: return@Button
                        val pdfFile = renderAndCreatePdf(
                            context, base, processedOverlayBitmap,
                            normX, normY, overlayWidthRatio, rotationDeg, overlayAlpha
                        )
                        if (pdfFile != null) {
                            sharePdfFile(context, pdfFile)
                        }
                    },
                    enabled = baseBitmap != null,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34C759)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Chia sẻ PDF", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val base = baseBitmap ?: return@Button
                        val pdfFile = renderAndCreatePdf(
                            context, base, processedOverlayBitmap,
                            normX, normY, overlayWidthRatio, rotationDeg, overlayAlpha
                        )
                        if (pdfFile != null) {
                            pendingPdfFile = pdfFile
                            savePdfLauncher.launch(pdfFile.name)
                        }
                    },
                    enabled = baseBitmap != null,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Lưu về máy", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showSignatureDialog) {
        SignaturePadDialog(
            onDismiss = { showSignatureDialog = false },
            onSave = { drawnBmp ->
                if (baseBitmap == null) {
                    baseBitmap = createBlankA4Bitmap()
                }
                rawOverlayBitmap = drawnBmp
                removeWhiteBg = false
                processedOverlayBitmap = drawnBmp
                normX = 0.65f
                normY = 0.78f
                overlayWidthRatio = 0.35f
                rotationDeg = 0f
                showSignatureDialog = false
            }
        )
    }
}

@Composable
fun SignaturePadDialog(
    onDismiss: () -> Unit,
    onSave: (Bitmap) -> Unit
) {
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var selectedColor by remember { mutableIntStateOf(AndroidColor.rgb(10, 61, 145)) }
    var padSize by remember { mutableStateOf(IntSize(600, 360)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ký tên trực tiếp", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedColor == AndroidColor.rgb(10, 61, 145),
                        onClick = { selectedColor = AndroidColor.rgb(10, 61, 145) },
                        label = { Text("Mực xanh") }
                    )
                    FilterChip(
                        selected = selectedColor == AndroidColor.BLACK,
                        onClick = { selectedColor = AndroidColor.BLACK },
                        label = { Text("Mực đen") }
                    )
                    FilterChip(
                        selected = selectedColor == AndroidColor.rgb(201, 42, 42),
                        onClick = { selectedColor = AndroidColor.rgb(201, 42, 42) },
                        label = { Text("Mực đỏ") }
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFAFAFA))
                        .border(1.dp, Color.LightGray, RoundedCornerShape(10.dp))
                        .onSizeChanged { padSize = it }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentStroke = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.size > 1) {
                                        strokes.add(currentStroke)
                                    }
                                    currentStroke = emptyList()
                                }
                            )
                        }
                ) {
                    ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                        val composeColor = Color(selectedColor)
                        for (pts in strokes + listOf(currentStroke)) {
                            if (pts.size > 1) {
                                val path = Path().apply {
                                    moveTo(pts.first().x, pts.first().y)
                                    for (pt in pts.drop(1)) {
                                        lineTo(pt.x, pt.y)
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = composeColor,
                                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = strokes.isNotEmpty(),
                onClick = {
                    val w = padSize.width.coerceAtLeast(300)
                    val h = padSize.height.coerceAtLeast(180)
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bmp)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = selectedColor
                        style = Paint.Style.STROKE
                        strokeWidth = 7f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    for (pts in strokes) {
                        if (pts.size > 1) {
                            val p = android.graphics.Path()
                            p.moveTo(pts.first().x, pts.first().y)
                            for (pt in pts.drop(1)) {
                                p.lineTo(pt.x, pt.y)
                            }
                            canvas.drawPath(p, paint)
                        }
                    }
                    onSave(bmp)
                }
            ) {
                Text("Chèn chữ ký")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    strokes.clear()
                    currentStroke = emptyList()
                }) {
                    Text("Ký lại")
                }
                TextButton(onClick = onDismiss) {
                    Text("Đóng")
                }
            }
        }
    )
}

// --- Các hàm xử lý Ảnh & Tạo PDF gốc trên Android ---

fun loadBitmapWithExif(context: Context, uri: Uri): Bitmap? {
    return try {
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: return null

        val rotation = context.contentResolver.openInputStream(uri)?.use { input ->
            val exif = ExifInterface(input)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f

        if (rotation == 0f) raw else {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        }
    } catch (e: Exception) {
        null
    }
}

fun removeWhiteBackground(src: Bitmap, threshold: Int = 215): Bitmap {
    val w = src.width
    val h = src.height
    val pixels = IntArray(w * h)
    src.getPixels(pixels, 0, w, 0, 0, w, h)

    for (i in pixels.indices) {
        val c = pixels[i]
        val a = AndroidColor.alpha(c)
        if (a == 0) continue
        val r = AndroidColor.red(c)
        val g = AndroidColor.green(c)
        val b = AndroidColor.blue(c)
        val lum = (299 * r + 587 * g + 114 * b) / 1000
        if (lum >= threshold) {
            pixels[i] = AndroidColor.TRANSPARENT
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

fun createBlankA4Bitmap(): Bitmap {
    val bmp = Bitmap.createBitmap(1240, 1754, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(AndroidColor.WHITE)
    return bmp
}

fun renderAndCreatePdf(
    context: Context,
    base: Bitmap,
    overlay: Bitmap?,
    normX: Float,
    normY: Float,
    widthRatio: Float,
    rotationDeg: Float,
    alpha: Float
): File? {
    return try {
        val merged = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(merged)
        canvas.drawBitmap(base, 0f, 0f, null)

        if (overlay != null) {
            val targetW = base.width * widthRatio
            val scale = targetW / overlay.width.coerceAtLeast(1).toFloat()
            val targetH = overlay.height * scale
            val cx = normX * base.width
            val cy = normY * base.height

            val matrix = Matrix().apply {
                postTranslate(-overlay.width / 2f, -overlay.height / 2f)
                postScale(scale, scale)
                postRotate(rotationDeg)
                postTranslate(cx, cy)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.alpha = (alpha * 255).roundToInt().coerceIn(0, 255)
            }
            canvas.drawBitmap(overlay, matrix, paint)
        }

        val pdfDoc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(merged.width, merged.height, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        page.canvas.drawBitmap(merged, 0f, 0f, null)
        pdfDoc.finishPage(page)

        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val outFile = File(pdfDir, "TaiLieuDaKy-${System.currentTimeMillis() / 1000}.pdf")
        FileOutputStream(outFile).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()
        outFile
    } catch (e: Exception) {
        Toast.makeText(context, "Lỗi tạo PDF: ${e.message}", Toast.LENGTH_LONG).show()
        null
    }
}

fun sharePdfFile(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Chia sẻ tệp PDF"))
}
