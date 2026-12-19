package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BusinessEntity
import com.example.domain.IndianStates
import com.example.ui.components.IndianStatePicker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessSetupScreen(
  existingBusiness: BusinessEntity?,
  canNavigateBack: Boolean,
  onNavigateBack: () -> Unit,
  onSave: (
    legalName: String,
    tradeName: String,
    phone: String,
    email: String,
    gstin: String,
    gstRegistered: Boolean,
    stateCode: String,
    address: String,
    invoicePrefix: String,
    nextInvoiceNumber: Long,
    upiId: String,
    terms: String,
  ) -> Unit,
) {
  var legalName by remember(existingBusiness) { mutableStateOf(existingBusiness?.legalName ?: "") }
  var tradeName by remember(existingBusiness) { mutableStateOf(existingBusiness?.tradeName ?: "") }
  var phone by remember(existingBusiness) { mutableStateOf(existingBusiness?.phone ?: "") }
  var email by remember(existingBusiness) { mutableStateOf(existingBusiness?.email ?: "") }
  var gstRegistered by remember(existingBusiness) {
    mutableStateOf(existingBusiness?.gstRegistered ?: true)
  }
  var gstin by remember(existingBusiness) { mutableStateOf(existingBusiness?.gstin ?: "") }
  var stateCode by remember(existingBusiness) {
    mutableStateOf(existingBusiness?.stateCode ?: "27")
  }
  var address by remember(existingBusiness) { mutableStateOf(existingBusiness?.address ?: "") }
  var invoicePrefix by remember(existingBusiness) {
    mutableStateOf(existingBusiness?.invoicePrefix ?: "LB-")
  }
  var nextNumberText by remember(existingBusiness) {
    mutableStateOf((existingBusiness?.nextInvoiceNumber ?: 1L).toString())
  }
  var upiId by remember(existingBusiness) { mutableStateOf(existingBusiness?.upiId ?: "") }
  var terms by remember(existingBusiness) {
    mutableStateOf(
      existingBusiness?.termsAndConditions
        ?: "Goods once sold will not be taken back. Subject to local jurisdiction."
    )
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            if (existingBusiness == null) "Setup Your Business" else "Edit Business Profile"
          )
        },
        navigationIcon = {
          if (canNavigateBack) {
            IconButton(
              onClick = onNavigateBack,
              modifier = Modifier.testTag("business_setup_back"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
      )
    }
  ) { innerPadding ->
    Column(
      modifier =
        Modifier.fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Identity & GST Details", style = MaterialTheme.typography.titleMedium)

            OutlinedTextField(
              value = legalName,
              onValueChange = { legalName = it },
              label = { Text("Business Legal Name *") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("business_name_input"),
            )

            OutlinedTextField(
              value = tradeName,
              onValueChange = { tradeName = it },
              label = { Text("Trade / Shop Name (Optional)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("GST Registered Business", style = MaterialTheme.typography.titleSmall)
                Text(
                  "Enable tax invoices with CGST, SGST & IGST",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = gstRegistered,
                onCheckedChange = { gstRegistered = it },
                modifier = Modifier.testTag("gst_registered_switch"),
              )
            }

            if (gstRegistered) {
              OutlinedTextField(
                value = gstin,
                onValueChange = { raw ->
                  val upper = raw.uppercase().take(15)
                  gstin = upper
                  IndianStates.fromGstin(upper)?.let { matched -> stateCode = matched.code }
                },
                label = { Text("15-Digit GSTIN (Optional)") },
                placeholder = { Text("e.g. 27ABCDE1234F1Z5") },
                singleLine = true,
                isError = gstin.isNotBlank() && !IndianStates.isValidGstin(gstin),
                supportingText = {
                  if (gstin.isNotBlank() && !IndianStates.isValidGstin(gstin)) {
                    Text("Invalid GSTIN format")
                  }
                },
                keyboardOptions =
                  KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                modifier = Modifier.fillMaxWidth().testTag("business_gstin_input"),
              )
            }

            IndianStatePicker(
              selectedStateCode = stateCode,
              onStateSelected = { stateCode = it.code },
              label = "Business State (For CGST/SGST vs IGST)",
            )
          }
        }

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Contact & Invoice Numbering", style = MaterialTheme.typography.titleMedium)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.take(15) },
                label = { Text("Phone") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }

            OutlinedTextField(
              value = address,
              onValueChange = { address = it },
              label = { Text("Business Address") },
              minLines = 2,
              maxLines = 3,
              modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedTextField(
                value = invoicePrefix,
                onValueChange = { invoicePrefix = it.take(16) },
                label = { Text("Invoice Prefix") },
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
              OutlinedTextField(
                value = nextNumberText,
                onValueChange = { nextNumberText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Next Bill #") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f),
              )
            }

            OutlinedTextField(
              value = upiId,
              onValueChange = { upiId = it },
              label = { Text("UPI ID for Payment Reminders (Optional)") },
              placeholder = { Text("business@upi") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
              value = terms,
              onValueChange = { terms = it },
              label = { Text("Invoice Terms & Conditions") },
              minLines = 2,
              maxLines = 3,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Button(
          onClick = {
            onSave(
              legalName,
              tradeName,
              phone,
              email,
              gstin,
              gstRegistered,
              stateCode,
              address,
              invoicePrefix,
              nextNumberText.toLongOrNull()?.coerceAtLeast(1L) ?: 1L,
              upiId,
              terms,
            )
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_business_button"),
        ) {
          Text(if (existingBusiness == null) "Save & Open Dashboard" else "Update Business")
        }

        Spacer(modifier = Modifier.height(24.dp))
      }
    }
  }
}
