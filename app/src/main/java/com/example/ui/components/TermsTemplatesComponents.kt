package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TermsTemplateItem
import java.util.UUID

/**
 * Reusable Terms & Conditions Template Manager with STRICT separation between
 * **Invoice Terms** and **Quotation Terms**.
 *
 * Editing or deleting a template affects only future documents — previously issued
 * invoices and quotations preserve their saved document-level snapshot.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TermsTemplatesManagerSheet(
  templates: List<TermsTemplateItem>,
  initialDocType: String = "INVOICE",
  onDismiss: () -> Unit,
  onSaveTemplate: (TermsTemplateItem) -> Unit,
  onDeleteTemplate: (templateId: String) -> Unit,
  onSetDefault: (templateId: String, docType: String) -> Unit,
) {
  var activeDocType by remember(initialDocType) {
    mutableStateOf(if (initialDocType.equals("QUOTATION", ignoreCase = true)) "QUOTATION" else "INVOICE")
  }
  var editingTemplate by remember { mutableStateOf<TermsTemplateItem?>(null) }
  var showEditor by remember { mutableStateOf(false) }
  var pendingDelete by remember { mutableStateOf<TermsTemplateItem?>(null) }

  val scoped = remember(templates, activeDocType) {
    templates.filter { it.docType.equals(activeDocType, ignoreCase = true) }
      .sortedWith(compareByDescending<TermsTemplateItem> { it.isDefault }.thenByDescending { it.updatedAtMs })
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Gavel, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Text("Terms & Conditions", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
          onClick = {
            editingTemplate = null
            showEditor = true
          },
          enabled = templates.size < 10,
          modifier = Modifier.testTag("add_terms_template_btn"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("New", maxLines = 1, softWrap = false)
        }
      }

      Text(
        "Manage separate reusable terms for Invoices and Quotations. Updating a template never changes previously issued documents.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        listOf("INVOICE" to "Invoice Terms", "QUOTATION" to "Quotation Terms").forEachIndexed { idx, (code, label) ->
          SegmentedButton(
            selected = activeDocType == code,
            onClick = { activeDocType = code },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2),
            modifier = Modifier.testTag("terms_tab_$code"),
          ) {
            Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
          }
        }
      }

      if (scoped.isEmpty()) {
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              "No saved ${if (activeDocType == "QUOTATION") "quotation" else "invoice"} templates yet.",
              style = MaterialTheme.typography.titleSmall,
            )
            Text(
              if (activeDocType == "QUOTATION") {
                "Quotations stay separate and will NOT automatically copy invoice terms. Tap \"New\" to create quotation validity & acceptance terms."
              } else {
                "Create reusable payment, warranty, or jurisdiction clauses for your tax invoices."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        scoped.forEach { tpl ->
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
              if (tpl.isDefault) 1.5.dp else 1.dp,
              if (tpl.isDefault) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.fillMaxWidth().testTag("terms_tpl_card_${tpl.id}"),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  tpl.title,
                  style = MaterialTheme.typography.titleSmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                if (tpl.isDefault) {
                  StatusPill(
                    text = "Default",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
              Text(
                tpl.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
              )
              HorizontalDivider()
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                if (!tpl.isDefault) {
                  TextButton(onClick = { onSetDefault(tpl.id, tpl.docType) }) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Set Default", maxLines = 1, softWrap = false)
                  }
                } else {
                  Spacer(modifier = Modifier.width(4.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                  IconButton(
                    onClick = {
                      editingTemplate = tpl
                      showEditor = true
                    },
                    modifier = Modifier.testTag("edit_terms_${tpl.id}"),
                  ) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit template")
                  }
                  IconButton(
                    onClick = { pendingDelete = tpl },
                    modifier = Modifier.testTag("delete_terms_${tpl.id}"),
                  ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete template", tint = MaterialTheme.colorScheme.error)
                  }
                }
              }
            }
          }
        }
      }

      if (templates.size >= 10) {
        Text(
          "Template limit reached (10/10) to keep cloud sync fast. Edit or delete an unused template.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
    }
  }

  if (showEditor) {
    TermsTemplateEditorDialog(
      docType = editingTemplate?.docType ?: activeDocType,
      existing = editingTemplate,
      onDismiss = {
        showEditor = false
        editingTemplate = null
      },
      onSave = { saved ->
        onSaveTemplate(saved)
        showEditor = false
        editingTemplate = null
      },
    )
  }

  pendingDelete?.let { tpl ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text("Delete Template?") },
      text = {
        Text("Remove \"${tpl.title}\"? Existing issued documents will keep their saved terms intact.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteTemplate(tpl.id)
            pendingDelete = null
          },
          modifier = Modifier.testTag("confirm_delete_terms_btn"),
        ) { Text("Delete") }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
      },
    )
  }
}

/**
 * Pure helper for reordering Terms & Conditions clauses safely (used by UI and unit tests).
 */
