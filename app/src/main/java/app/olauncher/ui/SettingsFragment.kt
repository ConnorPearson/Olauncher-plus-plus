package app.olauncher.ui

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.Menu
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.bundleOf
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import app.olauncher.BuildConfig
import app.olauncher.MainActivity
import app.olauncher.MainViewModel
import app.olauncher.R
import app.olauncher.data.Constants
import app.olauncher.data.Prefs
import app.olauncher.databinding.DialogNotWorkingBinding
import app.olauncher.databinding.DialogTextSizeBinding
import app.olauncher.databinding.FragmentSettingsBinding
import app.olauncher.helper.ConfigManager
import app.olauncher.helper.OlLogger
import app.olauncher.helper.createDialog
import app.olauncher.helper.getColorFromAttr
import app.olauncher.helper.hideStatusBar
import app.olauncher.helper.isAccessServiceEnabled
import app.olauncher.helper.isDarkThemeOn
import app.olauncher.helper.isEinkDisplay
import app.olauncher.helper.isOlauncherDefault
import app.olauncher.helper.isTablet
import app.olauncher.helper.openAppInfo
import app.olauncher.helper.openUrl
import app.olauncher.helper.rateApp
import app.olauncher.helper.setPlainWallpaper
import app.olauncher.helper.shareApp
import app.olauncher.helper.OlDialog
import app.olauncher.helper.showPopupMenu
import app.olauncher.helper.showStatusBar
import app.olauncher.helper.showToast
import app.olauncher.listener.DeviceAdmin

class SettingsFragment : BaseFragment(), View.OnClickListener, View.OnLongClickListener {

    private lateinit var prefs: Prefs
    private lateinit var viewModel: MainViewModel
    private lateinit var deviceManager: DevicePolicyManager
    private lateinit var componentName: ComponentName

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private var dialog: OlDialog? = null

