package com.example.ngdngnhthngminh.ui.devicemanagement

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.data.Device
import com.example.ngdngnhthngminh.data.DeviceStatus
import com.example.ngdngnhthngminh.data.DeviceType
import com.example.ngdngnhthngminh.databinding.DialogAddEditDeviceBinding
import com.example.ngdngnhthngminh.databinding.FragmentDeviceManagementBinding
import com.example.ngdngnhthngminh.databinding.ItemDeviceManagementBinding
import java.util.Date
import java.util.UUID

class DeviceManagementFragment : Fragment() {

    private var _binding: FragmentDeviceManagementBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: DeviceManagementViewModel
    private lateinit var deviceAdapter: DeviceManagementAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDeviceManagementBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(this)[DeviceManagementViewModel::class.java]

        deviceAdapter = DeviceManagementAdapter(
            onEditClick = { device ->
                showAddEditDeviceDialog(device)
            },
            onDeleteClick = { device ->
                showDeleteConfirmDialog(device)
            }
        )

        binding.recyclerViewDevices.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = deviceAdapter
        }

        viewModel.devices.observe(viewLifecycleOwner) { devices ->
            deviceAdapter.submitList(devices)
        }

        binding.fabAddDevice.setOnClickListener {
            showAddEditDeviceDialog(null)
        }
    }

    private fun showAddEditDeviceDialog(device: Device?) {
        val dialogBinding = DialogAddEditDeviceBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle(if (device == null) "Thêm thiết bị" else "Sửa thiết bị")
            .setView(dialogBinding.root)
            .setPositiveButton("Lưu", null)
            .setNegativeButton("Hủy", null)
            .create()

        // Setup device types spinner
        val deviceTypes = DeviceType.values().map { it.name }
        val typeAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, deviceTypes)
        typeAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        dialogBinding.spinnerDeviceType.adapter = typeAdapter

        // Setup locations spinner
        val locations = listOf("Phòng khách", "Phòng ngủ", "Nhà bếp", "Phòng tắm", "Phòng giặt", "Cửa trước", "Cửa sau", "Sân vườn")
        val locationAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, locations)
        locationAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        dialogBinding.spinnerLocation.adapter = locationAdapter

        // Setup Arduino pin spinner (4-13)
        val pins = (4..13).map { it.toString() }
        val pinAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, pins)
        pinAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        dialogBinding.spinnerArduinoPin.adapter = pinAdapter

        // Fill data if editing
        if (device != null) {
            dialogBinding.editTextDeviceName.setText(device.name)
            val typeIndex = deviceTypes.indexOf(device.type.name)
            if (typeIndex >= 0) dialogBinding.spinnerDeviceType.setSelection(typeIndex)
            val locationIndex = locations.indexOf(device.location)
            if (locationIndex >= 0) dialogBinding.spinnerLocation.setSelection(locationIndex)
            dialogBinding.editTextPowerConsumption.setText(device.powerConsumption.toString())
            device.arduinoPin?.let { pin ->
                val pinIndex = pins.indexOf(pin.toString())
                if (pinIndex >= 0) dialogBinding.spinnerArduinoPin.setSelection(pinIndex)
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = dialogBinding.editTextDeviceName.text.toString().trim()
                val powerText = dialogBinding.editTextPowerConsumption.text.toString().trim()
                
                if (name.isEmpty()) {
                    Toast.makeText(requireContext(), "Vui lòng nhập tên thiết bị", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val power = try {
                    powerText.toFloatOrNull() ?: 0f
                } catch (e: Exception) {
                    0f
                }

                val selectedType = DeviceType.valueOf(deviceTypes[dialogBinding.spinnerDeviceType.selectedItemPosition])
                val selectedLocation = locations[dialogBinding.spinnerLocation.selectedItemPosition]
                val selectedPin = pins[dialogBinding.spinnerArduinoPin.selectedItemPosition].toInt()

                val deviceToSave = if (device == null) {
                    // Add new device
                    Device(
                        id = UUID.randomUUID().toString(),
                        name = name,
                        type = selectedType,
                        status = DeviceStatus.OFF,
                        location = selectedLocation,
                        powerConsumption = power,
                        arduinoPin = selectedPin,
                        lastUpdate = Date()
                    )
                } else {
                    // Update existing device
                    device.copy(
                        name = name,
                        type = selectedType,
                        location = selectedLocation,
                        powerConsumption = power,
                        arduinoPin = selectedPin,
                        lastUpdate = Date()
                    )
                }

                if (device == null) {
                    viewModel.addDevice(deviceToSave)
                    Toast.makeText(requireContext(), "Đã thêm thiết bị", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.updateDevice(deviceToSave)
                    Toast.makeText(requireContext(), "Đã cập nhật thiết bị", Toast.LENGTH_SHORT).show()
                }

                dialog.dismiss()
            }
        }

        dialog.show()
    }

    private fun showDeleteConfirmDialog(device: Device) {
        AlertDialog.Builder(requireContext())
            .setTitle("Xóa thiết bị")
            .setMessage("Bạn có chắc chắn muốn xóa thiết bị '${device.name}'?")
            .setPositiveButton("Xóa") { _, _ ->
                viewModel.deleteDevice(device.id)
                Toast.makeText(requireContext(), "Đã xóa thiết bị", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    inner class DeviceManagementAdapter(
        private val onEditClick: (Device) -> Unit,
        private val onDeleteClick: (Device) -> Unit
    ) : RecyclerView.Adapter<DeviceManagementAdapter.DeviceViewHolder>() {

        private var devices: List<Device> = emptyList()

        fun submitList(newDevices: List<Device>) {
            devices = newDevices
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
            val binding = ItemDeviceManagementBinding.inflate(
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
            private val binding: ItemDeviceManagementBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(device: Device) {
                binding.textDeviceName.text = device.name
                binding.textDeviceType.text = device.type.name
                binding.textDeviceLocation.text = device.location
                binding.textArduinoPin.text = "Pin: ${device.arduinoPin ?: "Chưa cấu hình"}"
                binding.textPowerConsumption.text = "${device.powerConsumption}W"

                binding.buttonEdit.setOnClickListener {
                    onEditClick(device)
                }

                binding.buttonDelete.setOnClickListener {
                    onDeleteClick(device)
                }
            }
        }
    }
}



