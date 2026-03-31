package com.example.ngdngnhthngminh.ui.welcome

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.R
import com.example.ngdngnhthngminh.databinding.FragmentWelcomeDashboardBinding
import com.example.ngdngnhthngminh.databinding.ItemRoomCardBinding

class WelcomeDashboardFragment : Fragment() {

    private var _binding: FragmentWelcomeDashboardBinding? = null
    private val binding get() = _binding!!

    private val rooms = listOf(
        RoomItem("Living Room", R.string.room_living_room, R.color.primary_blue, android.R.drawable.ic_menu_view),
        RoomItem("Bedroom", R.string.room_bedroom, R.color.primary_green, android.R.drawable.ic_menu_recent_history),
        RoomItem("Kitchen", R.string.room_kitchen, R.color.primary_green, android.R.drawable.ic_menu_agenda),
        RoomItem("Lights", R.string.control_lights, R.color.primary_orange, android.R.drawable.ic_menu_view),
        RoomItem("Thermostat", R.string.control_thermostat, R.color.primary_orange, android.R.drawable.ic_menu_recent_history),
        RoomItem("Security", R.string.control_security, R.color.primary_blue, android.R.drawable.ic_lock_lock)
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentWelcomeDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.recyclerViewRooms.apply {
            layoutManager = GridLayoutManager(context, 2)
            adapter = RoomAdapter(rooms) { room ->
                // Navigate to room view or control
                when (room.name) {
                    "Security" -> {
                        findNavController().navigate(R.id.nav_security)
                    }
                    else -> {
                        // Navigate to room view với argument
                        val bundle = Bundle().apply {
                            putString("roomType", room.name)
                        }
                        findNavController().navigate(R.id.nav_room_view, bundle)
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    data class RoomItem(
        val name: String,
        val nameRes: Int,
        val colorRes: Int,
        val iconRes: Int
    )

    inner class RoomAdapter(
        private val rooms: List<RoomItem>,
        private val onItemClick: (RoomItem) -> Unit
    ) : RecyclerView.Adapter<RoomAdapter.RoomViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RoomViewHolder {
            val binding = ItemRoomCardBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return RoomViewHolder(binding)
        }

        override fun onBindViewHolder(holder: RoomViewHolder, position: Int) {
            holder.bind(rooms[position])
        }

        override fun getItemCount() = rooms.size

        inner class RoomViewHolder(
            private val binding: ItemRoomCardBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(room: RoomItem) {
                binding.textRoomName.text = getString(room.nameRes)
                binding.imageRoomIcon.setImageResource(room.iconRes)
                binding.imageRoomIcon.setColorFilter(
                    ContextCompat.getColor(requireContext(), room.colorRes)
                )
                
                val cardColor = ContextCompat.getColor(requireContext(), room.colorRes)
                binding.root.setCardBackgroundColor(cardColor)
                
                binding.root.setOnClickListener {
                    onItemClick(room)
                }
            }
        }
    }
}

