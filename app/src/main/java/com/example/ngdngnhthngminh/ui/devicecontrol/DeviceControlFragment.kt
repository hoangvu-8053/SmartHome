package com.example.ngdngnhthngminh.ui.devicecontrol

import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.NumberPicker
import android.widget.RadioButton
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceStatus
import com.example.ngdngnhthngminh.databinding.FragmentDeviceControlBinding
import com.example.ngdngnhthngminh.databinding.ItemDeviceControlBinding
import java.util.Calendar
import java.util.Date

class DeviceControlFragment : Fragment() {
    private var _binding: FragmentDeviceControlBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: DeviceControlViewModel
    private lateinit var deviceAdapter: DeviceControlAdapter
    private val countdownHandler = Handler(Looper.getMainLooper())
    private val countdownRunnable = object : Runnable {
        override fun run() {
            deviceAdapter.updateCountdowns()
            countdownHandler.postDelayed(this, 1000) // Cập nhật mỗi giây
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDeviceControlBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(this)[DeviceControlViewModel::class.java]

        deviceAdapter = DeviceControlAdapter(
            onToggleClick = { device ->
                viewModel.toggleDevice(device.id)
            },
            onScheduleClick = { device ->
                showScheduleDialog(device)
            }
        )

        binding.recyclerViewDevices.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = deviceAdapter
        }

        viewModel.devices.observe(viewLifecycleOwner) { devices ->
            deviceAdapter.submitList(devices)
        }
        
        // Bắt đầu đếm ngược
        countdownHandler.post(countdownRunnable)
    }
    
    override fun onPause() {
        super.onPause()
        // Dừng đếm ngược khi fragment pause
        countdownHandler.removeCallbacks(countdownRunnable)
    }
    
    override fun onResume() {
        super.onResume()
        // Tiếp tục đếm ngược khi fragment resume
        countdownHandler.post(countdownRunnable)
    }

