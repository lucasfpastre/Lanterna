package br.com.lfpdev.lanterna

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.ImageViewCompat
import br.com.lfpdev.lanterna.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraManager: CameraManager
    private var flashCameraId: String? = null

    private val prefs by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val autoOffHandler = Handler(Looper.getMainLooper())
    private val autoOffRunnable = Runnable {
        if (FlashlightController.isFlashOn) {
            FlashlightController.setTorchState(this, false)
            updateUi(false)
        }
    }

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == flashCameraId) {
                FlashlightController.syncStateFromSystem(this@MainActivity, enabled)
                syncAutoOffTimer(enabled)
                updateUi(enabled)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.main) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        flashCameraId = FlashlightController.findFlashCameraId(cameraManager)

        setupOptions()
        setListeners()

        if (savedInstanceState == null && prefs.getBoolean(KEY_AUTO_ON, false) && !FlashlightController.isFlashOn) {
            FlashlightController.setTorchState(this, true)
        }

        val isOn = FlashlightController.isFlashOn
        syncAutoOffTimer(isOn)
        updateUi(isOn)
    }

    override fun onStart() {
        super.onStart()
        cameraManager.registerTorchCallback(torchCallback, autoOffHandler)
    }

    override fun onStop() {
        cameraManager.unregisterTorchCallback(torchCallback)
        super.onStop()
    }

    override fun onDestroy() {
        autoOffHandler.removeCallbacks(autoOffRunnable)
        super.onDestroy()
    }

    private fun setupOptions() {
        binding.swAutoOn.isChecked = prefs.getBoolean(KEY_AUTO_ON, false)
        binding.swAutoOff.isChecked = prefs.getBoolean(KEY_AUTO_OFF, true)

        binding.swAutoOn.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_AUTO_ON, isChecked).apply()
        }

        binding.swAutoOff.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean(KEY_AUTO_OFF, isChecked).apply()
            syncAutoOffTimer(FlashlightController.isFlashOn)
            updateUi(FlashlightController.isFlashOn)
        }
    }

    private fun setListeners() {
        binding.cvFlashlight.setOnClickListener { view ->
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
            val isOn = FlashlightController.toggle(this)
            syncAutoOffTimer(isOn)
            updateUi(isOn)
        }
        binding.btSource.setOnClickListener {
            val url = "https://github.com/lucasfpastre/Lanterna.git"
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            startActivity(intent)
        }
    }

    private fun syncAutoOffTimer(isOn: Boolean) {
        autoOffHandler.removeCallbacks(autoOffRunnable)
        if (isOn && prefs.getBoolean(KEY_AUTO_OFF, true)) {
            autoOffHandler.postDelayed(autoOffRunnable, AUTO_OFF_DELAY_MS)
        }
    }

    private fun updateUi(isOn: Boolean) {
        if (flashCameraId == null) {
            binding.tvStatus.setText(R.string.status_no_flash)
            binding.tvStatus.setTextColor(ContextCompat.getColor(this, R.color.text_muted))
            binding.tvAutoOffHint.visibility = View.GONE
            binding.cvFlashlight.isEnabled = false
            binding.cvFlashlight.alpha = 0.5f
            binding.root.keepScreenOn = false
            return
        }

        binding.cvFlashlight.isEnabled = true
        binding.cvFlashlight.alpha = 1f
        binding.root.keepScreenOn = isOn

        val statusTextRes = if (isOn) R.string.status_on else R.string.status_off
        val statusColorRes = if (isOn) R.color.status_on else R.color.text_muted
        binding.tvStatus.setText(statusTextRes)
        binding.tvStatus.setTextColor(ContextCompat.getColor(this, statusColorRes))

        val showAutoOffHint = isOn && prefs.getBoolean(KEY_AUTO_OFF, true)
        binding.tvAutoOffHint.visibility = if (showAutoOffHint) View.VISIBLE else View.GONE

        val cardBgColor = ContextCompat.getColor(this, if (isOn) R.color.bg_card_on else R.color.bg_card_off)
        val cardStrokeColor = ContextCompat.getColor(this, if (isOn) R.color.stroke_card_on else R.color.stroke_card_off)
        val contentColor = ContextCompat.getColor(this, if (isOn) R.color.text_on_amber else R.color.text_on_dark)

        binding.cvFlashlight.setCardBackgroundColor(cardBgColor)
        binding.cvFlashlight.strokeColor = cardStrokeColor
        binding.cvFlashlight.contentDescription = getString(if (isOn) R.string.cd_turn_off else R.string.cd_turn_on)

        val iconRes = if (isOn) R.drawable.ic_flashlight_off else R.drawable.ic_flashlight_on
        binding.ivFlashlight.setImageResource(iconRes)
        ImageViewCompat.setImageTintList(binding.ivFlashlight, ColorStateList.valueOf(contentColor))

        binding.tvFlashlightAction.setText(if (isOn) R.string.action_turn_off else R.string.action_turn_on)
        binding.tvFlashlightAction.setTextColor(contentColor)
    }

    companion object {
        private const val PREFS_NAME = "lanterna_prefs"
        private const val KEY_AUTO_ON = "auto_turn_on"
        private const val KEY_AUTO_OFF = "auto_turn_off"
        private const val AUTO_OFF_DELAY_MS = 10 * 60 * 1000L
    }
}
