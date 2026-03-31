package com.example.ngdngnhthngminh.ui.chat

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ngdngnhthngminh.databinding.FragmentChatBinding

class ChatFragment : Fragment() {
    
    private var _binding: FragmentChatBinding? = null
    private val binding get() = _binding!!
    
    private lateinit var viewModel: ChatViewModel
    private lateinit var chatAdapter: ChatAdapter
    
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChatBinding.inflate(inflater, container, false)
        return binding.root
    }
    
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        viewModel = ViewModelProvider(this)[ChatViewModel::class.java]
        
        setupRecyclerView()
        setupInputField()
        observeViewModel()
    }
    
    private fun setupRecyclerView() {
        chatAdapter = ChatAdapter()
        binding.recyclerViewMessages.apply {
            layoutManager = LinearLayoutManager(context).apply {
                stackFromEnd = true
            }
            adapter = chatAdapter
        }
    }
    
    private fun setupInputField() {
        // Đảm bảo inputType hỗ trợ tiếng Việt tốt nhất
        // Chỉ dùng TYPE_CLASS_TEXT và MULTI_LINE, không có flag nào khác
        val inputType = android.text.InputType.TYPE_CLASS_TEXT or
            android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        
        binding.editTextMessage.inputType = inputType
        binding.editTextMessage.setRawInputType(inputType)
        
        // Đảm bảo không có listener nào can thiệp vào quá trình gõ
        binding.editTextMessage.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }
        
        binding.buttonSend.setOnClickListener {
            sendMessage()
        }
    }
    
    private fun sendMessage() {
        val message = binding.editTextMessage.text.toString().trim()
        if (message.isNotEmpty()) {
            viewModel.sendMessage(message)
            binding.editTextMessage.text?.clear()
        }
    }
    
    private fun observeViewModel() {
        viewModel.messages.observe(viewLifecycleOwner) { messages ->
            chatAdapter.submitList(messages)
            // Scroll to bottom
            binding.recyclerViewMessages.post {
                if (messages.isNotEmpty()) {
                    binding.recyclerViewMessages.smoothScrollToPosition(messages.size - 1)
                }
            }
        }
        
        viewModel.isProcessing.observe(viewLifecycleOwner) { isProcessing ->
            binding.buttonSend.isEnabled = !isProcessing
            binding.editTextMessage.isEnabled = !isProcessing
            if (isProcessing) {
                binding.buttonSend.text = "Đang xử lý..."
            } else {
                binding.buttonSend.text = "Gửi"
            }
        }
    }
    
    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
