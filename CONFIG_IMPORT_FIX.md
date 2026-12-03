# Config Import/Export Fix

## Issue
Settings import/export was not including the new gesture-related preferences.

## Changes Made

### ConfigManager.kt
Added the following preferences to both export and import functions:

#### System-Wide Gestures
- `systemGestures` - Master toggle for system-wide gesture navigation
- `gestureSwipeUp` - Enable/disable swipe up for home
- `gestureSwipeUpHold` - Enable/disable swipe up & hold for recents
- `gestureSwipeSide` - Enable/disable sideways swipe for back
- `gestureSwipeDown` - Enable/disable swipe down for notifications
- `lockModeOn` - Double tap to lock screen feature

## Testing

### Export Test
1. Configure gesture settings in the app
2. Go to Settings → Backup & Restore → Export config
3. Share/save the config file
4. Verify JSON contains all gesture settings

### Import Test
1. Have a config file with gesture settings
2. Go to Settings → Backup & Restore → Import config
3. Select the config file
4. Verify all gesture settings are restored correctly
5. Check that the app recreates after import

## Build Status
✅ **BUILD SUCCESSFUL**

## Installation Status
✅ **Successfully installed on device P11287001755 (A063)**

## What's Included in Backup Now

### Appearance
- Theme mode, text size, bold font
- Font families (main and clock)
- Clock size scale

### Home Screen
- Number of home apps
- Layout alignment settings
- Status bar, date/time visibility
- Auto keyboard, daily wallpaper

### Apps & Shortcuts
- Home screen apps 1-8 (name, package, activity, user, shortcut info)
- Swipe left/right apps (with all details)
- Clock, calendar, screen time app overrides

### Gestures
- **NEW:** System-wide gestures (all 5 settings)
- **NEW:** Lock mode (double tap to lock)
- Swipe left/right enabled states

### Other
- Hidden apps list
- App rename labels

## Notes
- The import function uses `optBoolean()` and `optString()` which means old configs without gesture settings will still work
- Defaults are used if keys are missing in the JSON
- After import, the activity is recreated to apply all changes