    private fun showScheduleDialog(device: Device) {
        if (!isAdded || context == null) return
        
        val context = this.context ?: return
        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        val currentMinute = calendar.get(Calendar.MINUTE)
        val currentSecond = calendar.get(Calendar.SECOND)
        
        try {
            // Inflate custom layout
            val dialogView = LayoutInflater.from(context).inflate(R.layout.dialog_schedule_time, null)
            
            // Setup NumberPickers
            val hourPicker = dialogView.findViewById<NumberPicker>(R.id.numberPickerHour)
            val minutePicker = dialogView.findViewById<NumberPicker>(R.id.numberPickerMinute)
            val secondPicker = dialogView.findViewById<NumberPicker>(R.id.numberPickerSecond)
            
            hourPicker.minValue = 0
            hourPicker.maxValue = 23
            hourPicker.value = currentHour
            hourPicker.wrapSelectorWheel = false
            
            minutePicker.minValue = 0
            minutePicker.maxValue = 59
            minutePicker.value = currentMinute
            minutePicker.wrapSelectorWheel = false
            
            secondPicker.minValue = 0
            secondPicker.maxValue = 59
            secondPicker.value = currentSecond
            secondPicker.wrapSelectorWheel = false
            
            // Setup RadioButtons
            val radioTurnOn = dialogView.findViewById<RadioButton>(R.id.radioTurnOn)
            val radioTurnOff = dialogView.findViewById<RadioButton>(R.id.radioTurnOff)
            
            // Set mặc định dựa trên trạng thái hiện tại
            if (device.status == DeviceStatus.OFF) {
                radioTurnOn.isChecked = true
            } else {
                radioTurnOff.isChecked = true
            }
            
            // Tạo dialog
            val dialog = AlertDialog.Builder(context)
                .setView(dialogView)
                .setTitle("Hẹn giờ thiết bị")
                .setPositiveButton("Xác nhận") { _, _ ->
                    // Kiểm tra fragment còn alive không
                    if (!isAdded || view == null || context == null) return@setPositiveButton
                    
                    try {
                        val selectedHour = hourPicker.value
                        val selectedMinute = minutePicker.value
                        val selectedSecond = secondPicker.value
                        
                        val now = Calendar.getInstance()
                        val scheduleCalendar = Calendar.getInstance()
                        
                        // Tính thời gian hẹn giờ từ thời gian hiện tại
                        // Nếu set 00:00:06, tính là 6 giây từ bây giờ, không phải 00:00:06 ngày mai
                        val totalSeconds = selectedHour * 3600 + selectedMinute * 60 + selectedSecond
                        
                        // Set thời gian = bây giờ + số giây đã chọn
                        scheduleCalendar.timeInMillis = now.timeInMillis + (totalSeconds * 1000L)
                        scheduleCalendar.set(Calendar.MILLISECOND, 0)
                        
                        // Đảm bảo thời gian luôn trong tương lai (ít nhất 1 giây)
                        if (scheduleCalendar.timeInMillis <= now.timeInMillis) {
                            scheduleCalendar.timeInMillis = now.timeInMillis + 1000
                        }

                        val scheduleTime = scheduleCalendar.time
                        // Lấy giá trị từ RadioButton
                        val turnOn = radioTurnOn.isChecked
                        
                        // Sử dụng applicationContext để tránh memory leak và crash
                        val appContext = context.applicationContext
                        
                        // Gọi viewModel với application context để khởi động service
                        viewModel.scheduleDevice(device.id, scheduleTime, turnOn, appContext)
                        
                        // Hiển thị thông báo thành công
                        if (isAdded && context != null) {
                            android.widget.Toast.makeText(
                                context,
                                "Đã hẹn giờ ${String.format("%02d:%02d:%02d", selectedHour, selectedMinute, selectedSecond)}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        if (isAdded && context != null) {
                            android.widget.Toast.makeText(
                                context,
                                "Lỗi khi hẹn giờ: ${e.message}",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
                .setNegativeButton("Hủy", null)
                .create()
            
            dialog.show()
        } catch (e: Exception) {
            e.printStackTrace()
            if (context != null) {
                android.widget.Toast.makeText(
                    context,
                    "Lỗi khi mở hộp thoại hẹn giờ",
                    android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        countdownHandler.removeCallbacks(countdownRunnable)
        _binding = null
    }

    inner class DeviceControlAdapter(
        private val onToggleClick: (Device) -> Unit,
        private val onScheduleClick: (Device) -> Unit
    ) : RecyclerView.Adapter<DeviceControlAdapter.DeviceControlViewHolder>() {
        private var devices: List<Device> = emptyList()
        private val viewHolders = mutableListOf<DeviceControlViewHolder>()

        fun submitList(newDevices: List<Device>) {
            devices = newDevices
            notifyDataSetChanged()
        }
        
        fun updateCountdowns() {
            viewHolders.forEach { it.updateCountdown() }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceControlViewHolder {
            val binding = ItemDeviceControlBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            val holder = DeviceControlViewHolder(binding)
            viewHolders.add(holder)
            return holder
        }

        override fun onBindViewHolder(holder: DeviceControlViewHolder, position: Int) {
            holder.bind(devices[position])
        }
        
        override fun onViewRecycled(holder: DeviceControlViewHolder) {
            super.onViewRecycled(holder)
            viewHolders.remove(holder)
        }

        override fun getItemCount() = devices.size

        inner class DeviceControlViewHolder(
            private val binding: ItemDeviceControlBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            private var currentDevice: Device? = null
            
            fun bind(device: Device) {
                currentDevice = device
                binding.textDeviceName.text = device.name
                binding.textDeviceLocation.text = device.location

                val statusText = when (device.status) {
                    DeviceStatus.ON -> "Đang bật"
                    DeviceStatus.OFF -> "Đang tắt"
                    DeviceStatus.ERROR -> "Lỗi"
                    DeviceStatus.SCHEDULED -> "Đã hẹn giờ"
                }
                binding.textDeviceStatus.text = statusText
                
                // Set màu cho trạng thái: Bật = xanh, Tắt = đỏ
                val statusColor = when (device.status) {
                    DeviceStatus.ON -> android.graphics.Color.parseColor("#4CAF50") // Xanh lá
                    DeviceStatus.OFF -> android.graphics.Color.parseColor("#F44336") // Đỏ
                    DeviceStatus.ERROR -> android.graphics.Color.parseColor("#FF5722") // Đỏ cam
                    DeviceStatus.SCHEDULED -> android.graphics.Color.parseColor("#2196F3") // Xanh dương
                }
                binding.textDeviceStatus.setTextColor(statusColor)

                // Tắt listener trước khi update để tránh trigger không mong muốn
                binding.switchDevice.setOnCheckedChangeListener(null)
                binding.switchDevice.isChecked = device.status == DeviceStatus.ON
                
                // Set listener sau khi đã update
                var isUpdating = false
                binding.switchDevice.setOnCheckedChangeListener { _, isChecked ->
                    // Tránh trigger khi đang update từ code
                    if (isUpdating) return@setOnCheckedChangeListener
                    
                    // Chỉ trigger nếu state thực sự thay đổi
                    val currentStatus = device.status == DeviceStatus.ON
                    if (isChecked != currentStatus) {
                        isUpdating = true
                        onToggleClick(device)
                        // Reset flag sau một chút
                        binding.switchDevice.postDelayed({
                            isUpdating = false
                        }, 500)
                    } else {
                        // Nếu không khớp, reset lại
                        isUpdating = true
                        binding.switchDevice.isChecked = currentStatus
                        binding.switchDevice.postDelayed({
                            isUpdating = false
                        }, 100)
                    }
                }

                binding.buttonSchedule.setOnClickListener {
                    onScheduleClick(device)
                }

                updateScheduleInfo(device)
                updateCountdown()
            }
            
            fun updateCountdown() {
                currentDevice?.let { device ->
                    updateScheduleInfo(device)
                }
            }
            
            private fun updateScheduleInfo(device: Device) {
                if (device.isScheduled && device.scheduleTime != null) {
                    try {
                        val now = Calendar.getInstance()
                        val scheduleCalendar = Calendar.getInstance()
                        scheduleCalendar.time = device.scheduleTime
                        
                        // Hiển thị thời gian hẹn giờ
                        val timeFormat = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
                        val dateFormat = java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault())
                        
                        // Kiểm tra xem có phải ngày mai không
                        val isTomorrow = scheduleCalendar.get(Calendar.DAY_OF_YEAR) != now.get(Calendar.DAY_OF_YEAR) ||
                                scheduleCalendar.get(Calendar.YEAR) != now.get(Calendar.YEAR)
                        
                        val timeText = if (isTomorrow) {
                            "${dateFormat.format(device.scheduleTime)} ${timeFormat.format(device.scheduleTime)}"
                        } else {
                            timeFormat.format(device.scheduleTime)
                        }
                        
                        binding.textScheduleTime.text = "Hẹn giờ: $timeText ${if (device.scheduleTurnOn) "(Bật)" else "(Tắt)"}"
                        binding.textScheduleTime.visibility = View.VISIBLE
                        
                        // Tính đếm ngược chính xác từ bây giờ đến thời gian hẹn giờ
                        val nowMillis = now.timeInMillis
                        val scheduleMillis = scheduleCalendar.timeInMillis
                        val diffMillis = scheduleMillis - nowMillis
                        
                        if (diffMillis > 0) {
                            val totalSeconds = (diffMillis / 1000).toInt()
                            val hours = totalSeconds / 3600
                            val minutes = (totalSeconds % 3600) / 60
                            val seconds = totalSeconds % 60
                            
                            binding.textCountdown.text = "Còn lại: ${String.format("%02d:%02d:%02d", hours, minutes, seconds)}"
                            binding.textCountdown.visibility = View.VISIBLE
                        } else {
                            // Đã đến giờ hoặc quá giờ
                            binding.textCountdown.text = "Còn lại: 00:00:00"
                            binding.textCountdown.visibility = View.VISIBLE
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                        binding.textScheduleTime.visibility = View.GONE
                        binding.textCountdown.visibility = View.GONE
                    }
                } else {
                    binding.textScheduleTime.visibility = View.GONE
                    binding.textCountdown.visibility = View.GONE
                }
            }
        }
    }
}

