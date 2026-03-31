package com.example.ngdngnhthngminh.ui.chat

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.databinding.ItemChatMessageBinding
import java.text.SimpleDateFormat
import java.util.*

class ChatAdapter : ListAdapter<ChatMessage, ChatAdapter.MessageViewHolder>(MessageDiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MessageViewHolder {
        val binding = ItemChatMessageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return MessageViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: MessageViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    class MessageViewHolder(
        private val binding: ItemChatMessageBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        
        fun bind(message: ChatMessage) {
            // Đảm bảo text được hiển thị đầy đủ
            binding.textMessage.text = message.text
            binding.textMessage.maxLines = Integer.MAX_VALUE
            binding.textMessage.ellipsize = null
            binding.textTime.text = timeFormat.format(message.timestamp)
            
            // Đảm bảo CardView có thể hiển thị text dài
            // maxWidth được set trong XML (300dp), đủ cho hầu hết tin nhắn
            
            if (message.isUser) {
                // User message - align right
                val layoutParams = binding.root.layoutParams as android.view.ViewGroup.MarginLayoutParams
                layoutParams.setMargins(40, 0, 8, 0)
                binding.root.layoutParams = layoutParams
                binding.root.gravity = android.view.Gravity.END
                
                binding.cardMessage.setCardBackgroundColor(
                    binding.root.context.getColor(com.example.ngdngnhthngminh.R.color.primary_blue)
                )
                binding.textMessage.setTextColor(
                    binding.root.context.getColor(android.R.color.white)
                )
                binding.textTime.setTextColor(
                    binding.root.context.getColor(android.R.color.white)
                )
                binding.cardMessage.cardElevation = 4f
            } else {
                // AI message - align left
                val layoutParams = binding.root.layoutParams as android.view.ViewGroup.MarginLayoutParams
                layoutParams.setMargins(8, 0, 40, 0)
                binding.root.layoutParams = layoutParams
                binding.root.gravity = android.view.Gravity.START
                
                binding.cardMessage.setCardBackgroundColor(
                    binding.root.context.getColor(android.R.color.white)
                )
                binding.textMessage.setTextColor(
                    binding.root.context.getColor(com.example.ngdngnhthngminh.R.color.text_primary)
                )
                binding.textTime.setTextColor(
                    binding.root.context.getColor(com.example.ngdngnhthngminh.R.color.text_secondary)
                )
                binding.cardMessage.cardElevation = 2f
            }
        }
    }
    
    class MessageDiffCallback : DiffUtil.ItemCallback<ChatMessage>() {
        override fun areItemsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem.id == newItem.id
        }
        
        override fun areContentsTheSame(oldItem: ChatMessage, newItem: ChatMessage): Boolean {
            return oldItem == newItem
        }
    }
}
