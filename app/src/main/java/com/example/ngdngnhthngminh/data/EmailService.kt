package com.example.ngdngnhthngminh.data

import android.content.Context
import java.util.Properties
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import javax.mail.*
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

class EmailService(private val context: Context) {
    
    // Cấu hình Gmail SMTP
    private val smtpHost = "smtp.gmail.com"
    private val smtpPort = "587"
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    
    // Lưu ý: Trong ứng dụng thực tế, nên lưu thông tin này trong file cấu hình hoặc environment variables
    // Để sử dụng, bạn cần tạo "App Password" trong Google Account
    // Bước 1: Vào Google Account Settings > Security
    // Bước 2: Bật 2-Step Verification
    // Bước 3: Tạo App Password cho "Mail"
    private val senderEmail = "phatdinh265@gmail.com"
    private val senderPassword = "xixwoesusvplrwce" // App Password từ Google (đã xóa khoảng trắng)

    fun sendWelcomeEmail(
        email: String,
        name: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        sendEmail(
            senderEmail = senderEmail,
            senderPassword = senderPassword,
            recipientEmail = email,
            subject = "Chào mừng đến với Ứng dụng Nhà Thông Minh",
            body = """
                <html>
                <body>
                    <h2>Xin chào $name!</h2>
                    <p>Cảm ơn bạn đã đăng ký tài khoản tại <strong>Ứng dụng Nhà Thông Minh</strong>.</p>
                    <p>Tài khoản của bạn đã được tạo thành công với email: <strong>$email</strong></p>
                    <p>Bạn có thể bắt đầu sử dụng ứng dụng ngay bây giờ để quản lý ngôi nhà thông minh của mình.</p>
                    <br>
                    <p>Trân trọng,<br>Đội ngũ Ứng dụng Nhà Thông Minh</p>
                </body>
                </html>
            """.trimIndent(),
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun sendPasswordResetEmail(
        email: String,
        name: String,
        tempPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        sendEmail(
            senderEmail = senderEmail,
            senderPassword = senderPassword,
            recipientEmail = email,
            subject = "Yêu cầu đặt lại mật khẩu - Ứng dụng Nhà Thông Minh",
            body = """
                <html>
                <body>
                    <h2>Xin chào $name!</h2>
                    <p>Bạn đã yêu cầu đặt lại mật khẩu cho tài khoản của mình.</p>
                    <p><strong>Mật khẩu mới tạm thời của bạn là: $tempPassword</strong></p>
                    <p>Vui lòng đăng nhập và đổi mật khẩu này ngay sau khi nhận được email.</p>
                    <p><em>Lưu ý: Mật khẩu này chỉ có hiệu lực tạm thời. Vui lòng đổi mật khẩu ngay sau khi đăng nhập.</em></p>
                    <br>
                    <p>Nếu bạn không yêu cầu đặt lại mật khẩu, vui lòng bỏ qua email này.</p>
                    <br>
                    <p>Trân trọng,<br>Đội ngũ Ứng dụng Nhà Thông Minh</p>
                </body>
                </html>
            """.trimIndent(),
            onSuccess = onSuccess,
            onError = onError
        )
    }

    fun sendPasswordChangedEmail(
        email: String,
        name: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        sendEmail(
            senderEmail = senderEmail,
            senderPassword = senderPassword,
            recipientEmail = email,
            subject = "Mật khẩu đã được thay đổi - Ứng dụng Nhà Thông Minh",
            body = """
                <html>
                <body>
                    <h2>Xin chào $name!</h2>
                    <p>Mật khẩu của tài khoản <strong>$email</strong> đã được thay đổi thành công.</p>
                    <p>Nếu bạn không thực hiện thay đổi này, vui lòng liên hệ với chúng tôi ngay lập tức.</p>
                    <br>
                    <p>Trân trọng,<br>Đội ngũ Ứng dụng Nhà Thông Minh</p>
                </body>
                </html>
            """.trimIndent(),
            onSuccess = onSuccess,
            onError = onError
        )
    }

    private fun sendEmail(
        senderEmail: String,
        senderPassword: String,
        recipientEmail: String,
        subject: String,
        body: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        executor.execute {
            try {
                val properties = Properties().apply {
                    put("mail.smtp.host", "smtp.gmail.com")
                    put("mail.smtp.port", "587")
                    put("mail.smtp.auth", "true")
                    put("mail.smtp.starttls.enable", "true")
                    put("mail.smtp.ssl.trust", "smtp.gmail.com")
                }

                val session = Session.getInstance(properties, object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication {
                        return PasswordAuthentication(senderEmail, senderPassword)
                    }
                })

                val message = MimeMessage(session).apply {
                    setFrom(InternetAddress(senderEmail))
                    setRecipient(Message.RecipientType.TO, InternetAddress(recipientEmail))
                    this.subject = subject
                    setContent(body, "text/html; charset=utf-8")
                }

                Transport.send(message)
                
                // Chạy callback trên main thread
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    onSuccess()
                }
            } catch (e: Exception) {
                val errorMessage = e.message ?: "Lỗi không xác định"
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    onError(errorMessage)
                }
            }
        }
    }
    
    fun shutdown() {
        executor.shutdown()
    }
}

