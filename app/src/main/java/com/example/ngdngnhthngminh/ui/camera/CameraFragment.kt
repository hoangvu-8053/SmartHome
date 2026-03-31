package com.example.ngdngnhthngminh.ui.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.example.ngdngnhthngminh.databinding.FragmentCameraBinding

class CameraFragment : Fragment() {
    private var _binding: FragmentCameraBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCameraBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        checkCameraPermission()

        // Mô phỏng camera view - trong ứng dụng thực tế sẽ tích hợp Camera2 API hoặc CameraX
        binding.textCameraStatus.text = "Camera đang hoạt động"
        binding.imageCameraPlaceholder.visibility = View.VISIBLE

        // Có thể thêm các nút điều khiển camera ở đây
        binding.buttonRefresh.setOnClickListener {
            refreshCameraView()
        }
    }

    private fun checkCameraPermission() {
        if (ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(Manifest.permission.CAMERA),
                CAMERA_PERMISSION_REQUEST_CODE
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == CAMERA_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                binding.textCameraStatus.text = "Camera đã được cấp quyền"
            } else {
                binding.textCameraStatus.text = "Cần quyền truy cập camera để xem"
                Toast.makeText(
                    requireContext(),
                    "Vui lòng cấp quyền camera trong cài đặt",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun refreshCameraView() {
        binding.textCameraStatus.text = "Đang làm mới camera..."
        // Mô phỏng refresh
        binding.imageCameraPlaceholder.postDelayed({
            binding.textCameraStatus.text = "Camera đang hoạt động"
        }, 1000)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val CAMERA_PERMISSION_REQUEST_CODE = 100
    }
}

