package com.example.ngdngnhthngminh.ui.dashboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceStatus
import com.example.ngdngnhthngminh.data.DeviceType
import com.example.ngdngnhthngminh.databinding.FragmentDashboardBinding
import com.example.ngdngnhthngminh.databinding.ItemDeviceSchematicBinding

class DashboardFragment : Fragment() {
    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: DashboardViewModel
    private lateinit var deviceAdapter: DeviceBlockAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(this)[DashboardViewModel::class.java]

        deviceAdapter = DeviceBlockAdapter { device ->
            viewModel.toggleDevice(device.id)
        }

        binding.recyclerViewDevices.apply {
            layoutManager = GridLayoutManager(context, 2) // 2 cột
            adapter = deviceAdapter
            setHasFixedSize(true) // Tối ưu performance
            itemAnimator = null // Tắt animation để tránh dịch chuyển
        }

        viewModel.devices.observe(viewLifecycleOwner) { devices ->
            deviceAdapter.submitList(devices)
        }

        viewModel.totalPowerConsumption.observe(viewLifecycleOwner) { power ->
            binding.textTotalPower.text = "Tổng công suất: ${String.format("%.1f", power)} W"
        }

        viewModel.onDeviceCount.observe(viewLifecycleOwner) { count ->
            binding.textDeviceCount.text = "Thiết bị đang bật: $count"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    inner class DeviceBlockAdapter(
        private val onItemClick: (Device) -> Unit
    ) : RecyclerView.Adapter<DeviceBlockAdapter.DeviceBlockViewHolder>() {
        private var devices: List<Device> = emptyList()
        
        init {
            setHasStableIds(true) // Đảm bảo stable IDs để giữ nguyên vị trí
        }

        fun submitList(newDevices: List<Device>) {
            val oldDevices = devices.toList()
            
            // Giữ nguyên thứ tự ban đầu (không sắp xếp)
            devices = newDevices
            
            if (oldDevices.isEmpty()) {
                notifyDataSetChanged()
            } else {
                // Tạo map để tìm device theo ID
                val oldDeviceMap = oldDevices.associateBy { it.id }
                
                // Update từng item nếu status thay đổi
                newDevices.forEachIndexed { index, newDevice ->
                    val oldDevice = oldDeviceMap[newDevice.id]
                    if (oldDevice != null) {
                        // Chỉ update nếu status thay đổi
                        if (oldDevice.status != newDevice.status) {
                            notifyItemChanged(index)
                        }
                    } else if (index < oldDevices.size) {
                        // Device mới hoặc thay đổi vị trí - update toàn bộ
                        notifyItemChanged(index)
                    }
                }
            }
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceBlockViewHolder {
            val binding = ItemDeviceSchematicBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return DeviceBlockViewHolder(binding)
        }

        override fun onBindViewHolder(holder: DeviceBlockViewHolder, position: Int) {
            holder.bind(devices[position])
        }

        override fun getItemCount() = devices.size

        override fun getItemId(position: Int): Long {
            // Sử dụng stable ID dựa trên device ID để giữ nguyên vị trí
            if (position < devices.size) {
                return devices[position].id.hashCode().toLong()
            }
            return RecyclerView.NO_ID
        }
        
        override fun getItemViewType(position: Int): Int {
            // Cùng view type cho tất cả để tránh recreate view
            return 0
        }

        inner class DeviceBlockViewHolder(
            private val binding: ItemDeviceSchematicBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(device: Device) {
                // Set icon dựa trên device type
                val iconRes = when (device.type) {
                    DeviceType.LIGHT -> android.R.drawable.ic_menu_view
                    DeviceType.AIR_CONDITIONER -> android.R.drawable.ic_menu_recent_history
                    DeviceType.FAN -> android.R.drawable.ic_menu_compass
                    DeviceType.TV -> android.R.drawable.ic_menu_camera
                    DeviceType.REFRIGERATOR -> android.R.drawable.ic_menu_agenda
                    DeviceType.WASHING_MACHINE -> android.R.drawable.ic_menu_rotate
                    DeviceType.WATER_HEATER -> android.R.drawable.ic_menu_myplaces
                    DeviceType.CAMERA -> android.R.drawable.ic_menu_camera
                    DeviceType.SENSOR -> android.R.drawable.ic_menu_info_details
                    else -> android.R.drawable.ic_menu_view
                }
                binding.imageDeviceIcon.setImageResource(iconRes)

                // Set tên và vị trí
                binding.textDeviceName.text = device.name
                binding.textDeviceLocation.text = device.location

                // Set màu và trạng thái
                val (cardColor, strokeColor, statusColor, iconTint) = when (device.status) {
                    DeviceStatus.ON -> Quadruple(
                        ContextCompat.getColor(requireContext(), android.R.color.white),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark)
                    )
                    DeviceStatus.OFF -> Quadruple(
                        ContextCompat.getColor(requireContext(), android.R.color.white),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark)
                    )
                    DeviceStatus.ERROR -> Quadruple(
                        ContextCompat.getColor(requireContext(), android.R.color.white),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark)
                    )
                    DeviceStatus.SCHEDULED -> Quadruple(
                        ContextCompat.getColor(requireContext(), android.R.color.white),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_blue_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_blue_dark),
                        ContextCompat.getColor(requireContext(), android.R.color.holo_blue_dark)
                    )
                }

                binding.cardDevice.setCardBackgroundColor(cardColor)
                binding.cardDevice.strokeColor = strokeColor
                binding.viewStatusIndicator.backgroundTintList = android.content.res.ColorStateList.valueOf(statusColor)
                binding.imageDeviceIcon.setColorFilter(iconTint)

                // Click để toggle
                binding.cardDevice.setOnClickListener {
                    onItemClick(device)
                }
            }
        }
    }

    // Helper class cho Quadruple
    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}

