package com.example.ngdngnhthngminh.ui.room

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceRepository
import com.example.ngdngnhthngminh.data.DeviceType
import com.example.ngdngnhthngminh.databinding.FragmentRoomViewBinding
import com.example.ngdngnhthngminh.databinding.ItemDeviceControlCardBinding
import kotlinx.coroutines.launch

class RoomViewFragment : Fragment() {

    private var _binding: FragmentRoomViewBinding? = null
    private val binding get() = _binding!!
    
    private val roomType: String by lazy {
        arguments?.getString("roomType") ?: "Living Room"
    }
    private lateinit var deviceRepository: DeviceRepository
    
    // Map room names từ WelcomeDashboardFragment sang location trong database
    private val roomNameToLocation = mapOf(
        "Living Room" to "Phòng khách",
        "Bedroom" to "Phòng ngủ",
        "Kitchen" to "Nhà bếp",
        "Lights" to null, // Sẽ filter theo type
        "Thermostat" to null // Sẽ filter theo type
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentRoomViewBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        deviceRepository = DeviceRepository.getInstance(requireContext())

        binding.imageBack.setOnClickListener {
            findNavController().navigateUp()
        }

        // Lấy room type từ argument
        
        // Cập nhật title và subtitle
        updateRoomTitle(roomType)
        
        // Load thiết bị theo phòng/loại
        loadDevicesForRoom(roomType)
        
        // Xử lý slider nhiệt độ (chỉ hiển thị cho phòng, không phải Lights/Thermostat)
        if (roomType != "Lights" && roomType != "Thermostat") {
            binding.sliderTemperature.addOnChangeListener { _, value, _ ->
                binding.textTemperatureValue.text = "${value.toInt()}°C"
            }
            // Set air quality text
            binding.textAirQuality.text = getString(R.string.device_air_quality) + ": " + getString(R.string.air_quality_good)
        } else {
            // Ẩn temperature và air quality cho Lights/Thermostat
            binding.cardTemperature.visibility = View.GONE
            binding.cardAirQuality.visibility = View.GONE
        }
    }
    
    private fun updateRoomTitle(roomType: String) {
        when (roomType) {
            "Living Room" -> {
                binding.textRoomViewTitle.text = getString(R.string.room_living_room)
                binding.textRoomName.text = ""
            }
            "Bedroom" -> {
                binding.textRoomViewTitle.text = getString(R.string.room_bedroom)
                binding.textRoomName.text = ""
            }
            "Kitchen" -> {
                binding.textRoomViewTitle.text = getString(R.string.room_kitchen)
                binding.textRoomName.text = ""
            }
            "Lights" -> {
                binding.textRoomViewTitle.text = getString(R.string.control_lights)
                binding.textRoomName.text = ""
            }
            "Thermostat" -> {
                binding.textRoomViewTitle.text = getString(R.string.control_thermostat)
                binding.textRoomName.text = ""
                // Hiển thị temperature slider cho Thermostat
                binding.cardTemperature.visibility = View.VISIBLE
                binding.cardAirQuality.visibility = View.GONE
            }
            else -> {
                binding.textRoomViewTitle.text = roomType
                binding.textRoomName.text = ""
            }
        }
    }
    
    private fun loadDevicesForRoom(roomType: String) {
        lifecycleScope.launch {
            val devicesLiveData = when (roomType) {
                "Lights" -> {
                    // Lấy tất cả đèn
                    deviceRepository.getDevicesByType(DeviceType.LIGHT)
                }
                "Thermostat" -> {
                    // Lấy tất cả máy lạnh (điều hòa)
                    deviceRepository.getDevicesByType(DeviceType.AIR_CONDITIONER)
                }
                else -> {
                    // Lấy thiết bị theo phòng
                    val location = roomNameToLocation[roomType] ?: roomType
                    deviceRepository.getDevicesByLocation(location)
                }
            }
            
            devicesLiveData.observe(viewLifecycleOwner) { devices ->
                binding.recyclerViewDevices.apply {
                    layoutManager = LinearLayoutManager(context)
                    adapter = DeviceAdapter(devices) { device, isChecked ->
                        // Toggle device
                        deviceRepository.toggleDevice(device.id)
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    inner class DeviceAdapter(
        private val devices: List<Device>,
        private val onToggle: (Device, Boolean) -> Unit
    ) : RecyclerView.Adapter<DeviceAdapter.DeviceViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
            val binding = ItemDeviceControlCardBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return DeviceViewHolder(binding)
        }

        override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
            holder.bind(devices[position])
        }

        override fun getItemCount() = devices.size

        inner class DeviceViewHolder(
            private val binding: ItemDeviceControlCardBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(device: Device) {
                binding.textDeviceName.text = device.name
                binding.switchDevice.isChecked = device.status == com.example.ngdngnhthngminh.data.DeviceStatus.ON
                
                binding.switchDevice.setOnCheckedChangeListener { _, isChecked ->
                    onToggle(device, isChecked)
                }
            }
        }
    }
}
