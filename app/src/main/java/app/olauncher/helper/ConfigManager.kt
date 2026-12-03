package app.olauncher.helper

import android.content.Context
import android.view.Gravity
import app.olauncher.data.Prefs
import org.json.JSONObject

/**
 * Serialises and deserialises all user-facing Prefs to/from a JSON string.
 * Internal state (firstOpen, timestamps, counters, etc.) is intentionally excluded.
 */
object ConfigManager {

    private const val VERSION = 1

    fun export(prefs: Prefs): String {
        val j = JSONObject()
        j.put("version", VERSION)

        // Appearance
        j.put("appTheme", prefs.appTheme)
        j.put("textSizeScale", prefs.textSizeScale.toDouble())
        j.put("boldFont", prefs.boldFont)
        j.put("fontFamily", prefs.fontFamily)
        j.put("clockFontFamily", prefs.clockFontFamily)
        j.put("clockSizeScale", prefs.clockSizeScale.toDouble())
        j.put("customFontPath", prefs.customFontPath)
        j.put("customClockFontPath", prefs.customClockFontPath)
        j.put("clockTopMargin", prefs.clockTopMargin)

        // Home screen layout
        j.put("homeAppsNum", prefs.homeAppsNum)
        j.put("homeAlignment", prefs.homeAlignment)
        j.put("homeBottomAlignment", prefs.homeBottomAlignment)
        j.put("appLabelAlignment", prefs.appLabelAlignment)
        j.put("showStatusBar", prefs.showStatusBar)
        j.put("dateTimeVisibility", prefs.dateTimeVisibility)
        j.put("autoShowKeyboard", prefs.autoShowKeyboard)

        // Home apps 1–8
        for (i in 1..8) {
            j.put("appName$i", prefs.getAppName(i))
            j.put("appPackage$i", prefs.getAppPackage(i))
            j.put("appActivityClassName$i", prefs.getAppActivityClassName(i))
            j.put("appUser$i", prefs.getAppUser(i))
            j.put("isShortcut$i", prefs.getIsShortcut(i))
            j.put("shortcutId$i", prefs.getShortcutId(i))
        }

        // Swipe gestures
        j.put("swipeLeftEnabled", prefs.swipeLeftEnabled)
        j.put("swipeRightEnabled", prefs.swipeRightEnabled)
        j.put("appNameSwipeLeft", prefs.appNameSwipeLeft)
        j.put("appPackageSwipeLeft", prefs.appPackageSwipeLeft)
        j.put("appActivityClassNameSwipeLeft", prefs.appActivityClassNameSwipeLeft ?: "")
        j.put("appUserSwipeLeft", prefs.appUserSwipeLeft)
        j.put("isShortcutSwipeLeft", prefs.isShortcutSwipeLeft)
        j.put("shortcutIdSwipeLeft", prefs.shortcutIdSwipeLeft)
        j.put("appNameSwipeRight", prefs.appNameSwipeRight)
        j.put("appPackageSwipeRight", prefs.appPackageSwipeRight)
        j.put("appActivityClassNameSwipeRight", prefs.appActivityClassNameRight ?: "")
        j.put("appUserSwipeRight", prefs.appUserSwipeRight)
        j.put("isShortcutSwipeRight", prefs.isShortcutSwipeRight)
        j.put("shortcutIdSwipeRight", prefs.shortcutIdSwipeRight)

        // Clock / calendar / screen-time app overrides
        j.put("clockAppPackage", prefs.clockAppPackage)
        j.put("clockAppUser", prefs.clockAppUser)
        j.put("clockAppClassName", prefs.clockAppClassName ?: "")
        j.put("calendarAppPackage", prefs.calendarAppPackage)
        j.put("calendarAppUser", prefs.calendarAppUser)
        j.put("calendarAppClassName", prefs.calendarAppClassName ?: "")
        // Hidden apps
        val hiddenArr = org.json.JSONArray()
        prefs.hiddenApps.forEach { hiddenArr.put(it) }
        j.put("hiddenApps", hiddenArr)

        // App rename labels (stored as package -> label in SharedPreferences)
        val renamesObj = JSONObject()
        prefs.appRenameLabels().forEach { (pkg, label) -> renamesObj.put(pkg, label) }
        j.put("appRenameLabels", renamesObj)

        return j.toString(2)
    }

