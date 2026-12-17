package com.micuadre.app.presentation.backup

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.micuadre.app.R
import com.micuadre.app.domain.backup.BackupSummary
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * JSON files. Some providers report them as files of unknown type; without it the user could not pick
 * their own copy there. What is not a backup is rejected when it is read.
 */
private val RESTORE_TYPES = arrayOf("application/json", "application/octet-stream")

/** Registers the system file pickers and opens them when [viewModel] asks. */
@Composable
fun BackupPickers(viewModel: BackupViewModel) {
    val context = LocalContext.current
    val createDocument = rememberLauncherForActivityResult(CreateDocument("application/json")) {
        viewModel.onExportTargetPicked(it?.toString())
    }
    val openDocument = rememberLauncherForActivityResult(OpenDocument()) {
        viewModel.onRestoreSourcePicked(it?.toString())
    }
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            try {
                when (effect) {
                    is BackupEffect.PickExportTarget -> createDocument.launch(effect.fileName)
                    BackupEffect.PickRestoreSource -> openDocument.launch(RESTORE_TYPES)
                }
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(context, R.string.backup_no_picker, Toast.LENGTH_LONG).show()
            }
        }
    }
}

@Composable
fun BackupDialogs(viewModel: BackupViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val dismiss = viewModel::onDismiss
    when (val step = state.step) {
        null -> Unit
        BackupStep.ChoosePassword -> ChoosePasswordDialog(
            onContinue = viewModel::onPasswordChosen,
            onDismiss = dismiss
        )
        is BackupStep.Working -> WorkingDialog(stringResource(step.message))
        is BackupStep.EnterPassword -> EnterPasswordDialog(
            wasWrong = step.wasWrong,
            onContinue = viewModel::onPasswordEntered,
            onDismiss = dismiss
        )
        is BackupStep.ConfirmRestore -> ConfirmRestoreDialog(
            summary = step.summary,
            onConfirm = viewModel::onRestoreConfirmed,
            onDismiss = dismiss
        )
        is BackupStep.Finished -> AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(step.title)) },
            text = { Text(stringResource(step.message)) },
            confirmButton = { TextButton(onClick = dismiss) { Text(stringResource(R.string.backup_accept)) } }
        )
    }
}

@Composable
private fun ChoosePasswordDialog(onContinue: (String) -> Unit, onDismiss: () -> Unit) {
    // Not saveable on purpose: saved state is written to disk.
    var password by remember { mutableStateOf("") }
    var repeated by remember { mutableStateOf("") }
    val mismatch = repeated.isNotEmpty() && repeated != password
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_export_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.backup_password_hint))
                PasswordField(password, { password = it }, stringResource(R.string.backup_password_optional))
                if (password.isNotEmpty()) {
                    PasswordField(
                        repeated, { repeated = it }, stringResource(R.string.backup_password_repeat),
                        error = if (mismatch) stringResource(R.string.backup_password_mismatch) else null
                    )
                    Text(
                        stringResource(R.string.backup_password_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onContinue(password) },
                enabled = password.isEmpty() || password == repeated
            ) { Text(stringResource(R.string.backup_choose_place)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.backup_cancel)) } }
    )
}

@Composable
private fun EnterPasswordDialog(wasWrong: Boolean, onContinue: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_protected_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.backup_enter_password))
                PasswordField(
                    password, { password = it }, stringResource(R.string.backup_password),
                    error = if (wasWrong) stringResource(R.string.backup_password_wrong) else null
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onContinue(password) }, enabled = password.isNotEmpty()) { Text(stringResource(R.string.backup_open)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.backup_cancel)) } }
    )
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String, error: String? = null) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun ConfirmRestoreDialog(summary: BackupSummary, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.backup_made_on, formatDate(summary.createdAt)))
                Column {
                    Text(pluralStringResource(R.plurals.backup_shifts, summary.shifts, summary.shifts))
                    Text(pluralStringResource(R.plurals.backup_trips, summary.trips, summary.trips))
                    Text(pluralStringResource(R.plurals.backup_platforms, summary.platforms, summary.platforms))
                    Text(pluralStringResource(R.plurals.backup_deductions, summary.deductions, summary.deductions))
                }
                Text(
                    stringResource(R.string.backup_replace_warning),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.backup_replace), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.backup_cancel)) } }
    )
}

@Composable
private fun WorkingDialog(message: String) {
    AlertDialog(
        onDismissRequest = {},
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                Text(message)
            }
        },
        confirmButton = {}
    )
}

private fun formatDate(millis: Long): String =
    DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy, h:mm a", Locale("es", "CO"))
        .format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
