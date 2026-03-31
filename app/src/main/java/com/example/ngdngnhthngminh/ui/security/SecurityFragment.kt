package com.example.ngdngnhthngminh.ui.security

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.databinding.FragmentSecurityBinding
import com.example.ngdngnhthngminh.databinding.ItemCameraCardBinding

class SecurityFragment : Fragment() {

    private var _binding: FragmentSecurityBinding? = null
    private val binding get() = _binding!!

    private var isLocked = false

    private val cameras = listOf(
        CameraItem("Front Door", android.R.drawable.ic_menu_camera),
        CameraItem("Kitchen", android.R.drawable.ic_menu_camera),
        CameraItem("Backyard", android.R.drawable.ic_menu_camera)
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSecurityBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.cardLockDoors.setOnClickListener {
            isLocked = !isLocked
            updateLockButton()
        }

        binding.recyclerViewCameras.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = CameraAdapter(cameras) { camera ->
                // Handle camera view
            }
        }

        updateLockButton()
    }

    private fun updateLockButton() {
        if (isLocked) {
            binding.textLockDoors.text = getString(R.string.unlock_all_doors)
            binding.imageLockIcon.setImageResource(android.R.drawable.ic_lock_idle_lock)
        } else {
            binding.textLockDoors.text = getString(R.string.lock_all_doors)
            binding.imageLockIcon.setImageResource(android.R.drawable.ic_lock_lock)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    data class CameraItem(
        val name: String,
        val iconRes: Int
    )

    inner class CameraAdapter(
        private val cameras: List<CameraItem>,
        private val onViewClick: (CameraItem) -> Unit
    ) : RecyclerView.Adapter<CameraAdapter.CameraViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CameraViewHolder {
            val binding = ItemCameraCardBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return CameraViewHolder(binding)
        }

        override fun onBindViewHolder(holder: CameraViewHolder, position: Int) {
            holder.bind(cameras[position])
        }

        override fun getItemCount() = cameras.size

        inner class CameraViewHolder(
            private val binding: ItemCameraCardBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(camera: CameraItem) {
                binding.buttonView.setOnClickListener {
                    onViewClick(camera)
                }
            }
        }
    }
}



