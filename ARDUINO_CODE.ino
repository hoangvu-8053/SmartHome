/*
 * Code Arduino Uno cho ứng dụng nhà thông minh
 * Kết nối với Android qua USB Serial (COM15)
 * 
 * Chức năng:
 * - Nhận lệnh từ Android app
 * - Điều khiển các chân pin 4-13 (HIGH/LOW)
 * - Format lệnh: "PIN:STATE\n" (ví dụ: "4:HIGH\n" hoặc "4:LOW\n")
 */

// Định nghĩa các chân pin (4-13)
const int PIN_START = 4;
const int PIN_END = 13;
const int NUM_PINS = PIN_END - PIN_START + 1;

// Buffer để đọc dữ liệu từ Serial
String inputString = "";
boolean stringComplete = false;

void setup() {
  // Khởi tạo Serial với baud rate 9600
  Serial.begin(9600);
  
  // Thiết lập các chân pin 4-13 là OUTPUT
  for (int pin = PIN_START; pin <= PIN_END; pin++) {
    pinMode(pin, OUTPUT);
    digitalWrite(pin, LOW); // Mặc định tất cả đều tắt
  }
  
  // Dành bộ nhớ cho inputString
  inputString.reserve(200);
  
  // Gửi thông báo sẵn sàng
  Serial.println("Arduino Ready");
}

void loop() {
  // Đọc dữ liệu từ Serial
  if (stringComplete) {
    // Xử lý lệnh
    processCommand(inputString);
    
    // Reset biến
    inputString = "";
    stringComplete = false;
  }
}

/*
 * Hàm xử lý dữ liệu từ Serial
 */
void serialEvent() {
  while (Serial.available()) {
    char inChar = (char)Serial.read();
    
    if (inChar == '\n') {
      stringComplete = true;
    } else {
      inputString += inChar;
    }
  }
}

/*
 * Xử lý lệnh nhận được
 * Format: "PIN:STATE" (ví dụ: "4:HIGH" hoặc "7:LOW")
 */
void processCommand(String command) {
  // Tìm vị trí dấu ":"
  int colonIndex = command.indexOf(':');
  
  if (colonIndex == -1) {
    Serial.println("ERROR: Invalid format");
    return;
  }
  
  // Tách pin và state
  String pinStr = command.substring(0, colonIndex);
  String stateStr = command.substring(colonIndex + 1);
  
  // Chuyển đổi pin thành số
  int pin = pinStr.toInt();
  
  // Kiểm tra pin hợp lệ (4-13)
  if (pin < PIN_START || pin > PIN_END) {
    Serial.println("ERROR: Pin out of range");
    return;
  }
  
  // Xử lý lệnh HIGH hoặc LOW
  if (stateStr.equalsIgnoreCase("HIGH")) {
    digitalWrite(pin, HIGH);
    Serial.print("OK: Pin ");
    Serial.print(pin);
    Serial.println(" set to HIGH");
  } else if (stateStr.equalsIgnoreCase("LOW")) {
    digitalWrite(pin, LOW);
    Serial.print("OK: Pin ");
    Serial.print(pin);
    Serial.println(" set to LOW");
  } else {
    Serial.println("ERROR: Invalid state (must be HIGH or LOW)");
  }
}






