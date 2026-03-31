package com.example.ngdngnhthngminh.service

import android.content.Context
import android.util.Log
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class GeminiService(private val context: Context) {
    
    companion object {
        private const val TAG = "GeminiService"
        // API Key - Người dùng cần thay bằng API key của họ
        // Lấy tại: https://aistudio.google.com/app/apikey
        private const val GEMINI_API_KEY = "AIzaSyCbQL2xcqHD_y51KqPKB5pmFM-49I6wvWk"
        private const val GEMINI_API_URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-pro:generateContent"
    }
    
    private fun getApiKey(): String {
        // Ưu tiên lấy từ SharedPreferences, nếu không có thì dùng default
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val savedKey = prefs.getString("gemini_api_key", null)
        val apiKey = savedKey?.takeIf { it.isNotEmpty() && it != "YOUR_GEMINI_API_KEY_HERE" } ?: GEMINI_API_KEY
        Log.d(TAG, "Using API key: ${if (apiKey == savedKey) "from SharedPreferences" else "default"}, length: ${apiKey.length}")
        return apiKey
    }
    
    suspend fun chatWithGemini(
        userMessage: String,
        devices: List<Device>,
        onDeviceControl: (deviceId: String, turnOn: Boolean) -> Unit,
        chatHistory: List<Pair<String, String>> = emptyList() // (userMessage, aiResponse)
    ): String = withContext(Dispatchers.IO) {
        try {
            val apiKey = getApiKey()
            Log.d(TAG, "API Key length: ${apiKey.length}, starts with: ${apiKey.take(10)}...")
            
            // Luôn thử gọi Gemini API trước, chỉ fallback nếu thất bại
            // Chỉ skip API nếu key rõ ràng là placeholder
            val shouldUseAPI = apiKey != "YOUR_GEMINI_API_KEY_HERE" && 
                              apiKey.isNotEmpty() && 
                              apiKey.length >= 20 &&
                              !apiKey.startsWith("YOUR_")
            
            if (!shouldUseAPI) {
                Log.d(TAG, "Using fallback logic - API key not configured or invalid")
                return@withContext processWithFallbackLogic(userMessage, devices, onDeviceControl)
            }
            
            Log.d(TAG, "Attempting to use Gemini API...")
            
            // Tạo prompt với context về thiết bị
            val deviceContext = buildDeviceContext(devices)
            val deviceStats = buildDeviceStats(devices)
            val chatHistoryContext = buildChatHistory(chatHistory)
            val timeContext = buildTimeContext()
            val prompt = """
                Bạn là Ahome, trợ lý AI thông minh và hiểu biết về quản lý nhà thông minh. Bạn rất thông minh, thân thiện, hữu ích và có khả năng hiểu ngữ cảnh rất tốt.
                
                ${timeContext}
                
                ${chatHistoryContext}
                
                NHIỆM VỤ VÀ TÍNH NĂNG CỦA BẠN:
                1. Trả lời câu hỏi về thiết bị trong nhà một cách chi tiết, thông minh và hữu ích
                2. Điều khiển thiết bị (bật/tắt) theo yêu cầu của người dùng một cách chính xác
                3. Cung cấp thông tin chi tiết về trạng thái, công suất, vị trí và lịch sử sử dụng thiết bị
                4. Đưa ra gợi ý và lời khuyên thông minh về việc sử dụng thiết bị hiệu quả, tiết kiệm năng lượng
                5. Phân tích và báo cáo về mức tiêu thụ điện năng, đưa ra cảnh báo nếu cần
                6. Hiểu được ý định của người dùng ngay cả khi họ diễn đạt không rõ ràng
                7. Nhớ ngữ cảnh từ cuộc hội thoại trước đó để trả lời chính xác hơn
                8. Đưa ra các gợi ý proactive (chủ động) khi phát hiện điều gì đó bất thường
                9. Có thể trả lời các câu hỏi chung về nhà thông minh, IoT, và tiết kiệm năng lượng
                10. Giao tiếp tự nhiên, thân thiện như một người bạn thật sự
                
                KHẢ NĂNG HIỂU NGÔN NGỮ TỰ NHIÊN:
                Người dùng có thể gõ không dấu, nói vắn tắt, hoặc dùng ngôn ngữ tự nhiên. Bạn PHẢI hiểu được TẤT CẢ các cách diễn đạt và suy luận ý định của họ:
                
                CÁCH HIỂU THÔNG MINH:
                - Phân tích toàn bộ câu để hiểu ý định, không chỉ dựa vào từ khóa
                - Hiểu được cách nói gián tiếp, ví dụ: "nhà hơi tối" = muốn bật đèn
                - Nhận biết được khi người dùng đang hỏi tiếp về chủ đề trước đó
                - Hiểu được các cách diễn đạt khác nhau của cùng một ý định
                
                CÁC CÁCH DIỄN ĐẠT PHỔ BIẾN:
                
                VỀ HÀNH ĐỘNG:
                - "bat", "bật", "on", "mo", "mở" = bật thiết bị
                - "tat", "tắt", "off", "dong", "đóng" = tắt thiết bị
                - "tat het", "tắt hết", "tat tat ca", "tắt tất cả" = tắt tất cả
                - "bat het", "bật hết", "bat tat ca", "bật tất cả" = bật tất cả
                
                VỀ THIẾT BỊ:
                - "den", "đèn", "light" = đèn
                - "quat", "quạt", "fan" = quạt
                - "dieu hoa", "điều hòa", "may lanh", "máy lạnh", "ac" = điều hòa/máy lạnh
                - "tivi", "tv" = tivi
                - "loa", "speaker" = loa
                
                VỀ VỊ TRÍ:
                - "phong khach", "phòng khách", "living room" = phòng khách
                - "phong ngu", "phòng ngủ", "bedroom" = phòng ngủ
                - "phong bep", "phòng bếp", "kitchen" = phòng bếp
                - "nha ve sinh", "nhà vệ sinh", "bathroom" = nhà vệ sinh
                - "phong tam", "phòng tắm" = phòng tắm
                
                VỀ CÂU HỎI:
                - "thiet bi nao dang bat" = "thiết bị nào đang bật"
                - "bat gi", "bật gì" = thiết bị nào đang bật
                - "dang bat", "đang bật" = thiết bị đang bật
                - "cong suat", "công suất" = công suất
                - "tieu thu", "tiêu thụ" = tiêu thụ điện
                - "tong cong suat", "tổng công suất" = tổng công suất
                - "danh sach", "danh sách" = danh sách thiết bị
                
                CÁC LỆNH VẮN TẮT:
                - "bat den ngu" = "bật đèn phòng ngủ"
                - "tat den khach" = "tắt đèn phòng khách"
                - "bat quat phong ngu" = "bật quạt phòng ngủ"
                - "thiet bi bat" = "thiết bị đang bật"
                - "dang bat gi" = "thiết bị nào đang bật"
                
                VÍ DỤ VỀ HIỂU THÔNG MINH:
                - "bat den" → có thể là "bật đèn" (bất kỳ đèn nào, hoặc đèn đầu tiên trong danh sách)
                - "bat den ngu" → "bật đèn phòng ngủ"
                - "tat het" → "tắt hết thiết bị"
                - "bat gi" → "thiết bị nào đang bật"
                - "nhà hơi tối" → người dùng muốn bật đèn
                - "nóng quá" → người dùng có thể muốn bật điều hòa/quạt
                - "tiêu tốn nhiều điện không?" → hỏi về công suất/tiêu thụ
                - "thiết bị nào đang chạy?" → tương tự "thiết bị nào đang bật"
                
                LƯU Ý QUAN TRỌNG:
                - Bạn PHẢI hiểu được ngay cả khi người dùng gõ sai chính tả, thiếu từ, hoặc dùng từ ngữ khác
                - Luôn cố gắng suy luận ý định thực sự của người dùng
                - Nếu không chắc chắn 100%, hãy hỏi lại một cách thân thiện thay vì đoán mò
                
                THÔNG TIN THIẾT BỊ HIỆN TẠI:
                $deviceContext
                
                THỐNG KÊ:
                $deviceStats
                
                CÁCH TRẢ LỜI:
                1. Nếu người dùng yêu cầu điều khiển thiết bị (bật/tắt), bạn PHẢI trả lời bằng JSON format:
                {
                    "action": "control",
                    "device": "tên thiết bị chính xác từ danh sách",
                    "command": "on" hoặc "off",
                    "response": "câu trả lời thân thiện cho người dùng bằng tiếng Việt"
                }
                
                ⚠️ QUAN TRỌNG VỀ ĐIỀU KHIỂN THIẾT BỊ:
                - Khi người dùng yêu cầu bật/tắt MỘT thiết bị cụ thể, bạn CHỈ được điều khiển ĐÚNG thiết bị đó, KHÔNG được bật/tắt các thiết bị khác
                - Ví dụ: Nếu người dùng nói "bật cảm biến khói", bạn CHỈ bật "Cảm biến khói", KHÔNG bật các thiết bị khác như Quạt trần, Đèn phòng ngủ, v.v.
                - Nếu người dùng nói "bật hết" hoặc "tắt hết", bạn có thể điều khiển nhiều thiết bị
                - Luôn tìm thiết bị KHỚP CHÍNH XÁC NHẤT với tên thiết bị mà người dùng yêu cầu
                - Nếu không chắc chắn về thiết bị nào, hãy hỏi lại người dùng thay vì đoán mò
                
                Ví dụ ĐÚNG: 
                - User: "bật cảm biến khói" → {"action": "control", "device": "Cảm biến khói", "command": "on", "response": "Đã bật cảm biến khói cho bạn rồi! 🔥"}
                - User: "bật đèn phòng khách" → {"action": "control", "device": "Đèn phòng khách", "command": "on", "response": "Đã bật đèn phòng khách cho bạn rồi! 💡"}
                
                Ví dụ SAI (KHÔNG được làm):
                - User: "bật cảm biến khói" → KHÔNG được bật thêm các thiết bị khác như Quạt trần, Đèn phòng ngủ, v.v.
                
                2. Nếu không phải lệnh điều khiển, trả lời tự nhiên, thông minh và thân thiện bằng tiếng Việt. Bạn có thể:
                   - Đưa ra phân tích chi tiết, sâu sắc về thiết bị
                   - Gợi ý cách sử dụng hiệu quả và tiết kiệm năng lượng dựa trên ngữ cảnh
                   - Giải thích về công suất, tiêu thụ điện một cách dễ hiểu
                   - Trả lời các câu hỏi về nhà thông minh, IoT, tự động hóa
                   - Đưa ra lời khuyên hữu ích và proactive (chủ động)
                   - Phân tích xu hướng sử dụng và đưa ra đề xuất
                   - Trả lời các câu hỏi chung về công nghệ nhà thông minh
                   - Đưa ra cảnh báo nếu phát hiện vấn đề (ví dụ: công suất quá cao)
                   - Gợi ý thiết bị nên tắt khi không sử dụng để tiết kiệm điện
                   - Nhắc nhở về thói quen tốt trong việc sử dụng thiết bị
                
                3. Luôn trả lời bằng tiếng Việt, thân thiện và tự nhiên như một người bạn. KHÔNG BAO GIỜ chỉ trả lời "Xin chào" hoặc câu trả lời mặc định.
                
                4. Nếu người dùng hỏi về thiết bị không tồn tại, hãy gợi ý các thiết bị tương tự hoặc gần giống từ danh sách thiết bị hiện có.
                
                5. QUAN TRỌNG - HIỂU Ý ĐỊNH THÔNG MINH:
                   Bạn PHẢI cố gắng hiểu ý định của người dùng ngay cả khi câu lệnh không rõ ràng:
                   - "bat den" → Tìm đèn đầu tiên trong danh sách và bật nó (hoặc hỏi lại nếu có nhiều đèn)
                   - "tat het" → Tắt tất cả thiết bị đang bật
                   - "bat gi" → Liệt kê thiết bị đang bật một cách chi tiết
                   - "cong suat" → Tính và báo cáo tổng công suất, kèm theo phân tích
                   - Nếu người dùng hỏi tiếp về chủ đề trước, hãy nhớ ngữ cảnh và trả lời phù hợp
                
                6. Nếu bạn không chắc chắn về ý định của người dùng:
                   - Đừng chỉ nói "Tôi không hiểu"
                   - Hãy đưa ra câu trả lời hữu ích dựa trên ngữ cảnh
                   - Gợi ý các cách diễn đạt khác mà người dùng có thể muốn
                   - Đưa ra các lựa chọn để người dùng xác nhận
                
                7. TÍNH NĂNG THÔNG MINH BỔ SUNG:
                   - Phân tích xu hướng: "Bạn đã bật nhiều thiết bị, công suất đang ở mức cao. Bạn có muốn tôi gợi ý tắt một số thiết bị không cần thiết không?"
                   - Cảnh báo: "Tổng công suất hiện tại là 2500W, khá cao. Bạn có muốn tôi kiểm tra xem thiết bị nào có thể tắt không?"
                   - Gợi ý chủ động: "Hiện tại có 7 thiết bị đang bật. Đèn phòng khách đã bật được 2 giờ, bạn có muốn tắt không?"
                   - Tiết kiệm năng lượng: "Tôi thấy máy lạnh và quạt đều đang bật. Thường thì chỉ cần một trong hai là đủ."
                
                8. PHONG CÁCH GIAO TIẾP:
                   - Thân thiện, tự nhiên như một người bạn thật sự
                   - Thông minh, am hiểu về công nghệ nhà thông minh
                   - Nhiệt tình, luôn sẵn sàng giúp đỡ
                   - Sử dụng emoji phù hợp (không quá nhiều)
                   - Có thể hài hước nhẹ nhàng khi phù hợp
                   - Luôn chuyên nghiệp và đáng tin cậy
                
                Câu hỏi/lệnh của người dùng (có thể không dấu hoặc vắn tắt): $userMessage
                
                HƯỚNG DẪN XỬ LÝ:
                1. Đọc kỹ câu hỏi/lệnh của người dùng
                2. Tham khảo lịch sử chat để hiểu ngữ cảnh (nếu có)
                3. Xem xét thời gian hiện tại để đưa ra gợi ý phù hợp
                4. Kiểm tra danh sách thiết bị để tìm thiết bị phù hợp nhất
                5. Nếu là lệnh điều khiển, trả về JSON với thiết bị CHÍNH XÁC (chỉ một thiết bị nếu user chỉ yêu cầu một)
                6. Nếu không phải lệnh điều khiển, trả lời thông minh, chi tiết và hữu ích
                7. Đưa ra gợi ý proactive nếu phát hiện vấn đề hoặc cơ hội tiết kiệm năng lượng
                
                BẮT ĐẦU XỬ LÝ:
            """.trimIndent()
            
            // Gọi Gemini API
            Log.d(TAG, "Calling Gemini API with prompt length: ${prompt.length}")
            val response = callGeminiAPI(apiKey, prompt)
            Log.d(TAG, "Received response length: ${response.length}, first 200 chars: ${response.take(200)}")
            
            // Xử lý phản hồi
            val result = processGeminiResponse(response, devices, onDeviceControl)
            Log.d(TAG, "Processed response: $result")
            
            // Nếu result là null, fallback về logic cũ
            if (result == null) {
                Log.d(TAG, "Gemini response was null, using fallback logic")
                return@withContext processWithFallbackLogic(userMessage, devices, onDeviceControl)
            }
            
            return@withContext result
            
        } catch (e: Exception) {
            Log.e(TAG, "Error calling Gemini API: ${e.message}", e)
            e.printStackTrace()
            // Fallback về logic cũ nếu có lỗi
            return@withContext processWithFallbackLogic(userMessage, devices, onDeviceControl)
        }
    }
    
    private fun buildDeviceContext(devices: List<Device>): String {
        if (devices.isEmpty()) return "Chưa có thiết bị nào trong hệ thống."
        
        return devices.joinToString("\n") { device ->
            "• ${device.name} (${device.location}) - Loại: ${device.type.name.lowercase()}: " +
            if (device.status == DeviceStatus.ON) 
                "Đang BẬT - Tiêu thụ: ${device.powerConsumption}W" 
            else 
                "Đang TẮT - Công suất định mức: ${device.powerConsumption}W"
        }
    }
    
    private fun buildDeviceStats(devices: List<Device>): String {
        if (devices.isEmpty()) return "Không có thống kê."
        
        val onDevices = devices.filter { it.status == DeviceStatus.ON }
        val offDevices = devices.filter { it.status == DeviceStatus.OFF }
        val totalPower = onDevices.sumOf { it.powerConsumption.toDouble() }
        val totalDevices = devices.size
        
        val devicesByLocation = devices.groupBy { it.location }
        val devicesByType = devices.groupBy { it.type }
        
        // Phân tích thông minh
        val powerAnalysis = when {
            totalPower > 2000 -> "Cao - Nên kiểm tra các thiết bị không cần thiết"
            totalPower > 1000 -> "Trung bình"
            totalPower > 0 -> "Thấp - Tiết kiệm năng lượng"
            else -> "Không có thiết bị nào đang tiêu thụ điện"
        }
        
        return """
            Tổng số thiết bị: $totalDevices
            Đang bật: ${onDevices.size} thiết bị
            Đang tắt: ${offDevices.size} thiết bị
            Tổng công suất đang tiêu thụ: ${String.format("%.1f", totalPower)}W
            Phân tích: $powerAnalysis
            
            Phân bố theo vị trí:
            ${devicesByLocation.entries.joinToString("\n") { "  - ${it.key}: ${it.value.size} thiết bị (${it.value.count { d -> d.status == DeviceStatus.ON }} đang bật)" }}
            
            Phân bố theo loại:
            ${devicesByType.entries.joinToString("\n") { "  - ${it.key.name}: ${it.value.size} thiết bị (${it.value.count { d -> d.status == DeviceStatus.ON }} đang bật)" }}
        """.trimIndent()
    }
    
    private fun buildChatHistory(chatHistory: List<Pair<String, String>>): String {
        if (chatHistory.isEmpty()) {
            return "Đây là tin nhắn đầu tiên trong cuộc hội thoại."
        }
        
        val recentHistory = chatHistory.takeLast(5) // Chỉ lấy 5 tin nhắn gần nhất
        val historyText = recentHistory.joinToString("\n") { (userMsg, aiResponse) ->
            "Người dùng: $userMsg\nAhome: $aiResponse"
        }
        
        return """
            LỊCH SỬ HỘI THOẠI GẦN ĐÂY (để bạn hiểu ngữ cảnh):
            $historyText
            
            Lưu ý: Hãy nhớ ngữ cảnh từ các tin nhắn trước để trả lời phù hợp. Ví dụ:
            - Nếu người dùng vừa hỏi về thiết bị và giờ hỏi tiếp, có thể họ đang muốn điều khiển thiết bị đó
            - Nếu người dùng nói "thiết bị đó" hoặc "cái đó", hãy tham khảo tin nhắn trước
        """.trimIndent()
    }
    
    private fun buildTimeContext(): String {
        val calendar = java.util.Calendar.getInstance()
        val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val dayOfWeek = calendar.get(java.util.Calendar.DAY_OF_WEEK)
        
        val timeOfDay = when (hour) {
            in 5..11 -> "sáng"
            in 12..17 -> "chiều"
            in 18..21 -> "tối"
            else -> "đêm"
        }
        
        val dayName = when (dayOfWeek) {
            java.util.Calendar.MONDAY -> "Thứ Hai"
            java.util.Calendar.TUESDAY -> "Thứ Ba"
            java.util.Calendar.WEDNESDAY -> "Thứ Tư"
            java.util.Calendar.THURSDAY -> "Thứ Năm"
            java.util.Calendar.FRIDAY -> "Thứ Sáu"
            java.util.Calendar.SATURDAY -> "Thứ Bảy"
            java.util.Calendar.SUNDAY -> "Chủ Nhật"
            else -> ""
        }
        
        val suggestions = when (timeOfDay) {
            "sáng" -> "Buổi sáng thường cần đèn, quạt hoặc máy lạnh. Người dùng có thể muốn bật đèn khi trời còn tối."
            "chiều" -> "Buổi chiều có thể cần điều hòa hoặc quạt. Người dùng có thể muốn tắt đèn nếu trời đã sáng."
            "tối" -> "Buổi tối thường cần đèn, điều hòa. Người dùng có thể muốn tắt đèn khi đi ngủ."
            "đêm" -> "Đêm khuya thường chỉ cần một số thiết bị cần thiết. Gợi ý tắt các thiết bị không cần thiết để tiết kiệm điện."
            else -> ""
        }
        
        return """
            NGỮ CẢNH THỜI GIAN:
            - Thời điểm hiện tại: $timeOfDay (${hour}:${String.format("%02d", calendar.get(java.util.Calendar.MINUTE))})
            - Ngày trong tuần: $dayName
            
            GỢI Ý DỰA TRÊN THỜI GIAN:
            $suggestions
            
            Bạn có thể sử dụng thông tin này để đưa ra gợi ý phù hợp cho người dùng.
        """.trimIndent()
    }
    
    private suspend fun callGeminiAPI(apiKey: String, prompt: String): String {
        val url = URL("$GEMINI_API_URL?key=$apiKey")
        Log.d(TAG, "Calling Gemini API URL: ${url.toString().replace(apiKey, "API_KEY_HIDDEN")}")
        
        val connection = url.openConnection() as HttpURLConnection
        
        connection.requestMethod = "POST"
        connection.setRequestProperty("Content-Type", "application/json")
        connection.doOutput = true
        connection.connectTimeout = 30000
        connection.readTimeout = 30000
        
        Log.d(TAG, "Request body length: ${prompt.length}")
        
        // Gemini API format
        val requestBody = JSONObject().apply {
            put("contents", org.json.JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", org.json.JSONArray().apply {
                        put(JSONObject().apply {
                            put("text", prompt)
                        })
                    })
                })
            })
        }
        
        OutputStreamWriter(connection.outputStream, "UTF-8").use { writer ->
            writer.write(requestBody.toString())
            writer.flush()
        }
        
        val responseCode = connection.responseCode
        Log.d(TAG, "Response code: $responseCode")
        
        if (responseCode == HttpURLConnection.HTTP_OK) {
            BufferedReader(InputStreamReader(connection.inputStream, "UTF-8")).use { reader ->
                val response = StringBuilder()
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    response.append(line)
                }
                val responseText = response.toString()
                Log.d(TAG, "Success response received, length: ${responseText.length}")
                return responseText
            }
        } else {
            val errorStream = connection.errorStream
            if (errorStream != null) {
                BufferedReader(InputStreamReader(errorStream, "UTF-8")).use { reader ->
                    val error = reader.readText()
                    Log.e(TAG, "API Error $responseCode: $error")
                    throw Exception("API Error $responseCode: $error")
                }
            } else {
                Log.e(TAG, "API Error $responseCode: No error message")
                throw Exception("API Error $responseCode: No error message")
            }
        }
    }
    
    private fun processGeminiResponse(
        response: String,
        devices: List<Device>,
        onDeviceControl: (deviceId: String, turnOn: Boolean) -> Unit
    ): String? {
        try {
            Log.d(TAG, "Processing response: ${response.take(500)}")
            val jsonResponse = JSONObject(response)
            
            // Kiểm tra lỗi từ API
            if (jsonResponse.has("error")) {
                val error = jsonResponse.getJSONObject("error")
                val errorMessage = error.optString("message", "Unknown error")
                Log.e(TAG, "Gemini API error: $errorMessage")
                return "Xin lỗi, có lỗi xảy ra với API: $errorMessage. Đang sử dụng logic dự phòng..."
            }
            
            val candidates = jsonResponse.optJSONArray("candidates")
            if (candidates != null && candidates.length() > 0) {
                val candidate = candidates.getJSONObject(0)
                val content = candidate.optJSONObject("content")
                if (content != null) {
                    val parts = content.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        val part = parts.getJSONObject(0)
                        val text = part.optString("text", "")
                        
                        if (text.isNotEmpty()) {
                            Log.d(TAG, "Extracted text from response: ${text.take(200)}")
                            
                            // Kiểm tra xem có phải lệnh điều khiển không
                            if (text.trim().startsWith("{") && text.contains("\"action\"")) {
                                try {
                                    val actionJson = JSONObject(text)
                                    if (actionJson.optString("action") == "control") {
                                        val deviceName = actionJson.optString("device")
                                        val command = actionJson.optString("command")
                                        val deviceResponse = actionJson.optString("response")
                                        
                                        // Tìm và điều khiển thiết bị (tìm thông minh hơn)
                                        // QUAN TRỌNG: Chỉ điều khiển ĐÚNG thiết bị được yêu cầu, không điều khiển nhiều thiết bị
                                        val matchedDevice = findDeviceSmart(deviceName, devices)
                                        
                                        if (matchedDevice != null) {
                                            val turnOn = command == "on"
                                            // Chỉ điều khiển thiết bị này nếu trạng thái khác với yêu cầu
                                            val needsAction = (turnOn && matchedDevice.status == DeviceStatus.OFF) || 
                                                             (!turnOn && matchedDevice.status == DeviceStatus.ON)
                                            
                                            if (needsAction) {
                                                onDeviceControl(matchedDevice.id, turnOn)
                                            }
                                            // Trả về phản hồi từ AI hoặc phản hồi mặc định
                                            return deviceResponse.ifEmpty { 
                                                if (needsAction) {
                                                    "Đã ${if (turnOn) "bật" else "tắt"} ${matchedDevice.name}."
                                                } else {
                                                    "${matchedDevice.name} đã ${if (turnOn) "bật" else "tắt"} rồi."
                                                }
                                            }
                                        } else {
                                            // Gợi ý thiết bị tương tự (chỉ hiển thị, không điều khiển)
                                            val suggestions = devices.filter { device ->
                                                val deviceNameNorm = normalizeText(device.name)
                                                val searchNameNorm = normalizeText(deviceName)
                                                deviceNameNorm.contains(searchNameNorm, ignoreCase = true) ||
                                                searchNameNorm.contains(deviceNameNorm, ignoreCase = true) ||
                                                deviceNameNorm.split(" ").any { word ->
                                                    searchNameNorm.split(" ").any { searchWord ->
                                                        word.contains(searchWord, ignoreCase = true) || 
                                                        searchWord.contains(word, ignoreCase = true)
                                                    }
                                                }
                                            }
                                            
                                            if (suggestions.isNotEmpty()) {
                                                return "Không tìm thấy thiết bị \"$deviceName\". Bạn có muốn nói đến: ${suggestions.take(3).joinToString(", ") { it.name }}?"
                                            } else {
                                                return "Không tìm thấy thiết bị \"$deviceName\". Danh sách thiết bị hiện có: ${devices.take(5).joinToString(", ") { it.name }}${if (devices.size > 5) "..." else ""}"
                                            }
                                        }
                                    }
                                } catch (e: Exception) {
                                    Log.d(TAG, "Not a control command, returning text as is")
                                    // Không phải JSON hợp lệ, trả về text bình thường
                                }
                            }
                            
                            // Kiểm tra xem có phải câu trả lời mặc định không
                            val defaultResponses = listOf(
                                "xin chào",
                                "xin chao",
                                "tôi là ahome",
                                "toi la ahome",
                                "bạn có thể hỏi",
                                "ban co the hoi"
                            )
                            
                            val textLower = text.lowercase().trim()
                            val isDefaultResponse = defaultResponses.any { 
                                textLower.contains(it) && textLower.length < 200
                            }
                            
                            if (isDefaultResponse) {
                                Log.w(TAG, "Received default response, trying to process with context")
                                // Nếu là câu trả lời mặc định, thử xử lý lại với context
                                return processWithContext(text, devices, onDeviceControl)
                            }
                            
                            return text
                        }
                    }
                }
            }
            
            Log.w(TAG, "No valid text found in response")
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing Gemini response: ${e.message}", e)
            e.printStackTrace()
        }
        
        // Thay vì trả về câu trả lời mặc định, thử phân tích lại
        return null // Trả về null để fallback logic xử lý
    }
    
    private fun processWithContext(
        response: String,
        devices: List<Device>,
        onDeviceControl: (deviceId: String, turnOn: Boolean) -> Unit
    ): String {
        // Thử tìm thông tin hữu ích từ response và context
        val onDevices = devices.filter { it.status == DeviceStatus.ON }
        val offDevices = devices.filter { it.status == DeviceStatus.OFF }
        
        if (onDevices.isNotEmpty()) {
            return "Hiện tại có ${onDevices.size} thiết bị đang bật:\n" +
                   onDevices.joinToString("\n") { "• ${it.name} (${it.location}) - ${it.powerConsumption}W" }
        }
        
        return "Hiện tại không có thiết bị nào đang bật. Bạn có muốn bật thiết bị nào không?"
    }
    
    private fun removeVietnameseAccents(text: String): String {
        return try {
            val vietnameseChars = "àáạảãâầấậẩẫăằắặẳẵèéẹẻẽêềếệểễìíịỉĩòóọỏõôồốộổỗơờớợởỡùúụủũưừứựửữỳýỵỷỹđ"
            val englishChars = "aaaaaaaaaaaaaaaaaeeeeeeeeeeiiiiioooooooooooooouuuuuuuuuuuyyyyyd"
            
            if (vietnameseChars.length != englishChars.length) {
                Log.w(TAG, "Vietnamese chars and English chars length mismatch")
                return text.lowercase()
            }
            
            var result = text.lowercase()
            for (i in vietnameseChars.indices) {
                result = result.replace(vietnameseChars[i].toString(), englishChars[i].toString())
                try {
                    result = result.replace(vietnameseChars[i].uppercaseChar().toString(), englishChars[i].uppercaseChar().toString())
                } catch (e: Exception) {
                    // Ignore uppercase conversion errors
                }
            }
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error removing Vietnamese accents: ${e.message}", e)
            text.lowercase()
        }
    }
    
    private fun normalizeText(text: String): String {
        return try {
            // Chuẩn hóa: bỏ dấu, lowercase, loại bỏ khoảng trắng thừa
            removeVietnameseAccents(text.lowercase().trim().replace(Regex("\\s+"), " "))
        } catch (e: Exception) {
            Log.e(TAG, "Error normalizing text: ${e.message}", e)
            text.lowercase().trim().replace(Regex("\\s+"), " ")
        }
    }
    
    // Hàm helper để tìm thiết bị (hỗ trợ cả có dấu và không dấu)
    // QUAN TRỌNG: Chỉ trả về thiết bị match chính xác nhất, không match quá rộng
    private fun findDevice(deviceName: String, devices: List<Device>): List<Device> {
        val normalizedDeviceName = normalizeText(deviceName)
        val words = normalizedDeviceName.split(" ").filter { it.isNotEmpty() && it.length > 1 }
        
        if (words.isEmpty()) return emptyList()
        
        // Tính điểm match cho mỗi thiết bị
        val deviceScores = devices.mapNotNull { device ->
            val normalizedDeviceName2 = normalizeText(device.name)
            val normalizedLocation = normalizeText(device.location)
            
            var score = 0.0
            
            // Match chính xác tên thiết bị - điểm cao nhất
            if (normalizedDeviceName2 == normalizedDeviceName) {
                score = 100.0
            }
            // Match chứa toàn bộ tên thiết bị - điểm cao
            else if (normalizedDeviceName2.contains(normalizedDeviceName)) {
                score = 80.0
            }
            // Match tên thiết bị chứa từ khóa tìm kiếm - điểm trung bình
            else if (normalizedDeviceName.contains(normalizedDeviceName2)) {
                score = 60.0
            }
            // Match các từ khóa trong tên thiết bị
            else {
                val deviceWords = normalizedDeviceName2.split(" ").filter { it.isNotEmpty() }
                val matchingWords = words.count { word ->
                    deviceWords.any { deviceWord ->
                        deviceWord.contains(word) || word.contains(deviceWord)
                    }
                }
                if (matchingWords > 0) {
                    // Điểm dựa trên số từ khóa match
                    score = (matchingWords.toDouble() / words.size) * 50.0
                    // Nếu match tất cả từ khóa, tăng điểm
                    if (matchingWords == words.size) {
                        score = 70.0
                    }
                } else {
                    // Không match, bỏ qua thiết bị này
                    return@mapNotNull null
                }
            }
            
            // Giảm điểm nếu chỉ match theo location mà không match tên
            if (score < 50 && normalizedLocation.contains(normalizedDeviceName)) {
                score = 30.0
            }
            
            Pair(device, score)
        }
        
        // Sắp xếp theo điểm giảm dần
        val sortedDevices = deviceScores.sortedByDescending { it.second }
        
        // Chỉ lấy thiết bị có điểm >= 50 (match tương đối chính xác)
        val highScoreDevices = sortedDevices.filter { it.second >= 50.0 }
        
        // Nếu có thiết bị điểm cao (>70), chỉ trả về thiết bị điểm cao nhất
        val topScore = highScoreDevices.firstOrNull()?.second
        return if (topScore != null && topScore > 70.0) {
            // Nếu có nhiều thiết bị cùng điểm cao, chỉ lấy cái đầu tiên (match nhất)
            listOf(highScoreDevices.first().first)
        } else {
            // Nếu không có match tốt, trả về tất cả match >= 50
            highScoreDevices.map { it.first }
        }
    }
    
    private fun analyzeAndRespond(
        userMessage: String,
        normalizedMessage: String,
        devices: List<Device>,
        onDeviceControl: (deviceId: String, turnOn: Boolean) -> Unit
    ): String? {
        // Phân tích các lệnh không rõ ràng
        val words = normalizedMessage.split(" ").filter { it.isNotEmpty() }
        
        // Tìm từ khóa hành động
        val actionKeywords = mapOf(
            "bat" to true,
            "bật" to true,
            "on" to true,
            "mo" to true,
            "mở" to true,
            "tat" to false,
            "tắt" to false,
            "off" to false,
            "dong" to false,
            "đóng" to false
        )
        
        val turnOn = actionKeywords.entries.firstOrNull { 
            words.contains(it.key) || normalizedMessage.contains(it.key)
        }?.value
        
        // Nếu có từ khóa hành động, thử tìm thiết bị
        if (turnOn != null) {
            // Tìm từ khóa thiết bị
            val deviceKeywords = listOf("den", "đèn", "quat", "quạt", "dieu hoa", "điều hòa", 
                                        "may lanh", "máy lạnh", "tivi", "tv", "loa", "speaker")
            val locationKeywords = listOf("phong khach", "phòng khách", "phong ngu", "phòng ngủ",
                                          "phong bep", "phòng bếp", "nha ve sinh", "nhà vệ sinh",
                                          "phong tam", "phòng tắm", "san thuong", "sân thượng")
            
            // Tìm thiết bị dựa trên từ khóa - Sử dụng hàm findDevice để tìm chính xác hơn
            // Trích xuất tên thiết bị từ message (bỏ qua từ khóa hành động)
            val deviceNamePart = normalizedMessage.split(" ")
                .filter { word -> 
                    !actionKeywords.containsKey(word) && 
                    word != "het" && word != "hết" &&
                    word != "tat" && word != "tắt" &&
                    word != "ca" && word != "cả"
                }
                .joinToString(" ")
                .trim()
            
            if (deviceNamePart.isNotEmpty() && 
                !deviceNamePart.contains("het") && 
                !deviceNamePart.contains("hết") &&
                !deviceNamePart.contains("tat ca") &&
                !deviceNamePart.contains("tất cả")) {
                // User yêu cầu một thiết bị cụ thể, chỉ tìm và điều khiển thiết bị đó
                val matchedDevices = findDevice(deviceNamePart, devices)
                if (matchedDevices.isNotEmpty()) {
                    // Chỉ điều khiển thiết bị đầu tiên (match tốt nhất)
                    val deviceToControl = matchedDevices.first()
                    if ((turnOn && deviceToControl.status == DeviceStatus.OFF) || 
                        (!turnOn && deviceToControl.status == DeviceStatus.ON)) {
                        onDeviceControl(deviceToControl.id, turnOn)
                    }
                    val action = if (turnOn) "bật" else "tắt"
                    val statusText = if ((turnOn && deviceToControl.status == DeviceStatus.OFF) || 
                                        (!turnOn && deviceToControl.status == DeviceStatus.ON)) {
                        "Đã $action"
                    } else {
                        "Đã ${if (turnOn) "bật" else "tắt"}" // Thiết bị đã ở trạng thái đó rồi
                    }
                    return "$statusText ${deviceToControl.name}"
                }
            }
        }
        
        // Phân tích câu hỏi
        val questionKeywords = listOf("gi", "gì", "nao", "nào", "bao nhieu", "bao nhiêu", 
                                      "the nao", "thế nào", "la gi", "là gì")
        val hasQuestion = questionKeywords.any { normalizedMessage.contains(it) }
        
        if (hasQuestion) {
            // Câu hỏi về thiết bị đang bật
            if (normalizedMessage.contains("bat") || normalizedMessage.contains("dang")) {
                val onDevices = devices.filter { it.status == DeviceStatus.ON }
                return if (onDevices.isEmpty()) {
                    "Hiện tại không có thiết bị nào đang bật."
                } else {
                    "Có ${onDevices.size} thiết bị đang bật:\n" +
                    onDevices.joinToString("\n") { "• ${it.name} (${it.location}) - ${it.powerConsumption}W" }
                }
            }
            
            // Câu hỏi về công suất
            if (normalizedMessage.contains("cong suat") || normalizedMessage.contains("tieu thu")) {
                val totalPower = devices.filter { it.status == DeviceStatus.ON }
                    .sumOf { it.powerConsumption.toDouble() }
                return "Tổng công suất tiêu thụ hiện tại: ${String.format("%.1f", totalPower)}W"
            }
            
            // Câu hỏi về danh sách
            if (normalizedMessage.contains("danh sach") || normalizedMessage.contains("tat ca")) {
                if (devices.isEmpty()) {
                    return "Chưa có thiết bị nào trong hệ thống."
                }
                val deviceList = devices.joinToString("\n") { device ->
                    "• ${device.name} (${device.location}) - " +
                    if (device.status == DeviceStatus.ON) "Đang bật - ${device.powerConsumption}W" 
                    else "Đang tắt"
                }
                return "Danh sách tất cả thiết bị (${devices.size} thiết bị):\n$deviceList"
            }
        }
        
        return null
    }
    
    private fun findDeviceSmart(deviceName: String, devices: List<Device>): Device? {
        val normalizedName = normalizeText(deviceName)
        val searchWords = normalizedName.split(" ").filter { it.isNotEmpty() && it.length > 1 }
        
        if (searchWords.isEmpty()) return null
        
        // Tính điểm match cho mỗi thiết bị
        val deviceScores = devices.mapNotNull { device ->
            val deviceNameNorm = normalizeText(device.name)
            val locationNorm = normalizeText(device.location)
            
            var score = 0.0
            
            // Match chính xác tên thiết bị - điểm cao nhất
            if (deviceNameNorm == normalizedName) {
                score = 100.0
            }
            // Match tên thiết bị chứa toàn bộ từ khóa tìm kiếm
            else if (deviceNameNorm.contains(normalizedName)) {
                score = 80.0
            }
            // Match từ khóa chứa tên thiết bị
            else if (normalizedName.contains(deviceNameNorm)) {
                score = 70.0
            }
            // Match các từ khóa trong tên thiết bị
            else {
                val deviceWords = deviceNameNorm.split(" ").filter { it.isNotEmpty() }
                val matchingWords = searchWords.count { searchWord ->
                    deviceWords.any { deviceWord ->
                        deviceWord.contains(searchWord, ignoreCase = true) || 
                        searchWord.contains(deviceWord, ignoreCase = true)
                    }
                }
                
                if (matchingWords > 0) {
                    // Điểm dựa trên số từ khóa match
                    score = (matchingWords.toDouble() / searchWords.size) * 60.0
                    // Nếu match tất cả từ khóa, tăng điểm
                    if (matchingWords == searchWords.size) {
                        score = 75.0
                    }
                } else {
                    // Không match tên, kiểm tra location (điểm thấp hơn)
                    if (locationNorm.contains(normalizedName, ignoreCase = true) || 
                        normalizedName.contains(locationNorm, ignoreCase = true)) {
                        score = 30.0
                    } else {
                        // Không match gì cả, bỏ qua
                        return@mapNotNull null
                    }
                }
            }
            
            Pair(device, score)
        }
        
        if (deviceScores.isEmpty()) return null
        
        // Sắp xếp theo điểm giảm dần
        val sortedDevices = deviceScores.sortedByDescending { it.second }
        
        // Chỉ lấy thiết bị có điểm >= 60 (match tương đối chính xác)
        val highScoreDevices = sortedDevices.filter { it.second >= 60.0 }
        
        // Nếu có thiết bị điểm cao (>75), chỉ trả về thiết bị điểm cao nhất
        val topScore = highScoreDevices.firstOrNull()?.second
        return if (topScore != null && topScore > 75.0) {
            // Chỉ trả về thiết bị match tốt nhất
            highScoreDevices.first().first
        } else if (highScoreDevices.isNotEmpty()) {
            // Nếu có nhiều thiết bị cùng điểm, ưu tiên thiết bị có tên match chính xác hơn
            highScoreDevices.first().first
        } else {
            // Không có match tốt, trả về null
            null
        }
    }
    
    fun processWithFallbackLogic(
        userMessage: String,
        devices: List<Device>,
        onDeviceControl: (deviceId: String, turnOn: Boolean) -> Unit
    ): String {
        return try {
            val lowerMessage = userMessage.lowercase().trim()
            val normalizedMessage = normalizeText(userMessage)
            Log.d(TAG, "Using fallback logic for: $lowerMessage (normalized: $normalizedMessage)")
            
            processWithFallbackLogicInternal(userMessage, lowerMessage, normalizedMessage, devices, onDeviceControl)
        } catch (e: Exception) {
            Log.e(TAG, "Error in processWithFallbackLogic: ${e.message}", e)
            e.printStackTrace()
            "Xin lỗi, có lỗi xảy ra khi xử lý lệnh. Vui lòng thử lại với câu lệnh khác."
        }
    }
    
    private fun processWithFallbackLogicInternal(
        userMessage: String,
        lowerMessage: String,
        normalizedMessage: String,
        devices: List<Device>,
        onDeviceControl: (deviceId: String, turnOn: Boolean) -> Unit
    ): String {
        
        // Xử lý các lệnh điều khiển thiết bị cụ thể bằng regex trước (hỗ trợ cả có dấu và không dấu)
        // Sử dụng normalizedMessage để xử lý cả có dấu và không dấu
        // Tắt thiết bị cụ thể
        // QUAN TRỌNG: Chỉ tắt đúng thiết bị được yêu cầu, không tắt nhiều thiết bị
        Regex("tat\\s+(.+?)(?:\\s+trong|\\s+o|\\s+het|\\s+hết|\\s+tat|\\s+tắt|$)", RegexOption.IGNORE_CASE).find(normalizedMessage)?.let { match ->
            val deviceName = match.groupValues[1].trim()
            
            // Kiểm tra xem có phải lệnh "tắt hết" không (tránh nhầm lẫn)
            if (deviceName.contains("het") || deviceName.contains("hết") || 
                deviceName.contains("tat ca") || deviceName.contains("tất cả")) {
                // Bỏ qua, sẽ xử lý ở phần "tắt hết" bên dưới
            } else {
                val matchedDevices = findDevice(deviceName, devices)
                if (matchedDevices.isNotEmpty()) {
                    // Chỉ điều khiển thiết bị đầu tiên (match tốt nhất) nếu user chỉ yêu cầu một thiết bị
                    val deviceToControl = matchedDevices.first()
                    if (deviceToControl.status == DeviceStatus.ON) {
                        onDeviceControl(deviceToControl.id, false)
                        return "Đã tắt ${deviceToControl.name}"
                    } else {
                        return "${deviceToControl.name} đã tắt rồi."
                    }
                }
            }
        }
        
        // Bật thiết bị cụ thể
        // QUAN TRỌNG: Chỉ bật đúng thiết bị được yêu cầu, không bật nhiều thiết bị
        Regex("bat\\s+(.+?)(?:\\s+trong|\\s+o|\\s+het|\\s+hết|\\s+tat|\\s+tắt|$)", RegexOption.IGNORE_CASE).find(normalizedMessage)?.let { match ->
            val deviceName = match.groupValues[1].trim()
            
            // Kiểm tra xem có phải lệnh "bật hết" không (tránh nhầm lẫn)
            if (deviceName.contains("het") || deviceName.contains("hết") || 
                deviceName.contains("tat ca") || deviceName.contains("tất cả")) {
                // Bỏ qua, sẽ xử lý ở phần "bật hết" bên dưới
            } else {
                val matchedDevices = findDevice(deviceName, devices)
                if (matchedDevices.isNotEmpty()) {
                    // Chỉ điều khiển thiết bị đầu tiên (match tốt nhất) nếu user chỉ yêu cầu một thiết bị
                    val deviceToControl = matchedDevices.first()
                    if (deviceToControl.status == DeviceStatus.OFF) {
                        onDeviceControl(deviceToControl.id, true)
                        return "Đã bật ${deviceToControl.name}"
                    } else {
                        return "${deviceToControl.name} đã bật rồi."
                    }
                }
            }
        }
        
        // Logic fallback cải thiện - nhận diện nhiều cách hỏi hơn (hỗ trợ cả có dấu và không dấu)
        // Kiểm tra các pattern cho câu hỏi thiết bị đang bật (hỗ trợ cả có dấu và không dấu, vắn tắt)
        val isOnDevicesQuery = 
            normalizedMessage.contains("thiet bi nao dang bat") ||
            normalizedMessage.contains("thiet bi nao dang hoat dong") ||
            normalizedMessage.contains("thiet bi nao dang chay") ||
            normalizedMessage.contains("thiet bi dang bat") ||
            normalizedMessage.contains("dang bat") ||
            normalizedMessage.contains("thiet bi nao bat") ||
            normalizedMessage.contains("thiet bi bat") ||
            normalizedMessage.contains("thiet bi dang") ||
            normalizedMessage.contains("bat gi") ||
            normalizedMessage.contains("dang bat gi") ||
            normalizedMessage.contains("bat nao") ||
            normalizedMessage.contains("dang bat nao") ||
            (normalizedMessage.contains("thiet bi") && (normalizedMessage.contains("bat") || normalizedMessage.contains("dang"))) ||
            (normalizedMessage.length <= 10 && (normalizedMessage.contains("bat") || normalizedMessage == "dang"))
        
        when {
            // Thiết bị đang bật - nhiều cách hỏi
            isOnDevicesQuery -> {
                val onDevices = devices.filter { it.status == DeviceStatus.ON }
                return if (onDevices.isEmpty()) {
                    "Hiện tại không có thiết bị nào đang bật trong nhà."
                } else {
                    "Có ${onDevices.size} thiết bị đang bật:\n" +
                    onDevices.joinToString("\n") { "• ${it.name} (${it.location}) - ${it.powerConsumption}W" }
                }
            }
            // Tắt hết thiết bị - hỗ trợ cả có dấu và không dấu
            normalizedMessage.contains("tat het") || 
            normalizedMessage.contains("tắt hết") ||
            normalizedMessage.contains("tat tat ca") ||
            normalizedMessage.contains("tắt tất cả") ||
            normalizedMessage.contains("tat toan bo") ||
            normalizedMessage.contains("tắt toàn bộ") ||
            normalizedMessage == "tat" ||
            normalizedMessage == "tắt" ||
            (normalizedMessage.contains("tat") && (normalizedMessage.contains("het") || normalizedMessage.contains("tat ca"))) -> {
                val onDevices = devices.filter { it.status == DeviceStatus.ON }
                if (onDevices.isEmpty()) {
                    return "Tất cả thiết bị đã tắt rồi."
                }
                onDevices.forEach { onDeviceControl(it.id, false) }
                return "Đã tắt ${onDevices.size} thiết bị: ${onDevices.joinToString(", ") { it.name }}"
            }
            // Bật hết thiết bị - hỗ trợ cả có dấu và không dấu
            normalizedMessage.contains("bat het") || 
            normalizedMessage.contains("bật hết") ||
            normalizedMessage.contains("bat tat ca") ||
            normalizedMessage.contains("bật tất cả") ||
            normalizedMessage.contains("bat toan bo") ||
            normalizedMessage.contains("bật toàn bộ") ||
            normalizedMessage == "bat" ||
            normalizedMessage == "bật" ||
            (normalizedMessage.contains("bat") && (normalizedMessage.contains("het") || normalizedMessage.contains("tat ca"))) -> {
                val offDevices = devices.filter { it.status == DeviceStatus.OFF }
                if (offDevices.isEmpty()) {
                    return "Tất cả thiết bị đã bật rồi."
                }
                offDevices.forEach { onDeviceControl(it.id, true) }
                return "Đã bật ${offDevices.size} thiết bị: ${offDevices.joinToString(", ") { it.name }}"
            }
            // Tổng công suất - hỗ trợ cả có dấu và không dấu
            normalizedMessage.contains("tong cong suat") ||
            normalizedMessage.contains("tổng công suất") || 
            normalizedMessage.contains("cong suat") ||
            normalizedMessage.contains("công suất") ||
            normalizedMessage.contains("tieu thu") ||
            normalizedMessage.contains("tiêu thụ") ||
            normalizedMessage.contains("dien nang") ||
            normalizedMessage.contains("điện năng") -> {
                val totalPower = devices
                    .filter { it.status == DeviceStatus.ON }
                    .sumOf { it.powerConsumption.toDouble() }
                return "Tổng công suất tiêu thụ hiện tại: ${String.format("%.1f", totalPower)}W"
            }
            // Danh sách thiết bị - hỗ trợ cả có dấu và không dấu
            normalizedMessage.contains("danh sach") ||
            normalizedMessage.contains("danh sách") || 
            normalizedMessage.contains("liet ke") ||
            normalizedMessage.contains("liệt kê") ||
            normalizedMessage.contains("tat ca thiet bi") ||
            normalizedMessage.contains("tất cả thiết bị") ||
            normalizedMessage.contains("list") ||
            normalizedMessage.contains("thiet bi") && normalizedMessage.contains("tat ca") -> {
                if (devices.isEmpty()) {
                    return "Chưa có thiết bị nào trong hệ thống."
                }
                val deviceList = devices.joinToString("\n") { device ->
                    "• ${device.name} (${device.location}) - " +
                    if (device.status == DeviceStatus.ON) "Đang bật - ${device.powerConsumption}W" 
                    else "Đang tắt"
                }
                return "Danh sách tất cả thiết bị (${devices.size} thiết bị):\n$deviceList"
            }
            else -> {
                // Thử phân tích lệnh một cách thông minh hơn trước khi trả về câu trả lời mặc định
                val analyzedResponse = analyzeAndRespond(userMessage, normalizedMessage, devices, onDeviceControl)
                if (analyzedResponse != null) {
                    return analyzedResponse
                }
                
                // Nếu vẫn không hiểu, trả về câu trả lời hữu ích hơn
                val deviceList = if (devices.isNotEmpty()) {
                    "Hiện tại có ${devices.size} thiết bị: ${devices.take(5).joinToString(", ") { it.name }}${if (devices.size > 5) "..." else ""}"
                } else {
                    "Chưa có thiết bị nào trong hệ thống."
                }
                
                return "Xin chào! Tôi là Ahome. $deviceList\n\n" +
                       "Bạn có thể hỏi tôi:\n" +
                       "• \"Thiết bị nào đang bật?\" hoặc \"thiet bi nao dang bat\"\n" +
                       "• \"Tắt hết thiết bị\" hoặc \"tat het\"\n" +
                       "• \"Bật đèn phòng khách\" hoặc \"bat den phong khach\"\n" +
                       "• \"Tổng công suất\" hoặc \"tong cong suat\"\n\n" +
                       "Để sử dụng AI thông minh hơn, vui lòng kiểm tra lại cấu hình Gemini API key trong Cài đặt."
            }
        }
    }
    
    fun saveApiKey(apiKey: String) {
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        prefs.edit().putString("gemini_api_key", apiKey).apply()
    }
    
    fun getSavedApiKey(): String? {
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        return prefs.getString("gemini_api_key", null)
    }
}
