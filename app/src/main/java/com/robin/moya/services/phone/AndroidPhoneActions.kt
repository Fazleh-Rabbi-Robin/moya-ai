package com.robin.moya.services.phone

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.net.Uri
import androidx.core.content.ContextCompat
import com.robin.moya.MainActivity
import com.robin.moya.domain.usecases.Contact
import com.robin.moya.domain.usecases.ContactMatch
import com.robin.moya.domain.usecases.ContactMatcher
import android.provider.Settings
import com.robin.moya.domain.interfaces.ActionResult
import com.robin.moya.domain.interfaces.PhoneActions
import com.robin.moya.domain.models.ProposedAction
import com.robin.moya.domain.models.SettingsPage
import com.robin.moya.domain.usecases.AppEntry
import com.robin.moya.domain.usecases.AppMatcher
import com.robin.moya.domain.usecases.SafeUrl

class AndroidPhoneActions(private val context: Context) : PhoneActions {

    override fun run(action: ProposedAction): ActionResult = try {
        when (action) {
            is ProposedAction.OpenApp -> openApp(action.appName)
            is ProposedAction.OpenWebsite -> openWebsite(action.url)
            is ProposedAction.OpenSettingsPage -> openSettings(action.page)
            is ProposedAction.CopyText -> copy(action.text, "Text copy হয়েছে ✓")
            is ProposedAction.DraftReply -> copy(
                action.text,
                "Draft copy হয়েছে ✓ ${action.recipient}-এর chat-এ paste করে নিজে Send দাও।",
            )
            is ProposedAction.CallContact -> call(action.name)
            ProposedAction.UnlockScreen -> unlock()
            is ProposedAction.Remember, is ProposedAction.Forget -> ActionResult(false, "Memory action এখানে চলে না।")
            ProposedAction.CancelTask -> ActionResult(true, "")
        }
    } catch (e: ActivityNotFoundException) {
        ActionResult(false, "এটা খোলার app phone-এ পাওয়া যায়নি।")
    } catch (e: SecurityException) {
        ActionResult(false, "Phone এটা খুলতে দিল না।")
    }

    private fun launch(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun installedApps(): List<AppEntry> {
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return pm.queryIntentActivities(main, 0).map {
            AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName)
        }
    }

    private fun openApp(name: String): ActionResult {
        val entry = AppMatcher.match(name, installedApps())
            ?: return ActionResult(false, "$name নামে app খুঁজে পাইনি।")
        val intent = context.packageManager.getLaunchIntentForPackage(entry.packageName)
            ?: return ActionResult(false, "${entry.label} খোলা যায়নি।")
        launch(intent)
        return ActionResult(true, "${entry.label} খুলছি।")
    }

    private fun openWebsite(url: String): ActionResult {
        val safe = SafeUrl.normalize(url) ?: return ActionResult(false, "Link-টা নিরাপদ মনে হয়নি, তাই খুলিনি।")
        launch(Intent(Intent.ACTION_VIEW, Uri.parse(safe)))
        return ActionResult(true, "Website খুলছি।")
    }

    private fun openSettings(page: SettingsPage): ActionResult {
        val action = when (page) {
            SettingsPage.Wifi -> Settings.ACTION_WIFI_SETTINGS
            SettingsPage.Bluetooth -> Settings.ACTION_BLUETOOTH_SETTINGS
            SettingsPage.Sound -> Settings.ACTION_SOUND_SETTINGS
            SettingsPage.Display -> Settings.ACTION_DISPLAY_SETTINGS
            SettingsPage.Battery -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            SettingsPage.Apps -> Settings.ACTION_APPLICATION_SETTINGS
            SettingsPage.Notifications -> "android.settings.ALL_APPS_NOTIFICATION_SETTINGS"
            SettingsPage.Location -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
        }
        try {
            launch(Intent(action))
        } catch (e: ActivityNotFoundException) {
            launch(Intent(Settings.ACTION_SETTINGS))
        }
        return ActionResult(true, "${page.label} settings খুলছি।")
    }

    private fun copy(text: String, okMessage: String): ActionResult {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Moya", text))
        return ActionResult(true, okMessage)
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun readContacts(): List<Contact> {
        val result = LinkedHashMap<String, Pair<String, Int>>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI, projection, null, null, null,
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0)?.trim().orEmpty()
                val number = c.getString(1)?.trim().orEmpty()
                if (name.isEmpty() || number.isEmpty()) continue
                val isMobile = c.getInt(2) == ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                val old = result[name]
                if (old == null || (isMobile && old.second != ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)) {
                    result[name] = number to c.getInt(2)
                }
            }
        }
        return result.map { Contact(it.key, it.value.first) }
    }

    private fun call(name: String): ActionResult {
        if (!granted(Manifest.permission.READ_CONTACTS)) {
            return ActionResult(false, "Contacts permission দেওয়া নেই। Moya Settings-এ Calls অংশ থেকে দাও।")
        }
        return when (val m = ContactMatcher.match(name, readContacts())) {
            ContactMatch.NotFound -> ActionResult(false, "$name নামে কাউকে পেলাম না।")
            is ContactMatch.Ambiguous -> ActionResult(false, "কোনটা: ${m.names.joinToString(" না ")}?")
            is ContactMatch.Found -> {
                val uri = Uri.fromParts("tel", m.contact.number, null)
                if (granted(Manifest.permission.CALL_PHONE)) {
                    launch(Intent(Intent.ACTION_CALL, uri))
                    ActionResult(true, "${m.contact.name}-কে call করছি।")
                } else {
                    launch(Intent(Intent.ACTION_DIAL, uri))
                    ActionResult(true, "Dialer খুলেছি, call বাটন চাপো।")
                }
            }
        }
    }

    private fun unlock(): ActionResult {
        launch(
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_UNLOCK, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        return ActionResult(true, "Unlock screen আনছি।")
    }
}
