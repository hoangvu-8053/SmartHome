package com.example.ngdngnhthngminh.ui.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceRepository
import com.example.ngdngnhthngminh.data.DeviceStatus
import com.example.ngdngnhthngminh.service.GeminiService
import kotlinx.coroutines.launch
import java.util.*

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Date = Date()
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DeviceRepository.getInstance(application)
    private val geminiService = GeminiService(application)
    
    val devices: LiveData<List<Device>> = repository.devices
    
    private val _messages = MutableLiveData<List<ChatMessage>>()
    val messages: LiveData<List<ChatMessage>> = _messages
    
    private val _isProcessing = MutableLiveData<Boolean>()
    val isProcessing: LiveData<Boolean> = _isProcessing
    
    init {
        // Thêm tin nhắn chào mừng
        val welcomeMessage = ChatMessage(
            text = "Xin chào! Tôi là Ahome, trợ lý thông minh của bạn. Tôi có thể giúp bạn:\n" +
                    "• Kiểm tra thiết bị đang bật/tắt\n" +
                    "• Điều khiển thiết bị bằng giọng nói\n" +
                    "• Tắt/bật tất cả thiết bị\n" +
                    "• Tìm thiết bị theo tên hoặc vị trí\n\n" +
                    "Hãy thử hỏi: \"Ahome ơi, thiết bị nào đang bật?\"",
            isUser = false
        )
        _messages.value = listOf(welcomeMessage)
    }
    
    fun sendMessage(userMessage: String) {
        if (userMessage.isBlank()) return
        
        // Thêm tin nhắn người dùng
        val userMsg = ChatMessage(text = userMessage, isUser = true)
        val currentMessages = _messages.value?.toMutableList() ?: mutableListOf()
        currentMessages.add(userMsg)
        _messages.value = currentMessages
        
        // Xử lý tin nhắn với Gemini AI
        _isProcessing.value = true
        viewModelScope.launch {
            try {
                val currentDevices = devices.value ?: emptyList()
                // Tạo lịch sử chat từ tin nhắn trước đó (trừ tin nhắn vừa gửi)
                val history = (_messages.value?.takeLast(10) ?: emptyList())
                    .filter { it.id != userMsg.id } // Loại bỏ tin nhắn vừa gửi
                    .windowed(2, 2, partialWindows = false) // Nhóm theo cặp (user, ai)
                    .mapNotNull { window ->
                        if (window.size == 2 && window[0].isUser && !window[1].isUser) {
                            Pair(window[0].text, window[1].text)
                        } else null
                    }
                
                val response = geminiService.chatWithGemini(
                    userMessage = userMessage,
                    devices = currentDevices,
                    chatHistory = history,
                    onDeviceControl = { deviceId, turnOn ->
                        // Điều khiển thiết bị
                        if (turnOn) {
                            val device = currentDevices.find { it.id == deviceId }
                            if (device?.status == DeviceStatus.OFF) {
                                repository.toggleDevice(deviceId)
                            }
                        } else {
                            val device = currentDevices.find { it.id == deviceId }
                            if (device?.status == DeviceStatus.ON) {
                                repository.toggleDevice(deviceId)
                            }
                        }
                    }
                )
                val aiMsg = ChatMessage(text = response, isUser = false)
                val updatedMessages = _messages.value?.toMutableList() ?: mutableListOf()
                updatedMessages.add(aiMsg)
                _messages.value = updatedMessages
            } catch (e: Exception) {
                android.util.Log.e("ChatViewModel", "Error processing message: ${e.message}", e)
                e.printStackTrace()
                
                // Thử fallback về logic cũ nếu có lỗi
                try {
                    val currentDevices = devices.value ?: emptyList()
                    val fallbackResponse = geminiService.processWithFallbackLogic(
                        userMessage = userMessage,
                        devices = currentDevices,
                        onDeviceControl = { deviceId, turnOn ->
                            if (turnOn) {
                                val device = currentDevices.find { it.id == deviceId }
                                if (device?.status == DeviceStatus.OFF) {
                                    repository.toggleDevice(deviceId)
                                }
                            } else {
                                val device = currentDevices.find { it.id == deviceId }
                                if (device?.status == DeviceStatus.ON) {
                                    repository.toggleDevice(deviceId)
                                }
                            }
                        }
                    )
                    val aiMsg = ChatMessage(text = fallbackResponse, isUser = false)
                    val updatedMessages = _messages.value?.toMutableList() ?: mutableListOf()
                    updatedMessages.add(aiMsg)
                    _messages.value = updatedMessages
                } catch (fallbackError: Exception) {
                    android.util.Log.e("ChatViewModel", "Fallback also failed: ${fallbackError.message}", fallbackError)
                    val errorMsg = ChatMessage(
                        text = "Xin lỗi, có lỗi xảy ra khi xử lý tin nhắn. Vui lòng thử lại.",
                        isUser = false
                    )
                    val updatedMessages = _messages.value?.toMutableList() ?: mutableListOf()
                    updatedMessages.add(errorMsg)
                    _messages.value = updatedMessages
                }
            } finally {
                _isProcessing.value = false
            }
        }
    }
    
    private suspend fun processMessage(message: String): String {
        val lowerMessage = message.lowercase().trim()
        val currentDevices = devices.value ?: emptyList()
        
        // Debug: Log message để kiểm tra
        android.util.Log.d("ChatViewModel", "Processing message: $lowerMessage")
        
        // Kiểm tra thiết bị đang bật - nhiều cách hỏi hơn
        if (lowerMessage.contains("thiết bị nào đang bật") || 
            lowerMessage.contains("thiết bị nào đang hoạt động") ||
            lowerMessage.contains("thiết bị nào đang chạy") ||
            lowerMessage.contains("thiết bị đang bật") ||
            lowerMessage.contains("đang bật") ||
            lowerMessage.contains("thiết bị nào bật") ||
            lowerMessage.contains("ahome") && (lowerMessage.contains("thiết bị") || lowerMessage.contains("đang bật"))) {
            val onDevices = currentDevices.filter { it.status == DeviceStatus.ON }
            return if (onDevices.isEmpty()) {
                "Hiện tại không có thiết bị nào đang bật trong nhà."
            } else {
                val deviceList = onDevices.joinToString("\n") { 
                    "• ${it.name} (${it.location}) - ${it.powerConsumption}W"
                }
                "Có ${onDevices.size} thiết bị đang bật:\n$deviceList"
            }
        }
        
        // Kiểm tra thiết bị đang tắt
        if (lowerMessage.contains("thiết bị nào đang tắt") ||
            lowerMessage.contains("thiết bị nào không hoạt động")) {
            val offDevices = currentDevices.filter { it.status == DeviceStatus.OFF }
            return if (offDevices.isEmpty()) {
                "Tất cả thiết bị đều đang bật."
            } else {
                val deviceList = offDevices.joinToString("\n") { 
                    "• ${it.name} (${it.location})"
                }
                "Có ${offDevices.size} thiết bị đang tắt:\n$deviceList"
            }
        }
        
        // Tắt hết thiết bị - nhiều cách nói hơn
        if (lowerMessage.contains("tắt hết") || 
            lowerMessage.contains("tắt tất cả") ||
            lowerMessage.contains("tắt toàn bộ") ||
            lowerMessage.contains("tắt toàn bộ thiết bị") ||
            lowerMessage.contains("tắt tất cả thiết bị") ||
            (lowerMessage.contains("tắt") && (lowerMessage.contains("hết") || lowerMessage.contains("tất cả"))) ||
            (lowerMessage.contains("ahome") && lowerMessage.contains("tắt") && (lowerMessage.contains("hết") || lowerMessage.contains("tất cả")))) {
            val onDevices = currentDevices.filter { it.status == DeviceStatus.ON }
            if (onDevices.isEmpty()) {
                return "Tất cả thiết bị đã tắt rồi."
            }
            onDevices.forEach { device ->
                repository.toggleDevice(device.id)
            }
            return "Đã tắt ${onDevices.size} thiết bị: ${onDevices.joinToString(", ") { it.name }}"
        }
        
        // Bật hết thiết bị - nhiều cách nói hơn
        if (lowerMessage.contains("bật hết") || 
            lowerMessage.contains("bật tất cả") ||
            lowerMessage.contains("bật toàn bộ") ||
            lowerMessage.contains("bật toàn bộ thiết bị") ||
            lowerMessage.contains("bật tất cả thiết bị") ||
            (lowerMessage.contains("bật") && (lowerMessage.contains("hết") || lowerMessage.contains("tất cả"))) ||
            (lowerMessage.contains("ahome") && lowerMessage.contains("bật") && (lowerMessage.contains("hết") || lowerMessage.contains("tất cả")))) {
            val offDevices = currentDevices.filter { it.status == DeviceStatus.OFF }
            if (offDevices.isEmpty()) {
                return "Tất cả thiết bị đã bật rồi."
            }
            offDevices.forEach { device ->
                if (device.status == DeviceStatus.OFF) {
                    repository.toggleDevice(device.id)
                }
            }
            return "Đã bật ${offDevices.size} thiết bị: ${offDevices.joinToString(", ") { it.name }}"
        }
        
        // Tắt thiết bị cụ thể - pattern linh hoạt hơn
        val turnOffPatterns = listOf(
            Regex("tắt\\s+(.+?)(?:\\s+trong|\\s+ở|$)", RegexOption.IGNORE_CASE),
            Regex("ahome.*tắt\\s+(.+?)(?:\\s+trong|\\s+ở|$)", RegexOption.IGNORE_CASE),
            Regex("tắt\\s+(.+?)\\s+đi", RegexOption.IGNORE_CASE)
        )
        var turnOffMatch: MatchResult? = null
        for (pattern in turnOffPatterns) {
            turnOffMatch = pattern.find(lowerMessage)
            if (turnOffMatch != null) break
        }
        if (turnOffMatch != null) {
            val deviceName = turnOffMatch.groupValues[1].trim()
            val matchedDevices = currentDevices.filter { 
                val deviceNameLower = it.name.lowercase()
                val searchNameLower = deviceName.lowercase()
                deviceNameLower.contains(searchNameLower) || 
                searchNameLower.contains(deviceNameLower) ||
                it.location.lowercase().contains(searchNameLower)
            }
            if (matchedDevices.isEmpty()) {
                return "Không tìm thấy thiết bị \"$deviceName\". Vui lòng kiểm tra lại tên thiết bị."
            }
            matchedDevices.forEach { device ->
                if (device.status == DeviceStatus.ON) {
                    repository.toggleDevice(device.id)
                }
            }
            return "Đã tắt ${matchedDevices.joinToString(", ") { it.name }}"
        }
        
        // Bật thiết bị cụ thể - pattern linh hoạt hơn
        val turnOnPatterns = listOf(
            Regex("bật\\s+(.+?)(?:\\s+trong|\\s+ở|$)", RegexOption.IGNORE_CASE),
            Regex("ahome.*bật\\s+(.+?)(?:\\s+trong|\\s+ở|$)", RegexOption.IGNORE_CASE),
            Regex("bật\\s+(.+?)\\s+lên", RegexOption.IGNORE_CASE)
        )
        var turnOnMatch: MatchResult? = null
        for (pattern in turnOnPatterns) {
            turnOnMatch = pattern.find(lowerMessage)
            if (turnOnMatch != null) break
        }
        if (turnOnMatch != null) {
            val deviceName = turnOnMatch.groupValues[1].trim()
            val matchedDevices = currentDevices.filter { 
                val deviceNameLower = it.name.lowercase()
                val searchNameLower = deviceName.lowercase()
                deviceNameLower.contains(searchNameLower) || 
                searchNameLower.contains(deviceNameLower) ||
                it.location.lowercase().contains(searchNameLower)
            }
            if (matchedDevices.isEmpty()) {
                return "Không tìm thấy thiết bị \"$deviceName\". Vui lòng kiểm tra lại tên thiết bị."
            }
            matchedDevices.forEach { device ->
                if (device.status == DeviceStatus.OFF) {
                    repository.toggleDevice(device.id)
                }
            }
            return "Đã bật ${matchedDevices.joinToString(", ") { it.name }}"
        }
        
        // Tìm thiết bị theo tên
        val findPattern = Regex("(?:tìm|kiểm tra|thiết bị)\\s+(.+?)(?:\\s+trong|\\s+ở|$)", RegexOption.IGNORE_CASE)
        val findMatch = findPattern.find(lowerMessage)
        if (findMatch != null) {
            val searchTerm = findMatch.groupValues[1].trim()
            val matchedDevices = currentDevices.filter { 
                it.name.lowercase().contains(searchTerm) || 
                it.location.lowercase().contains(searchTerm) ||
                searchTerm.contains(it.name.lowercase())
            }
            if (matchedDevices.isEmpty()) {
                return "Không tìm thấy thiết bị nào với từ khóa \"$searchTerm\"."
            }
            val deviceInfo = matchedDevices.joinToString("\n") { device ->
                "• ${device.name} (${device.location}) - " +
                if (device.status == DeviceStatus.ON) "Đang bật - ${device.powerConsumption}W" 
                else "Đang tắt"
            }
            return "Tìm thấy ${matchedDevices.size} thiết bị:\n$deviceInfo"
        }
        
        // Tổng công suất
        if (lowerMessage.contains("tổng công suất") || 
            lowerMessage.contains("công suất") ||
            lowerMessage.contains("tiêu thụ")) {
            val totalPower = currentDevices
                .filter { it.status == DeviceStatus.ON }
                .sumOf { it.powerConsumption.toDouble() }
            return "Tổng công suất tiêu thụ hiện tại: ${String.format("%.1f", totalPower)}W"
        }
        
        // Liệt kê tất cả thiết bị
        if (lowerMessage.contains("danh sách") || 
            lowerMessage.contains("liệt kê") ||
            lowerMessage.contains("tất cả thiết bị")) {
            if (currentDevices.isEmpty()) {
                return "Chưa có thiết bị nào trong hệ thống."
            }
            val deviceList = currentDevices.joinToString("\n") { device ->
                "• ${device.name} (${device.location}) - " +
                if (device.status == DeviceStatus.ON) "Đang bật - ${device.powerConsumption}W" 
                else "Đang tắt"
            }
            return "Danh sách tất cả thiết bị (${currentDevices.size} thiết bị):\n$deviceList"
        }
        
        // Trả lời mặc định
        return when {
            lowerMessage.contains("xin chào") || lowerMessage.contains("hello") || lowerMessage.contains("hi") ->
                "Xin chào! Tôi có thể giúp gì cho bạn?"
            lowerMessage.contains("cảm ơn") || lowerMessage.contains("thanks") ->
                "Không có gì! Hãy cho tôi biết nếu bạn cần thêm trợ giúp."
            lowerMessage.contains("giúp") || lowerMessage.contains("help") ->
                "Tôi có thể giúp bạn:\n" +
                "• Hỏi \"thiết bị nào đang bật?\"\n" +
                "• Ra lệnh \"tắt hết thiết bị\"\n" +
                "• Ra lệnh \"bật đèn phòng khách\"\n" +
                "• Hỏi \"tổng công suất\"\n" +
                "• Hỏi \"danh sách thiết bị\""
            else ->
                "Xin lỗi, tôi chưa hiểu câu hỏi của bạn. Bạn có thể thử:\n" +
                "• \"Thiết bị nào đang bật?\"\n" +
                "• \"Tắt hết thiết bị\"\n" +
                "• \"Bật đèn phòng khách\"\n" +
                "• \"Tổng công suất\""
        }
    }
}
