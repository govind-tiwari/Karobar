package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.domain.GstCalculator
import com.example.ocr.OnDeviceOcrAndVoiceParser
import com.example.ocr.ParsedBillDraft
import com.example.ui.AppLocalization
import com.example.ui.AppStrings
import com.example.ui.components.PermissionDeniedRecoveryCard
import com.example.ui.components.openAppPermissionSettings
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.Locale
import java.util.concurrent.Executors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScannerSheet(
  title: String = "Scan Barcode / QR",
  onDismiss: () -> Unit,
  onBarcodeDetected: (String) -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var hasPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    )
  }
  var manualCode by remember { mutableStateOf("") }
  var cameraPermissionDenied by remember { mutableStateOf(false) }
  val launcher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasPermission = granted
      cameraPermissionDenied = !granted
    }
  LaunchedEffect(Unit) {
    if (!hasPermission) launcher.launch(Manifest.permission.CAMERA)
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(if (title == "Scan Barcode / QR") strings.scanBarcodeTitle else title, style = MaterialTheme.typography.titleLarge)
      }

      if (hasPermission) {
        val executor = remember { Executors.newSingleThreadExecutor() }
        val scanner = remember { BarcodeScanning.getClient() }
        DisposableEffect(Unit) {
          onDispose {
            scanner.close()
            executor.shutdown()
          }
        }
        Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
          AndroidView(
            factory = { ctx ->
              val previewView = PreviewView(ctx)
              val future = ProcessCameraProvider.getInstance(ctx)
              future.addListener({
                val provider = future.get()
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis =
                  ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                var handled = false
                analysis.setAnalyzer(executor) { imageProxy ->
                  @Suppress("UnsafeOptInUsageError")
                  val mediaImg = imageProxy.image
                  if (mediaImg != null && !handled) {
                    val img = InputImage.fromMediaImage(mediaImg, imageProxy.imageInfo.rotationDegrees)
                    scanner.process(img)
                      .addOnSuccessListener { list ->
                        val raw = list.firstOrNull()?.rawValue
                        if (!raw.isNullOrBlank() && !handled) {
                          handled = true
                          onBarcodeDetected(raw)
                        }
                      }
                      .addOnCompleteListener { imageProxy.close() }
                  } else {
                    imageProxy.close()
                  }
                }
                try {
                  provider.unbindAll()
                  provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                } catch (_: Exception) {
                }
              }, ContextCompat.getMainExecutor(ctx))
              previewView
            },
            modifier = Modifier.fillMaxWidth().height(230.dp),
          )
        }
      } else {
        if (cameraPermissionDenied) {
          PermissionDeniedRecoveryCard(
            title = "Camera Permission Denied",
            rationale = "Allow Camera access in App Settings to scan barcodes live, or type the code manually below.",
            onRetry = { launcher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = { openAppPermissionSettings(context) },
          )
        } else {
          OutlinedButton(onClick = { launcher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.CameraAlt, contentDescription = null)
            Spacer(modifier = Modifier.padding(4.dp))
            Text("Grant Camera Permission")
          }
        }
      }

      OutlinedTextField(
        value = manualCode,
        onValueChange = { manualCode = it },
        label = { Text(strings.enterBarcodeManualHint) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(strings.cancelLabel) }
        Button(
          onClick = { if (manualCode.isNotBlank()) onBarcodeDetected(manualCode.trim()) },
          enabled = manualCode.isNotBlank(),
          modifier = Modifier.weight(1f),
        ) { Text(strings.applyLabel) }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrBillScannerSheet(
  initialImageUri: Uri? = null,
  onDismiss: () -> Unit,
  onApplyDraft: (ParsedBillDraft) -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isProcessing by remember { mutableStateOf(false) }
  var draft by remember { mutableStateOf<ParsedBillDraft?>(null) }
  var errorMsg by remember { mutableStateOf<String?>(null) }
  var pasteText by remember { mutableStateOf("") }

  fun processUri(uri: Uri) {
    isProcessing = true
    errorMsg = null
    scope.launch {
      OnDeviceOcrAndVoiceParser.recognizeImageUri(context, uri).fold(
        onSuccess = {
          draft = it
          isProcessing = false
        },
        onFailure = {
          errorMsg = it.message ?: "OCR failed"
          isProcessing = false
        },
      )
    }
  }

  LaunchedEffect(initialImageUri) {
    if (initialImageUri != null) processUri(initialImageUri)
  }

  val galleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
      if (uri != null) processUri(uri)
    }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(strings.scanBillOcrTitle, style = MaterialTheme.typography.titleLarge)
      Text(
        "Uses offline Google ML Kit Text Recognition (100% free, zero API cost) to extract GSTIN, invoice #, and items from a bill photo.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Button(
        onClick = { galleryLauncher.launch("image/*") },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
        Spacer(modifier = Modifier.padding(4.dp))
        Text("Pick Bill Photo / Screenshot")
      }

      if (isProcessing) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CircularProgressIndicator(modifier = Modifier.padding(4.dp))
          Text("Scanning text on-device...")
        }
      }

      errorMsg?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

      OutlinedTextField(
        value = pasteText,
        onValueChange = { pasteText = it },
        label = { Text("Or paste bill text to parse") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth(),
      )
      if (pasteText.isNotBlank()) {
        OutlinedButton(onClick = { draft = OnDeviceOcrAndVoiceParser.parseBillText(pasteText) }) {
          Text("Parse Pasted Text")
        }
      }

      draft?.let { d ->
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Detected Bill Details", style = MaterialTheme.typography.titleSmall)
            if (d.detectedPartyName.isNotBlank()) Text("Party: ${d.detectedPartyName}", style = MaterialTheme.typography.bodySmall)
            if (d.detectedGstin.isNotBlank()) Text("GSTIN: ${d.detectedGstin}", style = MaterialTheme.typography.bodySmall)
            if (d.detectedInvoiceNumber.isNotBlank()) Text("Bill #: ${d.detectedInvoiceNumber}", style = MaterialTheme.typography.bodySmall)
            if (d.detectedTotalPaise > 0L) Text("Detected Total: ${GstCalculator.formatInr(d.detectedTotalPaise)}", style = MaterialTheme.typography.bodySmall)
            Text("Candidate Line Items: ${d.detectedLines.size}", style = MaterialTheme.typography.bodySmall)
            d.detectedLines.take(5).forEach { line ->
              Text(
                "• ${line.name}: ${GstCalculator.formatQty(line.qtyMilli)} × ${GstCalculator.formatInr(line.ratePaise)}",
                style = MaterialTheme.typography.labelSmall,
              )
            }
          }
        }
        Button(
          onClick = { onApplyDraft(d) },
          modifier = Modifier.fillMaxWidth(),
        ) { Text("Create Draft Voucher from Scan") }
      }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceInvoiceSheet(
  onDismiss: () -> Unit,
  onApplyDraft: (ParsedBillDraft) -> Unit,
  strings: AppStrings = AppLocalization.forLang("en"),
) {
  val context = LocalContext.current
  var hasMic by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    )
  }
  var micDenied by remember { mutableStateOf(false) }
  val permLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasMic = granted
      micDenied = !granted
    }
  var transcript by remember { mutableStateOf("") }
  var isListening by remember { mutableStateOf(false) }
  var speechError by remember { mutableStateOf<String?>(null) }

  val recognizer = remember(context) {
    if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
  }
  DisposableEffect(recognizer) {
    onDispose { recognizer?.destroy() }
  }

  val parsed = remember(transcript) { OnDeviceOcrAndVoiceParser.parseVoiceTranscript(transcript) }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().imePadding().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(strings.voiceInvoiceTitle, style = MaterialTheme.typography.titleLarge)
      Text(
        strings.speakInvoiceHint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Button(
        onClick = {
          if (!hasMic) {
            permLauncher.launch(Manifest.permission.RECORD_AUDIO)
          } else if (recognizer != null) {
            speechError = null
            isListening = true
            recognizer.setRecognitionListener(
              object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { isListening = false }
                override fun onError(error: Int) {
                  isListening = false
                  speechError = "Mic error ($error) — you can type/edit the phrase below"
                }
                override fun onResults(results: Bundle?) {
                  isListening = false
                  val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                  if (!text.isNullOrBlank()) transcript = text
                }
                override fun onPartialResults(partialResults: Bundle?) {
                  val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                  if (!text.isNullOrBlank()) transcript = text
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
              }
            )
            val intent =
              Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("en", "IN"))
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
              }
            recognizer.startListening(intent)
          } else {
            speechError = "Speech service unavailable on this device; type below instead."
          }
        },
        modifier = Modifier.fillMaxWidth(),
      ) {
        Icon(Icons.Filled.Mic, contentDescription = null)
        Spacer(modifier = Modifier.padding(4.dp))
        Text(if (isListening) "Listening..." else "Speak Invoice")
      }

      if (micDenied && !hasMic) {
        PermissionDeniedRecoveryCard(
          title = "Microphone Permission Needed",
          rationale = "Allow Microphone access in App Settings for hands-free voice billing, or edit the transcript box below.",
          onRetry = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
          onOpenSettings = { openAppPermissionSettings(context) },
        )
      }

      speechError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

      OutlinedTextField(
        value = transcript,
        onValueChange = { transcript = it },
        label = { Text("Transcript (editable)") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )

      if (parsed.detectedLines.isNotEmpty() || parsed.detectedPartyName.isNotBlank()) {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (parsed.detectedPartyName.isNotBlank()) {
              Text("Party: ${parsed.detectedPartyName}", style = MaterialTheme.typography.titleSmall)
            }
            parsed.detectedLines.forEach { l ->
              Text(
                "• ${l.name} — ${GstCalculator.formatQty(l.qtyMilli)} @ ${GstCalculator.formatInr(l.ratePaise)}",
                style = MaterialTheme.typography.bodySmall,
              )
            }
          }
        }
      }

      Button(
        onClick = { onApplyDraft(parsed) },
        enabled = parsed.detectedLines.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
      ) { Text(strings.parseVoiceDraftLabel) }
      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}