    // SAF pickers for the config export/import
    private val exportConfigLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        (activity as? MainActivity)?.documentPickerActive = false
        if (uri != null) exportConfigTo(uri)
    }

    private val importConfigLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        (activity as? MainActivity)?.documentPickerActive = false
        if (uri != null) importConfigFrom(uri)
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        prefs = Prefs(requireContext())
        viewModel = activity?.run {
            ViewModelProvider(this)[MainViewModel::class.java]
        } ?: throw Exception("Invalid Activity")
        viewModel.isOlauncherDefault()

        deviceManager = requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        componentName = ComponentName(requireContext(), DeviceAdmin::class.java)
        checkAdminPermission()

        binding.homeAppsNum.text = prefs.homeAppsNum.toString()
        populateKeyboardText()
        populateLockSettings()
        // Home button for recents feature disabled
        // populateHomeButtonRecents()
        populateAppThemeText()
        populateTextSize()
        populateBoldFont()
        populateFontFamily()
        populateClockFontFamily()
        populateClockSize()
        populateClockTopMargin()
        populateAlignment()
        populateStatusBar()
        populateDateTime()
        populateSwipeApps()
        populateActionHints()
        initClickListeners()
        initSwitchListeners()
        initObservers()
    }

    override fun onClick(view: View) {
        when (view.id) {
            R.id.olauncherHiddenApps -> showHiddenApps()
            R.id.appInfo -> openAppInfo(requireContext(), Process.myUserHandle(), BuildConfig.APPLICATION_ID)
            R.id.setLauncher -> viewModel.resetLauncherLiveData.call()
            R.id.toggleLock -> toggleLockMode()
            // Home button for recents feature disabled
            // R.id.homeButtonRecents -> toggleHomeButtonRecents()
            R.id.homeAppsNum -> showHomeAppsNumMenu(view)
            R.id.alignment -> showAlignmentMenu(view)
            R.id.dateTime -> showDateTimeMenu(view)
            R.id.appThemeText -> showAppThemeMenu(view, showSystem = false)
            R.id.textSizeValue -> showTextSizeDialog()
            R.id.fontFamilyValue -> showFontFamilyMenu(view)
            R.id.clockFontFamilyValue -> showClockFontFamilyMenu(view)
            R.id.clockSizeValue -> showClockSizeDialog()
            R.id.clockTopMarginValue -> showClockTopMarginDialog()

            R.id.swipeLeftApp -> showSwipeAppMenu(view, Constants.FLAG_SET_SWIPE_LEFT_APP)
            R.id.swipeRightApp -> showSwipeAppMenu(view, Constants.FLAG_SET_SWIPE_RIGHT_APP)

            R.id.aboutOlauncher -> {
                prefs.aboutClicked = true
                requireContext().openUrl(Constants.URL_ABOUT_OLAUNCHER)
            }

            R.id.exportConfig -> {
                (activity as? MainActivity)?.documentPickerActive = true
                exportConfigLauncher.launch("olauncher-config.json")
            }

            R.id.importConfig -> {
                (activity as? MainActivity)?.documentPickerActive = true
                importConfigLauncher.launch(
                    arrayOf("application/json", "text/plain", "application/octet-stream")
                )
            }

            R.id.share -> requireActivity().shareApp()
            R.id.rate -> {
                prefs.rateClicked = true
                requireActivity().rateApp()
            }

            R.id.github -> requireContext().openUrl(Constants.URL_OLAUNCHER_GITHUB)
            R.id.privacy -> requireContext().openUrl(Constants.URL_OLAUNCHER_PRIVACY)
        }
    }

    override fun onLongClick(view: View): Boolean {
        when (view.id) {
            R.id.alignment -> {
                prefs.appLabelAlignment = prefs.homeAlignment
                findNavController().navigate(R.id.action_settingsFragment_to_appListFragment)
                requireContext().showToast(getString(R.string.alignment_changed))
            }

            R.id.appThemeText -> showAppThemeMenu(view, showSystem = true)
            R.id.swipeLeftApp -> toggleSwipeLeft()
            R.id.swipeRightApp -> toggleSwipeRight()
            R.id.toggleLock -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Turning the service off needs no disclosure, turning it on does
                if (isAccessServiceEnabled(requireContext()))
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                else
                    showAccessibilityDialog()
            }
        }
        return true
    }

    private fun initClickListeners() {
        binding.olauncherHiddenApps.setOnClickListener(this)
        binding.appInfo.setOnClickListener(this)
        binding.setLauncher.setOnClickListener(this)
        binding.aboutOlauncher.setOnClickListener(this)
        binding.exportConfig.setOnClickListener(this)
        binding.importConfig.setOnClickListener(this)
        binding.toggleLock.setOnClickListener(this)
        // Home button for recents feature disabled
        // binding.homeButtonRecents.setOnClickListener(this)
        binding.homeAppsNum.setOnClickListener(this)
        binding.alignment.setOnClickListener(this)
        binding.dateTime.setOnClickListener(this)
        binding.swipeLeftApp.setOnClickListener(this)
        binding.swipeRightApp.setOnClickListener(this)
        binding.appThemeText.setOnClickListener(this)
        binding.textSizeValue.setOnClickListener(this)
        binding.fontFamilyValue.setOnClickListener(this)
        binding.clockFontFamilyValue.setOnClickListener(this)
        binding.clockSizeValue.setOnClickListener(this)
        binding.clockTopMarginValue.setOnClickListener(this)

        binding.share.setOnClickListener(this)
        binding.rate.setOnClickListener(this)
        binding.github.setOnClickListener(this)
        binding.privacy.setOnClickListener(this)

        binding.alignment.setOnLongClickListener(this)
        binding.appThemeText.setOnLongClickListener(this)
        binding.swipeLeftApp.setOnLongClickListener(this)
        binding.swipeRightApp.setOnLongClickListener(this)
        binding.toggleLock.setOnLongClickListener(this)
    }

    private fun initObservers() {
        if (prefs.firstSettingsOpen) {
            viewModel.showDialog.postValue(Constants.Dialog.ABOUT)
            prefs.firstSettingsOpen = false
        }
        viewModel.isOlauncherDefault.observe(viewLifecycleOwner) {
            if (it) {
                binding.setLauncher.text = getString(R.string.change_default_launcher)
                prefs.toShowHintCounter += 1
            }
        }
        viewModel.homeAppAlignment.observe(viewLifecycleOwner) {
            populateAlignment()
        }
        viewModel.updateSwipeApps.observe(viewLifecycleOwner) {
            populateSwipeApps()
        }
    }

    // Popup menus

    private fun showHomeAppsNumMenu(anchor: View) {
        anchor.showPopupMenu(
            configure = { menu ->
                for (num in 0..8) menu.add(Menu.NONE, num, num, num.toString())
            }
        ) { item -> updateHomeAppsNum(item.itemId) }
    }

    private fun showDateTimeMenu(anchor: View) {
        anchor.showPopupMenu(R.menu.date_time) { item ->
            when (item.itemId) {
                R.id.dateTimeOn -> toggleDateTime(Constants.DateTime.ON)
                R.id.dateTimeOff -> toggleDateTime(Constants.DateTime.OFF)
                R.id.dateOnly -> toggleDateTime(Constants.DateTime.DATE_ONLY)
            }
        }
    }

    private fun showAlignmentMenu(anchor: View) {
        anchor.showPopupMenu(
            R.menu.alignment,
            configure = { menu ->
                menu.findItem(R.id.alignmentBottom).setTitle(
                    if (prefs.homeBottomAlignment) R.string.bottom_on else R.string.bottom_off
                )
            }
        ) { item ->
            when (item.itemId) {
                R.id.alignmentLeft -> viewModel.updateHomeAlignment(Gravity.START)
                R.id.alignmentCenter -> viewModel.updateHomeAlignment(Gravity.CENTER)
                R.id.alignmentRight -> viewModel.updateHomeAlignment(Gravity.END)
                R.id.alignmentBottom -> updateHomeBottomAlignment()
            }
        }
    }

    // "System" stays hidden unless the row is long pressed
    private fun showAppThemeMenu(anchor: View, showSystem: Boolean) {
        anchor.showPopupMenu(
            R.menu.app_theme,
            configure = { menu -> menu.findItem(R.id.themeSystem).isVisible = showSystem }
        ) { item ->
            when (item.itemId) {
                R.id.themeLight -> updateTheme(AppCompatDelegate.MODE_NIGHT_NO)
                R.id.themeDark -> updateTheme(AppCompatDelegate.MODE_NIGHT_YES)
                R.id.themeSystem -> updateTheme(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
            }
        }
    }

    // Dialogs

    private fun showDialog(newDialog: OlDialog) {
        dialog?.dismiss()
        dialog = newDialog
        newDialog.showRespectingStatusBar()
    }

    private fun showTextSizeDialog() {
        var stepper: DialogTextSizeBinding? = null
        val dialog = requireContext().createDialog(R.string.text_size, R.string.okay) { container ->
            DialogTextSizeBinding.inflate(layoutInflater, container, false).also { stepper = it }.root
        }
        stepper?.apply {
            textSizeCurrent.text = formatScale(pendingOrCurrentTextSizeScale())
            textSizeMinus.setOnClickListener { adjustTextSizePreview(-0.1f, this) }
            textSizePlus.setOnClickListener { adjustTextSizePreview(0.1f, this) }
        }
        dialog.setOnDismissListener { applyTextSizeScale() }
        showDialog(dialog)
    }

    // Play policy: prominent disclosure and an explicit Accept before sending the user to
    // accessibility settings. Not now, the close icon, back or tapping outside never count as consent.
    private fun showAccessibilityDialog() {
        showDialog(
            requireContext().createDialog(
                title = R.string.accessibility_permission,
                action = R.string.accept,
                message = R.string.accessibility_disclosure,
                neutral = R.string.not_now,
                onAction = { openAccessibilityService() },
            ) { container ->
                DialogNotWorkingBinding.inflate(layoutInflater, container, false).root.apply {
                    setOnClickListener { requireContext().openUrl(Constants.URL_DOUBLE_TAP) }
                }
            }
        )
    }

    private fun toggleSwipeLeft() {
        prefs.swipeLeftEnabled = !prefs.swipeLeftEnabled
        if (prefs.swipeLeftEnabled) {
            binding.swipeLeftApp.setTextColor(requireContext().getColorFromAttr(R.attr.primaryColor))
            requireContext().showToast(getString(R.string.swipe_left_app_enabled))
        } else {
            binding.swipeLeftApp.setTextColor(requireContext().getColorFromAttr(R.attr.primaryColorTrans50))
            requireContext().showToast(getString(R.string.swipe_left_app_disabled))
        }
    }

    private fun toggleSwipeRight() {
        prefs.swipeRightEnabled = !prefs.swipeRightEnabled
        if (prefs.swipeRightEnabled) {
            binding.swipeRightApp.setTextColor(requireContext().getColorFromAttr(R.attr.primaryColor))
            requireContext().showToast(getString(R.string.swipe_right_app_enabled))
        } else {
            binding.swipeRightApp.setTextColor(requireContext().getColorFromAttr(R.attr.primaryColorTrans50))
            requireContext().showToast(getString(R.string.swipe_right_app_disabled))
        }
    }

    private fun populateStatusBar() {
        if (prefs.showStatusBar) requireActivity().window.showStatusBar()
        else requireActivity().window.hideStatusBar()
        binding.statusBar.isChecked = prefs.showStatusBar
    }

    private fun toggleDateTime(selected: Int) {
        prefs.dateTimeVisibility = selected
        populateDateTime()
        viewModel.toggleDateTime()
    }

    private fun populateDateTime() {
        binding.dateTime.text = getString(
            when (prefs.dateTimeVisibility) {
                Constants.DateTime.DATE_ONLY -> R.string.date
                Constants.DateTime.ON -> R.string.on
                else -> R.string.off
            }
        )
    }

    private fun showHiddenApps() {
        if (prefs.hiddenApps.isEmpty()) {
            requireContext().showToast(getString(R.string.no_hidden_apps))
            return
        }
        viewModel.getHiddenApps()
        findNavController().navigate(
            R.id.action_settingsFragment_to_appListFragment,
            bundleOf(Constants.Key.FLAG to Constants.FLAG_HIDDEN_APPS)
        )
    }

    private fun checkAdminPermission() {
        val isAdmin: Boolean = deviceManager.isAdminActive(componentName)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P)
            prefs.lockModeOn = isAdmin
    }

    private fun openAccessibilityService() {
        // prefs.lockModeOn = true
        populateLockSettings()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun toggleLockMode() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            if (!prefs.lockModeOn && !isAccessServiceEnabled(requireContext())) {
                showAccessibilityDialog()
                return
            }
            prefs.lockModeOn = !prefs.lockModeOn
        } else {
            val isAdmin: Boolean = deviceManager.isAdminActive(componentName)
            if (isAdmin) {
                removeActiveAdmin("Admin permission removed.")
                prefs.lockModeOn = false
            } else {
                val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, componentName)
                intent.putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    getString(R.string.admin_permission_message)
                )
                requireActivity().startActivityForResult(intent, Constants.REQUEST_CODE_ENABLE_ADMIN)
            }
        }
        populateLockSettings()
    }

    private fun removeActiveAdmin(toastMessage: String? = null) {
        try {
            deviceManager.removeActiveAdmin(componentName) // for backward compatibility
            requireContext().showToast(toastMessage)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateHomeAppsNum(num: Int) {
        binding.homeAppsNum.text = num.toString()
        prefs.homeAppsNum = num
        viewModel.refreshHome(true)
    }

    private var pendingTextSizeScale: Float = -1f

    private fun pendingOrCurrentTextSizeScale(): Float =
        if (pendingTextSizeScale > 0) pendingTextSizeScale else prefs.textSizeScale

    private fun formatScale(scale: Float): String = String.format("%.1f", scale)

    private fun adjustTextSizePreview(delta: Float, dialogBinding: DialogTextSizeBinding) {
        val maxScale = 2.0f
        val current = pendingOrCurrentTextSizeScale()
        val newScale = Math.round((current + delta) * 10f) / 10f
        val clamped = newScale.coerceIn(0.5f, maxScale)
        if (clamped == current) return
        pendingTextSizeScale = clamped
        val formatted = formatScale(clamped)
        binding.textSizeValue.text = formatted
        dialogBinding.textSizeCurrent.text = formatted
    }

    private fun applyTextSizeScale() {
        if (pendingTextSizeScale < 0 || prefs.textSizeScale == pendingTextSizeScale) {
            pendingTextSizeScale = -1f
            return
        }
        prefs.textSizeScale = pendingTextSizeScale
        pendingTextSizeScale = -1f
        val activity = activity ?: return
        if (activity.isChangingConfigurations.not())
            activity.recreate()
    }

    private fun initSwitchListeners() {
        // Programmatic setChecked while syncing state must not run these again
        binding.autoShowKeyboard.setOnCheckedChangeListener { _, checked ->
            if (checked == prefs.autoShowKeyboard) return@setOnCheckedChangeListener
            if (checked && !prefs.keyboardMessageShown) {
                viewModel.showDialog.postValue(Constants.Dialog.KEYBOARD)
                prefs.keyboardMessageShown = true
                binding.autoShowKeyboard.isChecked = false
                return@setOnCheckedChangeListener
            }
            prefs.autoShowKeyboard = checked
        }
        binding.statusBar.setOnCheckedChangeListener { _, checked ->
            if (checked == prefs.showStatusBar) return@setOnCheckedChangeListener
            prefs.showStatusBar = checked
            populateStatusBar()
        }
        binding.boldFont.setOnCheckedChangeListener { _, checked ->
            if (checked == prefs.boldFont) return@setOnCheckedChangeListener
            prefs.boldFont = checked
            requireActivity().recreate()
        }
    }

    private fun updateTheme(appTheme: Int) {
        if (AppCompatDelegate.getDefaultNightMode() == appTheme) return
        showThemeWallpaperDialog(appTheme)
    }

    private fun applyTheme(appTheme: Int) {
        prefs.appTheme = appTheme
        populateAppThemeText(appTheme)
        setAppTheme(appTheme)
    }

    // Daily wallpaper off: keep the user's own wallpaper, or switch to a plain one matching the theme.
    // Closing the dialog (X or back) cancels the theme change.
    private fun showThemeWallpaperDialog(appTheme: Int) {
        val dark = when (appTheme) {
            AppCompatDelegate.MODE_NIGHT_YES -> true
            AppCompatDelegate.MODE_NIGHT_NO -> false
            else -> Resources.getSystem().configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        val color = if (dark) android.R.color.black else android.R.color.white
        showDialog(
            requireContext().createDialog(
                title = R.string.wallpaper,
                action = if (dark) R.string.black else R.string.white,
                message = R.string.theme_wallpaper_message,
                neutral = R.string.keep_current,
                onNeutral = { applyTheme(appTheme) },
                onAction = {
                    setPlainWallpaper(requireContext(), color)
                    applyTheme(appTheme)
                },
            )
        )
    }

    private fun setAppTheme(theme: Int) {
        if (AppCompatDelegate.getDefaultNightMode() == theme) return
        requireActivity().recreate()
    }

    private fun populateAppThemeText(appTheme: Int = prefs.appTheme) {
        when (appTheme) {
            AppCompatDelegate.MODE_NIGHT_YES -> binding.appThemeText.text = getString(R.string.dark)
            AppCompatDelegate.MODE_NIGHT_NO -> binding.appThemeText.text = getString(R.string.light)
            else -> binding.appThemeText.text = getString(R.string.system_default)
        }
    }

    private fun populateTextSize() {
        binding.textSizeValue.text = formatScale(prefs.textSizeScale)
    }

    // Toggles are driven by the MaterialSwitch change listeners (initSwitchListeners)
    private fun populateBoldFont() {
        binding.boldFont.isChecked = prefs.boldFont
    }

    private fun showFontFamilyMenu(anchor: View) {
        anchor.showPopupMenu(
            configure = { menu ->
                menu.add(Menu.NONE, 0, 0, getString(R.string.font_system))
                menu.add(Menu.NONE, 1, 1, getString(R.string.font_sans_light))
                menu.add(Menu.NONE, 2, 2, getString(R.string.font_sans))
                menu.add(Menu.NONE, 3, 3, getString(R.string.font_serif))
                menu.add(Menu.NONE, 4, 4, getString(R.string.font_mono))
                menu.add(Menu.NONE, 5, 5, getString(R.string.font_condensed))
                menu.add(Menu.NONE, 6, 6, getString(R.string.font_ndot))
                menu.add(Menu.NONE, 99, 99, "Browse system fonts...")
            }
        ) { item ->
            if (item.itemId == 99) {
                showSystemFontPicker(false)
                return@showPopupMenu
            }
            val key = when (item.itemId) {
                0 -> Constants.FontFamily.SYSTEM
                1 -> Constants.FontFamily.SANS_LIGHT
                2 -> Constants.FontFamily.SANS
                3 -> Constants.FontFamily.SERIF
                4 -> Constants.FontFamily.MONO
                5 -> Constants.FontFamily.CONDENSED
                6 -> Constants.FontFamily.NDOT
                else -> Constants.FontFamily.SANS_LIGHT
            }
            prefs.fontFamily = key
            prefs.customFontPath = ""
            populateFontFamily()
            requireActivity().recreate()
        }
    }

    private fun populateFontFamily() {
        if (prefs.customFontPath.isNotEmpty()) {
            binding.fontFamilyValue.text = prefs.customFontPath.substringAfterLast("/")
        } else {
            binding.fontFamilyValue.text = fontKeyToLabel(prefs.fontFamily)
        }
    }

    private fun showClockFontFamilyMenu(anchor: View) {
        anchor.showPopupMenu(
            configure = { menu ->
                menu.add(Menu.NONE, 0, 0, getString(R.string.font_system))
                menu.add(Menu.NONE, 1, 1, getString(R.string.font_sans_light))
                menu.add(Menu.NONE, 2, 2, getString(R.string.font_sans))
                menu.add(Menu.NONE, 3, 3, getString(R.string.font_serif))
                menu.add(Menu.NONE, 4, 4, getString(R.string.font_mono))
                menu.add(Menu.NONE, 5, 5, getString(R.string.font_condensed))
                menu.add(Menu.NONE, 6, 6, getString(R.string.font_ndot))
                menu.add(Menu.NONE, 99, 99, "Browse system fonts...")
            }
        ) { item ->
            if (item.itemId == 99) {
                showSystemFontPicker(true)
                return@showPopupMenu
            }
            val key = when (item.itemId) {
                0 -> Constants.FontFamily.SYSTEM
                1 -> Constants.FontFamily.SANS_LIGHT
                2 -> Constants.FontFamily.SANS
                3 -> Constants.FontFamily.SERIF
                4 -> Constants.FontFamily.MONO
                5 -> Constants.FontFamily.CONDENSED
                6 -> Constants.FontFamily.NDOT
                else -> Constants.FontFamily.SANS_LIGHT
            }
            prefs.clockFontFamily = key
            prefs.customClockFontPath = ""
            populateClockFontFamily()
        }
    }

    private fun populateClockFontFamily() {
        if (prefs.customClockFontPath.isNotEmpty()) {
            binding.clockFontFamilyValue.text = prefs.customClockFontPath.substringAfterLast("/")
        } else {
            binding.clockFontFamilyValue.text = fontKeyToLabel(prefs.clockFontFamily)
        }
    }

    private fun showSystemFontPicker(isForClock: Boolean) {
        val fontDir = java.io.File("/system/fonts")
        val fonts = fontDir.listFiles { file -> 
            file.extension.lowercase() in listOf("ttf", "otf")
        }?.sortedBy { it.name } ?: emptyList()

        if (fonts.isEmpty()) {
            requireContext().showToast("No system fonts found")
            return
        }

        val fontNames = fonts.map { it.name }.toTypedArray()
        
        android.app.AlertDialog.Builder(requireContext())
            .setTitle("Select System Font")
            .setItems(fontNames) { _, which ->
                val selectedFont = fonts[which]
                if (isForClock) {
                    prefs.customClockFontPath = selectedFont.absolutePath
                    prefs.clockFontFamily = "system"
                    populateClockFontFamily()
                } else {
                    prefs.customFontPath = selectedFont.absolutePath
                    prefs.fontFamily = "system"
                    populateFontFamily()
                }
                requireActivity().recreate()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showClockSizeDialog() {
        var pendingScale = -1f
        var stepper: DialogTextSizeBinding? = null
        val dialog = requireContext().createDialog(R.string.clock_size, R.string.okay) { container ->
            DialogTextSizeBinding.inflate(layoutInflater, container, false).also { stepper = it }.root
        }
        stepper?.apply {
            textSizeCurrent.text = formatScale(prefs.clockSizeScale)
            textSizeMinus.setOnClickListener {
                val cur = if (pendingScale > 0) pendingScale else prefs.clockSizeScale
                val new = (Math.round((cur - 0.1f) * 10f) / 10f).coerceIn(0.5f, 3.0f)
                if (new != cur) { pendingScale = new; textSizeCurrent.text = formatScale(new); binding.clockSizeValue.text = formatScale(new) }
            }
            textSizePlus.setOnClickListener {
                val cur = if (pendingScale > 0) pendingScale else prefs.clockSizeScale
                val new = (Math.round((cur + 0.1f) * 10f) / 10f).coerceIn(0.5f, 3.0f)
                if (new != cur) { pendingScale = new; textSizeCurrent.text = formatScale(new); binding.clockSizeValue.text = formatScale(new) }
            }
        }
        dialog.setOnDismissListener {
            if (pendingScale > 0 && pendingScale != prefs.clockSizeScale) {
                prefs.clockSizeScale = pendingScale
                populateClockSize()
            }
        }
        showDialog(dialog)
    }

    private fun populateClockSize() {
        binding.clockSizeValue.text = formatScale(prefs.clockSizeScale)
    }

    private fun showClockTopMarginDialog() {
        var pendingMargin = -1
        var stepper: DialogTextSizeBinding? = null
        val dialog = requireContext().createDialog(R.string.clock_top_margin, R.string.okay) { container ->
            DialogTextSizeBinding.inflate(layoutInflater, container, false).also { stepper = it }.root
        }
        stepper?.apply {
            textSizeCurrent.text = prefs.clockTopMargin.toString()
            textSizeMinus.setOnClickListener {
                val cur = if (pendingMargin >= 0) pendingMargin else prefs.clockTopMargin
                val new = (cur - 10).coerceIn(0, 500)
                if (new != cur) { 
                    pendingMargin = new
                    textSizeCurrent.text = new.toString()
                    binding.clockTopMarginValue.text = new.toString()
                }
            }
            textSizePlus.setOnClickListener {
                val cur = if (pendingMargin >= 0) pendingMargin else prefs.clockTopMargin
                val new = (cur + 10).coerceIn(0, 500)
                if (new != cur) { 
                    pendingMargin = new
                    textSizeCurrent.text = new.toString()
                    binding.clockTopMarginValue.text = new.toString()
                }
            }
        }
        dialog.setOnDismissListener {
            if (pendingMargin >= 0 && pendingMargin != prefs.clockTopMargin) {
                prefs.clockTopMargin = pendingMargin
                populateClockTopMargin()
            }
        }
        showDialog(dialog)
    }

    private fun populateClockTopMargin() {
        binding.clockTopMarginValue.text = prefs.clockTopMargin.toString()
    }

    private fun fontKeyToLabel(key: String): String = getString(
        when (key) {
            Constants.FontFamily.SYSTEM -> R.string.font_system
            Constants.FontFamily.SANS_LIGHT -> R.string.font_sans_light
            Constants.FontFamily.SANS -> R.string.font_sans
            Constants.FontFamily.SERIF -> R.string.font_serif
            Constants.FontFamily.MONO -> R.string.font_mono
            Constants.FontFamily.CONDENSED -> R.string.font_condensed
            Constants.FontFamily.NDOT -> R.string.font_ndot
            else -> R.string.font_sans_light
        }
    )

    private fun populateKeyboardText() {
        binding.autoShowKeyboard.isChecked = prefs.autoShowKeyboard
    }

    private fun updateHomeBottomAlignment() {
        if (viewModel.isOlauncherDefault.value != true) {
            requireContext().showToast(getString(R.string.please_set_olauncher_as_default_first), Toast.LENGTH_LONG)
            return
        }
        prefs.homeBottomAlignment = !prefs.homeBottomAlignment
        populateAlignment()
        viewModel.updateHomeAlignment(prefs.homeAlignment)
    }

    private fun populateAlignment() {
        when (prefs.homeAlignment) {
            Gravity.START -> binding.alignment.text = getString(R.string.left)
            Gravity.CENTER -> binding.alignment.text = getString(R.string.center)
            Gravity.END -> binding.alignment.text = getString(R.string.right)
        }
    }

    // Home button for recents feature disabled
    // private fun toggleHomeButtonRecents() {
    //     if (!prefs.homeButtonShowRecents && !isAccessServiceEnabled(requireContext())) {
    //         showAccessibilityDialog()
    //         return
    //     }
    //     prefs.homeButtonShowRecents = !prefs.homeButtonShowRecents
    //     populateHomeButtonRecents()
    // }

    // private fun populateHomeButtonRecents() {
    //     binding.homeButtonRecents.text = getString(
    //         if (prefs.homeButtonShowRecents && isAccessServiceEnabled(requireContext())) R.string.on
    //         else R.string.off
    //     )
    // }

    private fun populateLockSettings() {
        val lockOn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            prefs.lockModeOn && isAccessServiceEnabled(requireContext())
        else prefs.lockModeOn
        binding.lockSwitch.isChecked = lockOn
    }

    private fun populateSwipeApps() {
        binding.swipeLeftApp.text = prefs.appNameSwipeLeft.ifEmpty { getString(R.string.none) }
        binding.swipeRightApp.text = prefs.appNameSwipeRight.ifEmpty { getString(R.string.none) }
        if (!prefs.swipeLeftEnabled)
            binding.swipeLeftApp.setTextColor(requireContext().getColorFromAttr(R.attr.primaryColorTrans50))
        if (!prefs.swipeRightEnabled)
            binding.swipeRightApp.setTextColor(requireContext().getColorFromAttr(R.attr.primaryColorTrans50))
    }

    private fun showSwipeAppMenu(anchor: View, flag: Int) {
        val isLeft = flag == Constants.FLAG_SET_SWIPE_LEFT_APP
        val enabled = if (isLeft) prefs.swipeLeftEnabled else prefs.swipeRightEnabled
        if (!enabled) {
            requireContext().showToast(getString(R.string.long_press_to_enable))
            return
        }
        anchor.showPopupMenu(
            configure = { menu ->
                menu.add(Menu.NONE, 0, 0, getString(R.string.none))
                menu.add(Menu.NONE, 1, 1, getString(R.string.choose_app))
            }
        ) { item ->
            when (item.itemId) {
                0 -> {
                    if (isLeft) {
                        prefs.appNameSwipeLeft = ""
                        prefs.appPackageSwipeLeft = ""
                        prefs.appActivityClassNameSwipeLeft = ""
                        prefs.appUserSwipeLeft = ""
                    } else {
                        prefs.appNameSwipeRight = ""
                        prefs.appPackageSwipeRight = ""
                        prefs.appActivityClassNameRight = ""
                        prefs.appUserSwipeRight = ""
                    }
                    populateSwipeApps()
                }
                1 -> showAppListIfEnabled(flag)
            }
        }
    }

    private fun showAppListIfEnabled(flag: Int) {
        if ((flag == Constants.FLAG_SET_SWIPE_LEFT_APP) and !prefs.swipeLeftEnabled) {
            requireContext().showToast(getString(R.string.long_press_to_enable))
            return
        }
        if ((flag == Constants.FLAG_SET_SWIPE_RIGHT_APP) and !prefs.swipeRightEnabled) {
            requireContext().showToast(getString(R.string.long_press_to_enable))
            return
        }
        viewModel.getAppList(true)
        findNavController().navigate(
            R.id.action_settingsFragment_to_appListFragment,
            bundleOf(Constants.Key.FLAG to flag)
        )
    }

    private fun populateActionHints() {
        if (prefs.aboutClicked.not())
            binding.aboutOlauncher.setCompoundDrawablesWithIntrinsicBounds(0, 0, R.drawable.ic_info, 0)
        if (viewModel.isOlauncherDefault.value != true) return
        if (prefs.rateClicked.not() && prefs.toShowHintCounter > Constants.HINT_RATE_US && prefs.toShowHintCounter < Constants.HINT_RATE_US + 100)
            binding.rate.setCompoundDrawablesWithIntrinsicBounds(0, android.R.drawable.arrow_down_float, 0, 0)
    }

    override fun onDestroyView() {
        // Dismissing the text size dialog applies any pending scale via its dismiss listener
        dialog?.dismiss()
        dialog = null
        applyTextSizeScale()
        super.onDestroyView()
        _binding = null
    }

    override fun onDestroy() {
        viewModel.checkForMessages.call()
        super.onDestroy()
    }

    private fun exportConfigTo(uri: android.net.Uri) {
        try {
            val json = ConfigManager.export(prefs)
            android.util.Log.d("OlauncherConfig", "Exporting ${json.length} chars to $uri")
            requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray())
            } ?: throw IllegalStateException("Could not open output stream")
            requireContext().showToast(getString(R.string.config_exported))
            OlLogger.i("SettingsFragment", "Config exported (${json.length} chars)")
        } catch (e: Exception) {
            android.util.Log.e("OlauncherConfig", "Export failed", e)
            OlLogger.e("SettingsFragment", "Config export failed", e)
            requireContext().showToast(getString(R.string.config_export_failed))
        }
    }

    private fun importConfigFrom(uri: android.net.Uri) {
        try {
            val json = requireContext().contentResolver.openInputStream(uri)?.use {
                it.readBytes().decodeToString()
            } ?: throw IllegalStateException("Could not open input stream")
            android.util.Log.d("OlauncherConfig", "Importing ${json.length} chars from $uri")

            ConfigManager.import(requireContext(), json, prefs)
            android.util.Log.d("OlauncherConfig", "Import applied")
            requireContext().showToast(getString(R.string.config_imported))

            // Theme, fonts, alignment and home apps are all read from prefs on
            // create; recreating the activity re-applies everything at once.
            requireActivity().recreate()
        } catch (e: Exception) {
            android.util.Log.e("OlauncherConfig", "Import failed", e)
            OlLogger.e("SettingsFragment", "Config import failed", e)
            requireContext().showToast(getString(R.string.config_import_failed))
        }
    }
}
