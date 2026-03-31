package com.example.ngdngnhthngminh.ui.settings

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.databinding.FragmentSettingsBinding
import com.example.ngdngnhthngminh.data.AuthRepository
import com.example.ngdngnhthngminh.service.GeminiService
import com.example.ngdngnhthngminh.ui.auth.ChangePasswordActivity
import com.example.ngdngnhthngminh.ui.auth.LoginActivity
import com.example.ngdngnhthngminh.utils.LocaleHelper
import kotlin.math.roundToInt

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var authRepository: AuthRepository
    private lateinit var sharedPreferences: SharedPreferences
    
    private val avatarDrawables = listOf(
        R.drawable.avatar_1,
        R.drawable.avatar_2,
        R.drawable.avatar_3,
        R.drawable.avatar_4,
        R.drawable.avatar_5,
        R.drawable.avatar_6,
        R.drawable.avatar_7,
        R.drawable.avatar_8,
        R.drawable.avatar_9,
        R.drawable.avatar_10,
        R.drawable.avatar_11,
        R.drawable.avatar_12,
        R.drawable.avatar_13,
        R.drawable.avatar_14,
        R.drawable.avatar_15,
        R.drawable.avatar_16
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        settingsViewModel = ViewModelProvider(this).get(SettingsViewModel::class.java)
        authRepository = AuthRepository.getInstance(requireContext())
        sharedPreferences = requireContext().getSharedPreferences("app_settings", Context.MODE_PRIVATE)

        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupUserProfile()
        setupDarkModeSwitch()
        setupFontSizeSlider()
        setupVoiceAssistant()
        setupGeminiApiKey()
        setupClickListeners()
    }

    private fun setupUserProfile() {
        // Lấy thông tin user hiện tại
        authRepository.currentUser.observe(viewLifecycleOwner) { user ->
            if (user != null) {
                // Lấy tên đã lưu hoặc dùng tên mặc định
                val savedName = sharedPreferences.getString("user_display_name", user.name) ?: user.name
                binding.textUserName.text = savedName
                binding.textUserEmail.text = user.email
                
                // Lấy avatar đã lưu
                val savedAvatarIndex = sharedPreferences.getInt("user_avatar_index", 0)
                if (savedAvatarIndex in avatarDrawables.indices) {
                    binding.imageAvatar.setImageResource(avatarDrawables[savedAvatarIndex])
                }
            }
        }
        
        // Hiển thị ngôn ngữ hiện tại
        updateLanguageDisplay()
    }
    
    private fun updateLanguageDisplay() {
        val language = LocaleHelper.getLocale(requireContext())
        val languageText = when (language) {
            "en" -> "English"
            "vi" -> "Tiếng Việt"
            else -> "Tiếng Việt"
        }
        binding.textCurrentLanguage.text = languageText
    }

    private fun setupDarkModeSwitch() {
        // Lấy trạng thái dark mode hiện tại
        val isDarkMode = sharedPreferences.getBoolean("dark_mode", false)
        binding.switchDarkMode.isChecked = isDarkMode
        
        // Xử lý khi thay đổi dark mode
        binding.switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
            // Lưu trạng thái
            sharedPreferences.edit().putBoolean("dark_mode", isChecked).apply()
            
            // Áp dụng theme
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
            
            Toast.makeText(requireContext(), 
                if (isChecked) "Đã bật chế độ tối" else "Đã tắt chế độ tối", 
                Toast.LENGTH_SHORT).show()
        }
    }

    private fun setupClickListeners() {
        // Edit Profile (Thay đổi tên)
        binding.buttonEditProfile.setOnClickListener {
            showEditNameDialog()
        }
        
        // Change Avatar
        binding.buttonChangeAvatar.setOnClickListener {
            showAvatarSelectionDialog()
        }
        
        // Font size is now controlled by slider directly, no button needed
        
        // Change Language
        binding.layoutLanguage.setOnClickListener {
            showLanguageDialog()
        }
        
        // Change Password
        binding.layoutChangePassword.setOnClickListener {
            startActivity(Intent(requireContext(), ChangePasswordActivity::class.java))
        }
        
        // Logout
        binding.layoutLogout.setOnClickListener {
            showLogoutConfirmDialog()
        }
    }

    private fun showEditNameDialog() {
        val currentName = binding.textUserName.text.toString()
        
        val editText = EditText(requireContext()).apply {
            setText(currentName)
            hint = "Nhập tên mới"
            setPadding(50, 30, 50, 30)
        }
        
        AlertDialog.Builder(requireContext())
            .setTitle("Thay đổi tên hiển thị")
            .setView(editText)
            .setPositiveButton("Lưu") { _, _ ->
                val newName = editText.text.toString().trim()
                if (newName.isNotEmpty()) {
                    // Lưu tên mới
                    sharedPreferences.edit().putString("user_display_name", newName).apply()
                    binding.textUserName.text = newName
                    Toast.makeText(requireContext(), "Đã cập nhật tên", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(requireContext(), "Tên không được để trống", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showAvatarSelectionDialog() {
        val avatarNames = avatarDrawables.mapIndexed { index, _ -> "Avatar ${index + 1}" }.toTypedArray()
        val currentAvatarIndex = sharedPreferences.getInt("user_avatar_index", 0)
        
        AlertDialog.Builder(requireContext())
            .setTitle("Chọn ảnh đại diện")
            .setSingleChoiceItems(avatarNames, currentAvatarIndex) { dialog, which ->
                // Lưu avatar mới
                sharedPreferences.edit().putInt("user_avatar_index", which).apply()
                binding.imageAvatar.setImageResource(avatarDrawables[which])
                Toast.makeText(requireContext(), "Đã thay đổi ảnh đại diện", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showLanguageDialog() {
        val languages = arrayOf("Tiếng Việt", "English")
        val languageCodes = arrayOf("vi", "en")
        
        val currentLanguage = LocaleHelper.getLocale(requireContext())
        val currentIndex = languageCodes.indexOfFirst { it == currentLanguage }.takeIf { it >= 0 } ?: 0
        
        AlertDialog.Builder(requireContext())
            .setTitle("Chọn ngôn ngữ")
            .setSingleChoiceItems(languages, currentIndex) { dialog, which ->
                val selectedLanguage = languageCodes[which]
                
                // Lưu ngôn ngữ mới
                LocaleHelper.setLocale(requireContext(), selectedLanguage)
                
                // Restart toàn bộ app để áp dụng ngôn ngữ cho tất cả màn hình
                val intent = requireActivity().intent
                requireActivity().finish()
                startActivity(intent)
                
                Toast.makeText(requireContext(), "Đã đổi ngôn ngữ thành ${languages[which]}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
    
    private fun showLogoutConfirmDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle("Đăng xuất")
            .setMessage("Bạn có chắc chắn muốn đăng xuất?")
            .setPositiveButton("Đăng xuất") { _, _ ->
                performLogout()
            }
            .setNegativeButton("Hủy", null)
            .setIcon(android.R.drawable.ic_dialog_alert)
            .show()
    }

    private fun setupFontSizeSlider() {
        val currentScale = sharedPreferences.getFloat("font_size_scale", 1.0f)
        binding.sliderFontSize.value = currentScale
        
        // Set step size programmatically (Material Slider doesn't support stepSize in XML)
        binding.sliderFontSize.stepSize = 0.05f
        
        binding.sliderFontSize.addOnChangeListener { _, value, _ ->
            // Round to nearest step
            val roundedValue = (value / 0.05f).roundToInt() * 0.05f
            sharedPreferences.edit().putFloat("font_size_scale", roundedValue).apply()
            binding.sliderFontSize.value = roundedValue
        }
    }
    
    private fun setupVoiceAssistant() {
        val isEnabled = sharedPreferences.getBoolean("voice_assistant_enabled", false)
        val volume = sharedPreferences.getInt("voice_assistant_volume", 50)
        
        binding.switchVoiceAssistant.isChecked = isEnabled
        binding.sliderVoiceVolume.value = volume.toFloat()
        
        // Set step size programmatically
        binding.sliderVoiceVolume.stepSize = 1f
        
        binding.switchVoiceAssistant.setOnCheckedChangeListener { _, isChecked ->
            sharedPreferences.edit().putBoolean("voice_assistant_enabled", isChecked).apply()
            Toast.makeText(requireContext(), 
                if (isChecked) "Đã bật trợ lý giọng nói" else "Đã tắt trợ lý giọng nói", 
                Toast.LENGTH_SHORT).show()
        }
        
        binding.sliderVoiceVolume.addOnChangeListener { _, value, _ ->
            sharedPreferences.edit().putInt("voice_assistant_volume", value.toInt()).apply()
        }
    }
    
    private fun setupGeminiApiKey() {
        val geminiService = GeminiService(requireContext())
        val savedKey = geminiService.getSavedApiKey()
        
        if (savedKey != null && savedKey.isNotEmpty() && savedKey != "YOUR_GEMINI_API_KEY_HERE") {
            binding.textGeminiApiKeyStatus.text = "Đã cấu hình"
            binding.textGeminiApiKeyStatus.setTextColor(requireContext().getColor(R.color.primary_green))
        } else {
            binding.textGeminiApiKeyStatus.text = "Chưa cấu hình"
            binding.textGeminiApiKeyStatus.setTextColor(requireContext().getColor(R.color.text_secondary))
        }
        
        binding.layoutGeminiApiKey.setOnClickListener {
            showGeminiApiKeyDialog(geminiService)
        }
    }
    
    private fun showGeminiApiKeyDialog(geminiService: GeminiService) {
        val input = EditText(requireContext())
        input.hint = "Nhập Gemini API Key"
        input.inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        val savedKey = geminiService.getSavedApiKey()
        if (savedKey != null && savedKey.isNotEmpty() && savedKey != "YOUR_GEMINI_API_KEY_HERE") {
            input.setText(savedKey)
        }
        
        AlertDialog.Builder(requireContext())
            .setTitle("Cấu hình Gemini API Key")
            .setMessage("Nhập API key của bạn từ https://aistudio.google.com/app/apikey\n\n" +
                    "API key sẽ được lưu an toàn trên thiết bị của bạn.")
            .setView(input)
            .setPositiveButton("Lưu") { _, _ ->
                val apiKey = input.text.toString().trim()
                if (apiKey.isNotEmpty()) {
                    geminiService.saveApiKey(apiKey)
                    binding.textGeminiApiKeyStatus.text = "Đã cấu hình"
                    binding.textGeminiApiKeyStatus.setTextColor(requireContext().getColor(R.color.primary_green))
                    Toast.makeText(requireContext(), "Đã lưu API key thành công!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(requireContext(), "API key không được để trống", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Hủy", null)
            .setNeutralButton("Xóa") { _, _ ->
                geminiService.saveApiKey("")
                binding.textGeminiApiKeyStatus.text = "Chưa cấu hình"
                binding.textGeminiApiKeyStatus.setTextColor(requireContext().getColor(R.color.text_secondary))
                Toast.makeText(requireContext(), "Đã xóa API key", Toast.LENGTH_SHORT).show()
            }
            .show()
    }
    
    private fun showFontSizeDialog() {
        val fontSizes = arrayOf("Nhỏ", "Vừa", "Lớn", "Rất lớn")
        val fontSizeScales = arrayOf(0.85f, 1.0f, 1.15f, 1.3f)
        
        val currentScale = sharedPreferences.getFloat("font_size_scale", 1.0f)
        val currentIndex = fontSizeScales.indexOfFirst { it == currentScale }.takeIf { it >= 0 } ?: 1
        
        AlertDialog.Builder(requireContext())
            .setTitle("Chọn cỡ chữ")
            .setSingleChoiceItems(fontSizes, currentIndex) { dialog, which ->
                // Lưu cỡ chữ mới
                sharedPreferences.edit().putFloat("font_size_scale", fontSizeScales[which]).apply()
                binding.sliderFontSize.value = fontSizeScales[which]
                
                // Áp dụng ngay lập tức
                applyFontSize()
                
                Toast.makeText(requireContext(), "Đã thay đổi cỡ chữ thành ${fontSizes[which]}", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
    
    private fun applyFontSize() {
        val scale = sharedPreferences.getFloat("font_size_scale", 1.0f)
        val config = resources.configuration
        config.fontScale = scale
        resources.updateConfiguration(config, resources.displayMetrics)
        
        // Refresh activity để áp dụng thay đổi
        requireActivity().recreate()
    }

    private fun performLogout() {
        authRepository.logout()
        Toast.makeText(requireContext(), "Đã đăng xuất", Toast.LENGTH_SHORT).show()
        
        // Chuyển về màn hình đăng nhập
        val intent = Intent(requireContext(), LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        requireActivity().finish()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}