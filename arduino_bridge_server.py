#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Arduino Bridge Server
Service trung gian để kết nối Android app với Arduino qua COM port trên Windows

Cách sử dụng:
1. Cài đặt: pip install pyserial
2. Chạy: python arduino_bridge_server.py
3. Đảm bảo Arduino đã được kết nối và cổng COM đã được xác định
"""

import serial
import socket
import threading
import sys
import time
import queue
from typing import Optional

# Cấu hình - Tối ưu cho độ trễ thấp nhất
TCP_PORT = 8888  # Port TCP để Android app kết nối
BAUD_RATE = 9600  # Dùng 9600 (Arduino mặc định, 115200 có thể không tương thích)
TIMEOUT = 0.05  # Read timeout: 50ms (đọc phản hồi nhanh)
WRITE_TIMEOUT = 0.5  # Write timeout: 500ms (đủ thời gian để ghi vào serial)

class ArduinoBridge:
    def __init__(self, com_port: str):
        self.com_port = com_port
        self.serial_conn: Optional[serial.Serial] = None
        self.tcp_server: Optional[socket.socket] = None
        self.is_running = False
        self.serial_lock = threading.Lock()  # Lock để tránh concurrent writes
        self.last_write_time = 0
        self.min_write_interval = 0.0  # Không delay giữa các lệnh (0ms) để giảm độ trễ tối đa
        self.command_queue = queue.Queue(maxsize=100)  # Queue với maxsize để tránh queue quá lớn
        self.command_thread = None
        
    def connect_arduino(self) -> bool:
        """Kết nối với Arduino qua COM port"""
        try:
            # Đóng connection cũ nếu có
            if self.serial_conn and self.serial_conn.is_open:
                try:
                    self.serial_conn.close()
                except:
                    pass
            
            # Tạo connection mới
            self.serial_conn = serial.Serial(
                port=self.com_port,
                baudrate=BAUD_RATE,
                timeout=TIMEOUT,  # Read timeout: ngắn để đọc nhanh
                write_timeout=WRITE_TIMEOUT,  # Write timeout: dài hơn để đảm bảo ghi được
                bytesize=serial.EIGHTBITS,
                parity=serial.PARITY_NONE,
                stopbits=serial.STOPBITS_ONE
            )
            
            # Đợi Arduino khởi động và clear buffer
            time.sleep(0.2)  # Tăng lên 200ms để Arduino khởi động hoàn toàn
            
            # Clear input buffer
            if self.serial_conn.in_waiting > 0:
                self.serial_conn.reset_input_buffer()
            
            # Đọc thông báo "Arduino Ready" nếu có
            time.sleep(0.1)
            if self.serial_conn.in_waiting > 0:
                ready_msg = self.serial_conn.read(self.serial_conn.in_waiting).decode('utf-8', errors='ignore')
                print(f"📥 Arduino: {ready_msg.strip()}")
            
            print(f"✓ Đã kết nối với Arduino trên {self.com_port} (baud rate: {BAUD_RATE})")
            return True
        except serial.SerialException as e:
            print(f"✗ Lỗi kết nối COM port: {e}")
            self.serial_conn = None
            return False
        except Exception as e:
            print(f"✗ Lỗi không xác định: {e}")
            self.serial_conn = None
            return False
    
    def disconnect_arduino(self):
        """Ngắt kết nối với Arduino"""
        if self.serial_conn and self.serial_conn.is_open:
            self.serial_conn.close()
            print("✓ Đã ngắt kết nối với Arduino")
    
    def start_tcp_server(self):
        """Khởi động TCP server để nhận kết nối từ Android app"""
        try:
            self.tcp_server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
            self.tcp_server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
            # Bật TCP_NODELAY để giảm độ trễ TCP (gửi ngay không đợi buffer đầy)
            self.tcp_server.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
            self.tcp_server.bind(('0.0.0.0', TCP_PORT))
            self.tcp_server.listen(5)
            self.is_running = True
            
            # Khởi động thread xử lý command queue
            self.command_thread = threading.Thread(target=self._process_command_queue, daemon=True)
            self.command_thread.start()
            
            print(f"✓ TCP Server đang lắng nghe trên port {TCP_PORT}")
            print(f"✓ Địa chỉ IP máy tính: {self.get_local_ip()}")
            print(f"✓ Android app cần kết nối đến: {self.get_local_ip()}:{TCP_PORT}")
            print("-" * 50)
        except Exception as e:
            print(f"✗ Lỗi khởi động TCP server: {e}")
            self.is_running = False
    
    def _process_command_queue(self):
        """Xử lý command queue tuần tự - tối ưu cho tốc độ cao"""
        while self.is_running:
            try:
                # Lấy command từ queue (blocking không timeout để xử lý ngay)
                item = self.command_queue.get(block=True, timeout=None)
                if item is None:  # Signal to stop
                    break
                
                command, client_socket = item
                
                # Gửi lệnh đến Arduino ngay (không delay)
                success = self._send_to_arduino(command, client_socket)
                
                if not success and client_socket:
                    try:
                        client_socket.send(b"ERROR: Serial write failed\n")
                    except:
                        pass
                
                # Đánh dấu task done ngay để queue xử lý lệnh tiếp theo
                self.command_queue.task_done()
            except queue.Empty:
                continue
            except Exception as e:
                print(f"✗ Lỗi xử lý queue: {e}")
    
    def _send_to_arduino(self, command: str, client_socket: Optional[socket.socket] = None) -> bool:
        """Gửi lệnh đến Arduino (thread-safe)"""
        try:
            # Đảm bảo command có newline
            if not command.endswith('\n'):
                command += '\n'
            
            # Sử dụng lock để tránh concurrent writes
            with self.serial_lock:
                # Bỏ qua rate limiting để giảm độ trễ tối đa (min_write_interval = 0)
                # Chỉ giới hạn nếu thực sự cần thiết cho hardware
                
                # Kiểm tra lại connection trước khi write
                if not self.serial_conn or not self.serial_conn.is_open:
                    print(f"⚠ Serial connection đã đóng, thử kết nối lại...")
                    # Thử kết nối lại
                    if not self.connect_arduino():
                        print(f"✗ Không thể kết nối lại với Arduino")
                        return False
                
                # Không clear output buffer trước mỗi lần ghi (có thể mất lệnh đang chờ)
                # Chỉ clear khi thực sự cần thiết (khi gặp lỗi)
                
                # Gửi lệnh với retry logic
                command_bytes = command.encode('utf-8')
                bytes_written = 0
                max_retries = 2
                retry_count = 0
                
                while bytes_written == 0 and retry_count < max_retries:
                    try:
                        bytes_written = self.serial_conn.write(command_bytes)
                        self.serial_conn.flush()  # Đảm bảo dữ liệu được gửi ngay
                        self.last_write_time = time.time()
                    except serial.SerialTimeoutException:
                        retry_count += 1
                        if retry_count < max_retries:
                            # Đợi một chút rồi thử lại
                            time.sleep(0.01)
                            # Thử clear buffer và kết nối lại
                            try:
                                if self.serial_conn.is_open:
                                    self.serial_conn.reset_output_buffer()
                            except:
                                pass
                        else:
                            raise  # Ném exception nếu retry hết
                
                # Chỉ log khi cần debug (comment để tăng tốc khi gửi nhiều lệnh)
                # print(f"📤 Đã gửi {bytes_written} bytes: {command.strip()}")
                
                if bytes_written > 0:
                    # Giảm delay xuống tối thiểu (5ms) để phản hồi nhanh hơn
                    # Chỉ delay tối thiểu để đảm bảo dữ liệu được gửi
                    time.sleep(0.005)  # 5ms delay tối thiểu
                    
                    # Đọc phản hồi nhanh (không đợi lâu)
                    try:
                        # Đọc ngay nếu có dữ liệu, không đợi lâu
                        response_lines = []
                        max_wait = 0.03  # Giảm xuống 30ms để phản hồi nhanh
                        start_time = time.time()
                        
                        # Đọc ngay lần đầu
                        if self.serial_conn.in_waiting > 0:
                            data = self.serial_conn.read(self.serial_conn.in_waiting)
                            response_lines.append(data.decode('utf-8', errors='ignore'))
                            if b'\n' in data:
                                # Đã nhận đủ, không cần đợi thêm
                                pass
                        
                        # Nếu chưa có phản hồi, đợi thêm một chút (rất ngắn)
                        if not response_lines and (time.time() - start_time) < max_wait:
                            time.sleep(0.01)  # Đợi 10ms
                            if self.serial_conn.in_waiting > 0:
                                data = self.serial_conn.read(self.serial_conn.in_waiting)
                                response_lines.append(data.decode('utf-8', errors='ignore'))
                        
                        if response_lines:
                            response = ''.join(response_lines).strip()
                            # Chỉ log nếu cần debug (comment để tăng tốc)
                            # print(f"✅ Phản hồi: {response[:50]}")
                            # Gửi phản hồi về Android app ngay
                            if client_socket:
                                try:
                                    client_socket.send(response.encode('utf-8') + b'\n')
                                except:
                                    pass
                        else:
                            # Không có phản hồi, gửi OK ngay để không block
                            if client_socket:
                                try:
                                    client_socket.send(b"OK\n")
                                except:
                                    pass
                    except Exception as read_error:
                        # Lỗi đọc, vẫn gửi OK để không block
                        if client_socket:
                            try:
                                client_socket.send(b"OK\n")
                            except:
                                pass
                    return True
                else:
                    print(f"⚠ Không gửi được lệnh đến Arduino")
                    return False
                    
        except serial.SerialTimeoutException as timeout_error:
            # Timeout khi ghi - có thể do Arduino đang xử lý lệnh trước đó
            # Không log lỗi mỗi lần (quá nhiều log) - chỉ log khi cần debug
            # print(f"⚠ Timeout khi gửi lệnh: {command.strip()}")
            # Không tự động ngắt kết nối - chỉ return False để bỏ qua lệnh này
            # Connection vẫn ổn, chỉ là không gửi được lệnh này
            return False
        except serial.SerialException as serial_error:
            error_msg = str(serial_error).lower()
            # Chỉ log và reconnect nếu là lỗi nghiêm trọng (không phải timeout)
            if "timeout" not in error_msg:
                print(f"✗ Lỗi Serial: {serial_error}")
                # Chỉ reconnect nếu connection thực sự bị đóng
                if "device" in error_msg or "not open" in error_msg or "permission" in error_msg:
                    try:
                        self.disconnect_arduino()
                        time.sleep(0.1)
                        self.connect_arduino()
                    except:
                        pass
            return False
        except Exception as write_error:
            print(f"✗ Lỗi gửi lệnh: {write_error}")
            return False
    
    def get_local_ip(self) -> str:
        """Lấy địa chỉ IP local của máy tính"""
        try:
            # Kết nối tạm để lấy IP
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.connect(("8.8.8.8", 80))
            ip = s.getsockname()[0]
            s.close()
            return ip
        except:
            return "127.0.0.1"
    
    def handle_client(self, client_socket: socket.socket, address):
        """Xử lý kết nối từ Android app"""
        # Bật TCP_NODELAY cho client socket để giảm độ trễ
        client_socket.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
        print(f"✓ Android app đã kết nối từ {address}")
        
        try:
            while self.is_running:
                # Nhận lệnh từ Android app
                data = client_socket.recv(1024)
                if not data:
                    break
                
                command = data.decode('utf-8').strip()
                print(f"📨 Nhận lệnh: {command}")
                
                # Thêm command vào queue để xử lý tuần tự (không timeout để giảm độ trễ)
                try:
                    self.command_queue.put((command, client_socket), block=False)
                except queue.Full:
                    print(f"⚠ Queue đầy, bỏ qua lệnh: {command}")
                    try:
                        client_socket.send(b"ERROR: Queue full\n")
                    except:
                        pass
                    
        except socket.error as sock_error:
            print(f"✗ Lỗi socket: {sock_error}")
        except Exception as e:
            print(f"✗ Lỗi xử lý client: {e}")
        finally:
            try:
                client_socket.close()
            except:
                pass
            print(f"✗ Android app đã ngắt kết nối từ {address}")
    
    def run(self):
        """Chạy bridge server"""
        # Kết nối Arduino
        if not self.connect_arduino():
            print("\n⚠ Không thể kết nối với Arduino!")
            print("Hãy kiểm tra:")
            print("  1. Arduino đã được kết nối chưa?")
            print("  2. Cổng COM đúng chưa?")
            print("  3. Driver USB-to-Serial đã cài đặt chưa?")
            return
        
        # Khởi động TCP server
        self.start_tcp_server()
        
        if not self.is_running:
            return
        
        print("\n" + "=" * 50)
        print("🚀 Arduino Bridge Server đã sẵn sàng!")
        print("=" * 50)
        print("\nNhấn Ctrl+C để dừng server\n")
        
        try:
            while self.is_running:
                client_socket, address = self.tcp_server.accept()
                # Xử lý mỗi client trong thread riêng
                client_thread = threading.Thread(
                    target=self.handle_client,
                    args=(client_socket, address)
                )
                client_thread.daemon = True
                client_thread.start()
        except KeyboardInterrupt:
            print("\n\n⚠ Đang dừng server...")
        finally:
            self.is_running = False
            # Dừng command queue thread
            if self.command_thread:
                try:
                    self.command_queue.put(None)  # Signal to stop
                    self.command_thread.join(timeout=2.0)
                except:
                    pass
            self.disconnect_arduino()
            if self.tcp_server:
                self.tcp_server.close()
            print("✓ Server đã dừng")


def find_arduino_ports():
    """Tìm các cổng COM có thể là Arduino"""
    import serial.tools.list_ports
    
    ports = serial.tools.list_ports.comports()
    arduino_ports = []
    
    for port in ports:
        # Kiểm tra các dấu hiệu của Arduino
        description = port.description.lower()
        if any(keyword in description for keyword in ['arduino', 'ch340', 'ch341', 'ftdi', 'usb serial']):
            arduino_ports.append(port.device)
    
    return arduino_ports


def main():
    print("=" * 50)
    print("Arduino Bridge Server - Kết nối Android với Arduino")
    print("=" * 50)
    print()
    
    # Tìm cổng COM
    arduino_ports = find_arduino_ports()
    
    if not arduino_ports:
        print("⚠ Không tìm thấy Arduino tự động.")
        print("Vui lòng nhập cổng COM thủ công (ví dụ: COM3, COM15):")
        com_port = input("COM Port: ").strip()
    elif len(arduino_ports) == 1:
        com_port = arduino_ports[0]
        print(f"✓ Tìm thấy Arduino trên: {com_port}")
    else:
        print("Tìm thấy nhiều cổng COM:")
        for i, port in enumerate(arduino_ports, 1):
            print(f"  {i}. {port}")
        choice = input("Chọn cổng COM (số): ").strip()
        try:
            com_port = arduino_ports[int(choice) - 1]
        except (ValueError, IndexError):
            print("Lựa chọn không hợp lệ!")
            return
    
    print()
    
    # Khởi động bridge
    bridge = ArduinoBridge(com_port)
    bridge.run()


if __name__ == "__main__":
    try:
        main()
    except KeyboardInterrupt:
        print("\n\n✓ Đã dừng server")
        sys.exit(0)

