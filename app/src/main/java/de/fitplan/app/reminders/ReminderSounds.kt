package de.fitplan.app.reminders

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings.System.DEFAULT_NOTIFICATION_URI
import androidx.annotation.RequiresApi
import androidx.annotation.StringRes
import androidx.core.content.edit
import androidx.core.net.toUri
import de.fitplan.app.R
import de.fitplan.app.core.model.ReminderSound
import de.fitplan.app.core.model.Settings

/** Erinnerungstöne: Auswahl, Adresse für den Benachrichtigungskanal, Probehören und eigene Audiodateien. */
object ReminderSounds {

    /** Die mitgelieferten Töne, in der Reihenfolge der Auswahlliste. */
    val bundled = listOf(ReminderSound.SIGNAL, ReminderSound.RING, ReminderSound.GONG, ReminderSound.CHIME)

    /** Größte eigene Audiodatei; längere Stücke eignen sich ohnehin nicht als Erinnerung. */
    const val MAX_CUSTOM_BYTES = 5L * 1024 * 1024

    private const val PREFS = "reminder_sounds"
    private const val KEY_OWN_URI = "own_custom_uri"

    @StringRes
    fun label(sound: ReminderSound): Int = when (sound) {
        ReminderSound.SIGNAL -> R.string.sound_signal
        ReminderSound.RING -> R.string.sound_ring
        ReminderSound.GONG -> R.string.sound_gong
        ReminderSound.CHIME -> R.string.sound_chime
        ReminderSound.SYSTEM -> R.string.sound_system
        ReminderSound.CUSTOM -> R.string.sound_custom
    }

    /** Name des eingestellten Tons für die Anzeige. */
    fun displayName(context: Context, settings: Settings): String =
        if (settings.reminderSound == ReminderSound.CUSTOM && settings.customSoundName.isNotBlank()) {
            settings.customSoundName
        } else {
            context.getString(label(settings.reminderSound))
        }

    fun bundledUri(context: Context, sound: ReminderSound): Uri? {
        val res = when (sound) {
            ReminderSound.SIGNAL -> R.raw.erinnerung_signal
            ReminderSound.RING -> R.raw.erinnerung_klingel
            ReminderSound.GONG -> R.raw.erinnerung_gong
            ReminderSound.CHIME -> R.raw.erinnerung_gloeckchen
            else -> return null
        }
        return "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$res".toUri()
    }

    /**
     * Adresse des Tons, den die Erinnerungen abspielen. Ist ein eigener Ton nicht (mehr) lesbar –
     * gelöscht oder aus einem Backup von einem anderen Handy –, wird das Signal verwendet.
     */
    fun uri(context: Context, settings: Settings): Uri = when (settings.reminderSound) {
        ReminderSound.SYSTEM -> DEFAULT_NOTIFICATION_URI
        ReminderSound.CUSTOM -> settings.customSoundUri.takeIf { it.isNotBlank() }?.toUri()?.takeIf { isReadable(context, it) }
            ?: bundledUri(context, ReminderSound.SIGNAL)!!
        else -> bundledUri(context, settings.reminderSound)!!
    }

    fun attributes(alarmVolume: Boolean): AudioAttributes = AudioAttributes.Builder()
        .setUsage(if (alarmVolume) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    fun isReadable(context: Context, uri: Uri): Boolean =
        runCatching { context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false }.getOrDefault(false)

    /** Spielt den Ton zur Probe ab; der Aufrufer stoppt ihn mit [Ringtone.stop]. */
    fun preview(context: Context, uri: Uri, alarmVolume: Boolean): Ringtone? = runCatching {
        RingtoneManager.getRingtone(context, uri)?.apply {
            audioAttributes = attributes(alarmVolume)
            play()
        }
    }.getOrNull()

    /** Titel eines Tons aus der Tonauswahl des Handys. */
    fun ringtoneTitle(context: Context, uri: Uri): String? =
        runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull()?.takeIf { it.isNotBlank() }

    /**
     * Kopiert eine vom Nutzer gewählte Audiodatei in den Ordner „Notifications/Medinizer“ des Handys.
     * Nur dort kann Android sie als Benachrichtigungston abspielen. Gibt Adresse und Namen zurück,
     * oder null, wenn die Datei fehlt oder zu groß ist.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    fun importCustom(context: Context, source: Uri): Pair<Uri, String>? {
        val resolver = context.contentResolver
        var name = "Eigener Ton"
        var size = -1L
        resolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)?.let { name = it }
                if (!cursor.isNull(1)) size = cursor.getLong(1)
            }
        }
        if (size > MAX_CUSTOM_BYTES) return null
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name)
            put(MediaStore.Audio.Media.MIME_TYPE, resolver.getType(source) ?: "audio/*")
            put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_NOTIFICATIONS}/Medinizer")
            put(MediaStore.Audio.Media.IS_NOTIFICATION, 1)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val target = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values) ?: return null
        val copied = runCatching {
            resolver.openInputStream(source)?.use { input ->
                resolver.openOutputStream(target)?.use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        check(total <= MAX_CUSTOM_BYTES) { "Datei zu groß" }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: error("Datei nicht lesbar")
        }.isSuccess
        if (!copied) {
            runCatching { resolver.delete(target, null, null) }
            return null
        }
        resolver.update(target, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
        // Den vorher importierten eigenen Ton aufräumen – nie aber einen Ton aus der Tonauswahl des Handys.
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_OWN_URI, null)?.let { old -> runCatching { resolver.delete(old.toUri(), null, null) } }
        prefs.edit { putString(KEY_OWN_URI, target.toString()) }
        return target to name.substringBeforeLast('.')
    }
}