    /**
     * Applies a JSON config string (as produced by [export]) to [prefs].
     * @throws org.json.JSONException if the string is not a valid config.
     */
    fun import(context: Context, json: String, prefs: Prefs) {
        OlLogger.i("ConfigManager", "Starting import, JSON length: ${json.length}")
        android.util.Log.i("OlauncherConfig", "Import starting, JSON length: ${json.length}")
        val j = JSONObject(json)
        // We accept any version for now — just skip unknown keys

        prefs.appTheme = j.optInt("appTheme", prefs.appTheme)
        prefs.textSizeScale = j.optDouble("textSizeScale", prefs.textSizeScale.toDouble()).toFloat()
        prefs.boldFont = j.optBoolean("boldFont", prefs.boldFont)
        prefs.fontFamily = j.optString("fontFamily", prefs.fontFamily)
        prefs.clockFontFamily = j.optString("clockFontFamily", prefs.clockFontFamily)
        prefs.clockSizeScale = j.optDouble("clockSizeScale", prefs.clockSizeScale.toDouble()).toFloat()
        prefs.customFontPath = j.optString("customFontPath", prefs.customFontPath)
        prefs.customClockFontPath = j.optString("customClockFontPath", prefs.customClockFontPath)
        prefs.clockTopMargin = j.optInt("clockTopMargin", prefs.clockTopMargin)

            prefs.homeAppsNum = j.optInt("homeAppsNum", prefs.homeAppsNum)
            prefs.homeAlignment = j.optInt("homeAlignment", prefs.homeAlignment)
            prefs.homeBottomAlignment = j.optBoolean("homeBottomAlignment", prefs.homeBottomAlignment)
            prefs.appLabelAlignment = j.optInt("appLabelAlignment", prefs.appLabelAlignment)
            prefs.showStatusBar = j.optBoolean("showStatusBar", prefs.showStatusBar)
            prefs.dateTimeVisibility = j.optInt("dateTimeVisibility", prefs.dateTimeVisibility)
            prefs.autoShowKeyboard = j.optBoolean("autoShowKeyboard", prefs.autoShowKeyboard)

            prefs.appName1 = j.optString("appName1", prefs.appName1)
            prefs.appPackage1 = j.optString("appPackage1", prefs.appPackage1)
            prefs.appActivityClassName1 = j.optString("appActivityClassName1", prefs.appActivityClassName1 ?: "")
            prefs.appUser1 = j.optString("appUser1", prefs.appUser1)
            prefs.isShortcut1 = j.optBoolean("isShortcut1", prefs.isShortcut1)
            prefs.shortcutId1 = j.optString("shortcutId1", prefs.shortcutId1)
            OlLogger.i("ConfigManager", "Imported app1: ${prefs.appName1}")

            prefs.appName2 = j.optString("appName2", prefs.appName2)
            prefs.appPackage2 = j.optString("appPackage2", prefs.appPackage2)
            prefs.appActivityClassName2 = j.optString("appActivityClassName2", prefs.appActivityClassName2 ?: "")
            prefs.appUser2 = j.optString("appUser2", prefs.appUser2)
            prefs.isShortcut2 = j.optBoolean("isShortcut2", prefs.isShortcut2)
            prefs.shortcutId2 = j.optString("shortcutId2", prefs.shortcutId2)

            prefs.appName3 = j.optString("appName3", prefs.appName3)
            prefs.appPackage3 = j.optString("appPackage3", prefs.appPackage3)
            prefs.appActivityClassName3 = j.optString("appActivityClassName3", prefs.appActivityClassName3 ?: "")
            prefs.appUser3 = j.optString("appUser3", prefs.appUser3)
            prefs.isShortcut3 = j.optBoolean("isShortcut3", prefs.isShortcut3)
            prefs.shortcutId3 = j.optString("shortcutId3", prefs.shortcutId3)

            prefs.appName4 = j.optString("appName4", prefs.appName4)
            prefs.appPackage4 = j.optString("appPackage4", prefs.appPackage4)
            prefs.appActivityClassName4 = j.optString("appActivityClassName4", prefs.appActivityClassName4 ?: "")
            prefs.appUser4 = j.optString("appUser4", prefs.appUser4)
            prefs.isShortcut4 = j.optBoolean("isShortcut4", prefs.isShortcut4)
            prefs.shortcutId4 = j.optString("shortcutId4", prefs.shortcutId4)

            prefs.appName5 = j.optString("appName5", prefs.appName5)
            prefs.appPackage5 = j.optString("appPackage5", prefs.appPackage5)
            prefs.appActivityClassName5 = j.optString("appActivityClassName5", prefs.appActivityClassName5 ?: "")
            prefs.appUser5 = j.optString("appUser5", prefs.appUser5)
            prefs.isShortcut5 = j.optBoolean("isShortcut5", prefs.isShortcut5)
            prefs.shortcutId5 = j.optString("shortcutId5", prefs.shortcutId5)

            prefs.appName6 = j.optString("appName6", prefs.appName6)
            prefs.appPackage6 = j.optString("appPackage6", prefs.appPackage6)
            prefs.appActivityClassName6 = j.optString("appActivityClassName6", prefs.appActivityClassName6 ?: "")
            prefs.appUser6 = j.optString("appUser6", prefs.appUser6)
            prefs.isShortcut6 = j.optBoolean("isShortcut6", prefs.isShortcut6)
            prefs.shortcutId6 = j.optString("shortcutId6", prefs.shortcutId6)

            prefs.appName7 = j.optString("appName7", prefs.appName7)
            prefs.appPackage7 = j.optString("appPackage7", prefs.appPackage7)
            prefs.appActivityClassName7 = j.optString("appActivityClassName7", prefs.appActivityClassName7 ?: "")
            prefs.appUser7 = j.optString("appUser7", prefs.appUser7)
            prefs.isShortcut7 = j.optBoolean("isShortcut7", prefs.isShortcut7)
            prefs.shortcutId7 = j.optString("shortcutId7", prefs.shortcutId7)

            prefs.appName8 = j.optString("appName8", prefs.appName8)
            prefs.appPackage8 = j.optString("appPackage8", prefs.appPackage8)
            prefs.appActivityClassName8 = j.optString("appActivityClassName8", prefs.appActivityClassName8 ?: "")
            prefs.appUser8 = j.optString("appUser8", prefs.appUser8)
            prefs.isShortcut8 = j.optBoolean("isShortcut8", prefs.isShortcut8)
            prefs.shortcutId8 = j.optString("shortcutId8", prefs.shortcutId8)

            prefs.swipeLeftEnabled = j.optBoolean("swipeLeftEnabled", prefs.swipeLeftEnabled)
            prefs.swipeRightEnabled = j.optBoolean("swipeRightEnabled", prefs.swipeRightEnabled)
            prefs.appNameSwipeLeft = j.optString("appNameSwipeLeft", prefs.appNameSwipeLeft)
            prefs.appPackageSwipeLeft = j.optString("appPackageSwipeLeft", prefs.appPackageSwipeLeft)
            prefs.appActivityClassNameSwipeLeft = j.optString("appActivityClassNameSwipeLeft", prefs.appActivityClassNameSwipeLeft ?: "")
            prefs.appUserSwipeLeft = j.optString("appUserSwipeLeft", prefs.appUserSwipeLeft)
            prefs.isShortcutSwipeLeft = j.optBoolean("isShortcutSwipeLeft", prefs.isShortcutSwipeLeft)
            prefs.shortcutIdSwipeLeft = j.optString("shortcutIdSwipeLeft", prefs.shortcutIdSwipeLeft)
            prefs.appNameSwipeRight = j.optString("appNameSwipeRight", prefs.appNameSwipeRight)
            prefs.appPackageSwipeRight = j.optString("appPackageSwipeRight", prefs.appPackageSwipeRight)
            prefs.appActivityClassNameRight = j.optString("appActivityClassNameSwipeRight", prefs.appActivityClassNameRight ?: "")
            prefs.appUserSwipeRight = j.optString("appUserSwipeRight", prefs.appUserSwipeRight)
            prefs.isShortcutSwipeRight = j.optBoolean("isShortcutSwipeRight", prefs.isShortcutSwipeRight)
            prefs.shortcutIdSwipeRight = j.optString("shortcutIdSwipeRight", prefs.shortcutIdSwipeRight)

            prefs.clockAppPackage = j.optString("clockAppPackage", prefs.clockAppPackage)
            prefs.clockAppUser = j.optString("clockAppUser", prefs.clockAppUser)
            prefs.clockAppClassName = j.optString("clockAppClassName", prefs.clockAppClassName ?: "")
            prefs.calendarAppPackage = j.optString("calendarAppPackage", prefs.calendarAppPackage)
            prefs.calendarAppUser = j.optString("calendarAppUser", prefs.calendarAppUser)
            prefs.calendarAppClassName = j.optString("calendarAppClassName", prefs.calendarAppClassName ?: "")

            val hiddenArr = j.optJSONArray("hiddenApps")
            if (hiddenArr != null) {
                val set = mutableSetOf<String>()
                for (i in 0 until hiddenArr.length()) set.add(hiddenArr.getString(i))
                prefs.hiddenApps = set
            }

            val renamesObj = j.optJSONObject("appRenameLabels")
            renamesObj?.keys()?.forEach { pkg ->
                prefs.setAppRenameLabel(pkg, renamesObj.getString(pkg))
            }

        OlLogger.i("ConfigManager", "Import completed successfully")
        android.util.Log.i("OlauncherConfig", "Import completed: apps=${prefs.getAppName(1)}, theme=${prefs.appTheme}, homeAppsNum=${prefs.homeAppsNum}")
    }
}