internal fun reorderTermsClauses(clauses: List<String>, fromIndex: Int, toIndex: Int): List<String> {
  if (fromIndex !in clauses.indices || toIndex !in clauses.indices || fromIndex == toIndex) return clauses
  val mutable = clauses.toMutableList()
  val item = mutable.removeAt(fromIndex)
  mutable.add(toIndex, item)
  return mutable
}

@Composable
private fun TermsTemplateEditorDialog(
  docType: String,
  existing: TermsTemplateItem?,
  onDismiss: () -> Unit,
  onSave: (TermsTemplateItem) -> Unit,
) {
  var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
  var clauses by remember(existing) {
    val lines = existing?.content?.lines()?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    mutableStateOf(lines.ifEmpty { listOf("") })
  }
  var isDefault by remember(existing) { mutableStateOf(existing?.isDefault ?: false) }
  var showError by remember { mutableStateOf(false) }

  val combinedContent = remember(clauses) {
    clauses.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        "${if (existing == null) "New" else "Edit"} ${if (docType == "QUOTATION") "Quotation" else "Invoice"} Terms",
      )
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = {
            title = it.take(60)
            if (showError && it.isNotBlank()) showError = false
          },
          label = { Text("Template Title *") },
          placeholder = {
            Text(if (docType == "QUOTATION") "e.g. 15-Day Estimate Terms" else "e.g. Standard GST Invoice Terms")
          },
          singleLine = true,
          isError = showError && title.isBlank(),
          modifier = Modifier.fillMaxWidth().testTag("terms_title_input"),
        )
        Text("Clauses (${combinedContent.length}/600 chars)", style = MaterialTheme.typography.labelMedium)
        clauses.forEachIndexed { idx, clauseText ->
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              OutlinedTextField(
                value = clauseText,
                onValueChange = { next ->
                  val updated = clauses.toMutableList()
                  updated[idx] = next.replace('\n', ' ').take(220)
                  clauses = updated
                  if (showError && next.isNotBlank()) showError = false
                },
                label = { Text("Clause ${idx + 1}") },
                maxLines = 3,
                isError = showError && combinedContent.isBlank() && idx == 0,
                modifier = Modifier
                  .fillMaxWidth()
                  .then(if (idx == 0) Modifier.testTag("terms_content_input") else Modifier),
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(
                  onClick = { clauses = reorderTermsClauses(clauses, idx, idx - 1) },
                  enabled = idx > 0,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Filled.ArrowUpward, contentDescription = "Move clause up", modifier = Modifier.size(18.dp))
                }
                IconButton(
                  onClick = { clauses = reorderTermsClauses(clauses, idx, idx + 1) },
                  enabled = idx < clauses.lastIndex,
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Filled.ArrowDownward, contentDescription = "Move clause down", modifier = Modifier.size(18.dp))
                }
                IconButton(
                  onClick = {
                    clauses = if (clauses.size <= 1) listOf("") else clauses.toMutableList().apply { removeAt(idx) }
                  },
                  modifier = Modifier.size(48.dp),
                ) {
                  Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove clause", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
        if (clauses.size < 8 && combinedContent.length < 580) {
          OutlinedButton(
            onClick = { clauses = clauses + "" },
            modifier = Modifier.fillMaxWidth().testTag("add_terms_clause_btn"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Clause", maxLines = 1, softWrap = false)
          }
        }
        if (combinedContent.isNotBlank()) {
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text("Preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              Text(combinedContent.take(600), style = MaterialTheme.typography.bodySmall)
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Set as default for ${if (docType == "QUOTATION") "quotations" else "invoices"}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
          Switch(checked = isDefault, onCheckedChange = { isDefault = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (title.isBlank() || combinedContent.isBlank()) {
            showError = true
          } else {
            onSave(
              TermsTemplateItem(
                id = existing?.id ?: UUID.randomUUID().toString().replace("-", "").take(12),
                docType = docType,
                title = title.trim(),
                content = combinedContent.take(600),
                isDefault = isDefault,
                updatedAtMs = System.currentTimeMillis(),
              )
            )
          }
        },
        modifier = Modifier.testTag("save_terms_template_btn"),
      ) { Text("Save") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

/**
 * Per-document Terms & Conditions selector embedded inside `CreateInvoiceScreen`.
 * Saves an immutable snapshot onto the document and lets users optionally save custom clauses
 * as a reusable template without overwriting existing templates.
 */
@Composable
fun DocumentTermsSelectorSection(
  docType: String,
  templates: List<TermsTemplateItem>,
  selectedTemplateId: String,
  termsText: String,
  onSelectTemplate: (TermsTemplateItem) -> Unit,
  onTermsTextChange: (String) -> Unit,
  onSaveAsNewTemplate: ((title: String, content: String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val scopedTemplates = remember(templates, docType) {
    templates.filter { it.docType.equals(docType, ignoreCase = true) }
  }
  var showSaveAsDialog by remember { mutableStateOf(false) }
  var newTplTitle by remember { mutableStateOf("") }

  FlobizSectionCard(modifier = modifier.fillMaxWidth()) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          "${if (docType == "QUOTATION") "Quotation" else "Invoice"} Terms & Conditions",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.weight(1f),
        )
        if (onSaveAsNewTemplate != null && termsText.isNotBlank() && templates.size < 10) {
          TextButton(
            onClick = {
              newTplTitle = ""
              showSaveAsDialog = true
            },
            modifier = Modifier.testTag("save_doc_terms_as_tpl_btn"),
          ) {
            Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(3.dp))
            Text("Save Template", maxLines = 1, softWrap = false)
          }
        }
      }

      if (scopedTemplates.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          scopedTemplates.forEach { tpl ->
            FilterChip(
              selected = selectedTemplateId == tpl.id,
              onClick = { onSelectTemplate(tpl) },
              label = { Text(tpl.title, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag("doc_terms_chip_${tpl.id}"),
            )
          }
        }
      }

      OutlinedTextField(
        value = termsText,
        onValueChange = { onTermsTextChange(it.take(1200)) },
        label = { Text("Terms printed on this document") },
        placeholder = {
          Text(
            if (docType == "QUOTATION") "e.g. Quote valid for 15 days. Taxes extra as applicable."
            else "e.g. Goods once sold will not be taken back. Subject to local jurisdiction."
          )
        },
        minLines = 2,
        maxLines = 6,
        supportingText = {
          Text("${termsText.length}/1200 • Saved as a snapshot on this document only")
        },
        modifier = Modifier.fillMaxWidth().testTag("doc_terms_text_input"),
      )
    }
  }

  if (showSaveAsDialog && onSaveAsNewTemplate != null) {
    AlertDialog(
      onDismissRequest = { showSaveAsDialog = false },
      title = { Text("Save as New Template") },
      text = {
        OutlinedTextField(
          value = newTplTitle,
          onValueChange = { newTplTitle = it.take(60) },
          label = { Text("Template Title") },
          placeholder = { Text(if (docType == "QUOTATION") "e.g. Standard Quote" else "e.g. Net 30 Terms") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (newTplTitle.isNotBlank()) {
              onSaveAsNewTemplate(newTplTitle.trim(), termsText.trim())
              showSaveAsDialog = false
            }
          },
          enabled = newTplTitle.isNotBlank(),
        ) { Text("Save Template") }
      },
      dismissButton = {
        TextButton(onClick = { showSaveAsDialog = false }) { Text("Cancel") }
      },
    )
  }
}
