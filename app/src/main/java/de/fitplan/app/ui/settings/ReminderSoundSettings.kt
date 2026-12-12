package de.fitplan.app.ui.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import de.fitplan.app.R
import de.fitplan.app.core.model.ReminderSound
import de.fitplan.app.core.model.Settings
import de.fitplan.app.reminders.ReminderSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Zeile „Erinnerungston“ mit Auswahldialog und Schalter „Mit Weckerlautstärke“. */
@Composable
fun ReminderSoundRows(settings: Settings, snackbar: SnackbarHostState, update: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf<Ringtone?>(null) }
    val messageImportFailed = stringResource(R.string.sound_import_failed)
    val pickerTitle = stringResource(R.string.sound_title)
    val customLabel = stringResource(R.string.sound_custom)

    fun stopPreview() {
        runCatching { playing?.stop() }
        playing = null
    }

    fun play(uri: Uri, alarmVolume: Boolean = settings.reminderAlarmVolume) {
        stopPreview()
        playing = ReminderSounds.preview(context, uri, alarmVolume)
    }

    DisposableEffect(Unit) { onDispose { stopPreview() } }

    fun chooseCustom(uri: Uri, name: String) {
        update { it.copy(reminderSound = ReminderSound.CUSTOM, customSoundUri = uri.toString(), customSoundName = name) }
        play(uri)
    }

    val phonePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
            ?: return@rememberLauncherForActivityResult
        chooseCustom(uri, ReminderSounds.ringtoneTitle(context, uri) ?: customLabel)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) runCatching { ReminderSounds.importCustom(context, source) }.getOrNull() else null
            }
            if (imported == null) {
                snackbar.showSnackbar(messageImportFailed)
            } else {
                chooseCustom(imported.first, imported.second)
            }
        }
    }

    Row(
        Modifier
            .fillMaxWidth()
            .clickable { showDialog = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.sound_title), style = MaterialTheme.typography.bodyLarge)
            Text(
                ReminderSounds.displayName(context, settings),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    SettingsSwitchRow(
        title = stringResource(R.string.sound_alarm_volume),
        subtitle = stringResource(R.string.sound_alarm_volume_text),
        checked = settings.reminderAlarmVolume,
    ) { on -> update { it.copy(reminderAlarmVolume = on) } }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = {
                stopPreview()
                showDialog = false
            },
            title = { Text(stringResource(R.string.sound_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        stringResource(R.string.sound_dialog_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    (ReminderSounds.bundled + ReminderSound.SYSTEM).forEach { sound ->
                        SoundOption(stringResource(ReminderSounds.label(sound)), selected = settings.reminderSound == sound) {
                            update { it.copy(reminderSound = sound) }
                            play(ReminderSounds.uri(context, settings.copy(reminderSound = sound)))
                        }
                    }
                    if (settings.customSoundUri.isNotBlank()) {
                        SoundOption(
                            settings.customSoundName.ifBlank { stringResource(R.string.sound_custom) },
                            selected = settings.reminderSound == ReminderSound.CUSTOM,
                        ) {
                            update { it.copy(reminderSound = ReminderSound.CUSTOM) }
                            play(ReminderSounds.uri(context, settings.copy(reminderSound = ReminderSound.CUSTOM)))
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    PickRow(Icons.Rounded.LibraryMusic, stringResource(R.string.sound_pick_phone), stringResource(R.string.sound_pick_phone_text)) {
                        stopPreview()
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, pickerTitle)
                        if (settings.reminderSound == ReminderSound.CUSTOM && settings.customSoundUri.isNotBlank()) {
                            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, settings.customSoundUri.toUri())
                        }
                        try {
                            phonePicker.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            scope.launch { snackbar.showSnackbar(messageImportFailed) }
                        }
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        PickRow(Icons.Rounded.AudioFile, stringResource(R.string.sound_pick_file), stringResource(R.string.sound_pick_file_text)) {
                            stopPreview()
                            try {
                                filePicker.launch(arrayOf("audio/*"))
                            } catch (_: ActivityNotFoundException) {
                                scope.launch { snackbar.showSnackbar(messageImportFailed) }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    stopPreview()
                    showDialog = false
                }) { Text(stringResource(R.string.done)) }
            },
        )
    }
}

@Composable
private fun SoundOption(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PickRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
