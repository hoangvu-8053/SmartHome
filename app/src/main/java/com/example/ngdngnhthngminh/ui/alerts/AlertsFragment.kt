package com.example.ngdngnhthngminh.ui.alerts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.ngdngnhthngminh.data.Alert
import com.example.ngdngnhthngminh.data.AlertSeverity
import com.example.ngdngnhthngminh.data.AlertType
import com.example.ngdngnhthngminh.databinding.FragmentAlertsBinding
import com.example.ngdngnhthngminh.databinding.ItemAlertBinding
import java.text.SimpleDateFormat
import java.util.Locale

class AlertsFragment : Fragment() {
    private var _binding: FragmentAlertsBinding? = null
    private val binding get() = _binding!!
    private lateinit var viewModel: AlertsViewModel
    private lateinit var alertAdapter: AlertAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAlertsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(this)[AlertsViewModel::class.java]

        alertAdapter = AlertAdapter(
            onResolveClick = { alert ->
                viewModel.resolveAlert(alert.id)
            }
        )

        binding.recyclerViewAlerts.apply {
            layoutManager = LinearLayoutManager(context)
            adapter = alertAdapter
        }

        viewModel.alerts.observe(viewLifecycleOwner) { alerts ->
            alertAdapter.submitList(alerts)
            if (alerts.isEmpty()) {
                binding.textNoAlerts.visibility = View.VISIBLE
                binding.recyclerViewAlerts.visibility = View.GONE
            } else {
                binding.textNoAlerts.visibility = View.GONE
                binding.recyclerViewAlerts.visibility = View.VISIBLE
            }
        }

        // Nút test để mô phỏng sự cố
        binding.buttonTestFire.setOnClickListener {
            viewModel.simulateIncident(AlertType.FIRE)
        }

        binding.buttonTestShort.setOnClickListener {
            viewModel.simulateIncident(AlertType.ELECTRICAL_SHORT)
        }

        binding.buttonTestOverload.setOnClickListener {
            viewModel.simulateIncident(AlertType.OVERLOAD)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    inner class AlertAdapter(
        private val onResolveClick: (Alert) -> Unit
    ) : RecyclerView.Adapter<AlertAdapter.AlertViewHolder>() {
        private var alerts: List<Alert> = emptyList()

        fun submitList(newAlerts: List<Alert>) {
            alerts = newAlerts
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AlertViewHolder {
            val binding = ItemAlertBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return AlertViewHolder(binding)
        }

        override fun onBindViewHolder(holder: AlertViewHolder, position: Int) {
            holder.bind(alerts[position])
        }

        override fun getItemCount() = alerts.size

        inner class AlertViewHolder(
            private val binding: ItemAlertBinding
        ) : RecyclerView.ViewHolder(binding.root) {
            fun bind(alert: Alert) {
                binding.textAlertMessage.text = alert.message
                binding.textDeviceName.text = alert.deviceName ?: "Hệ thống"

                val severityText = when (alert.severity) {
                    AlertSeverity.LOW -> "Thấp"
                    AlertSeverity.MEDIUM -> "Trung bình"
                    AlertSeverity.HIGH -> "Cao"
                    AlertSeverity.CRITICAL -> "Nghiêm trọng"
                }
                binding.textSeverity.text = "Mức độ: $severityText"

                val severityColor = when (alert.severity) {
                    AlertSeverity.LOW -> android.graphics.Color.parseColor("#4CAF50")
                    AlertSeverity.MEDIUM -> android.graphics.Color.parseColor("#FF9800")
                    AlertSeverity.HIGH -> android.graphics.Color.parseColor("#F44336")
                    AlertSeverity.CRITICAL -> android.graphics.Color.parseColor("#D32F2F")
                }
                binding.textSeverity.setTextColor(severityColor)

                val timeFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
                binding.textTimestamp.text = timeFormat.format(alert.timestamp)

                if (alert.isResolved) {
                    binding.buttonResolve.visibility = View.GONE
                    binding.textResolved.visibility = View.VISIBLE
                    binding.cardAlert.alpha = 0.6f
                } else {
                    binding.buttonResolve.visibility = View.VISIBLE
                    binding.textResolved.visibility = View.GONE
                    binding.cardAlert.alpha = 1.0f
                }

                binding.buttonResolve.setOnClickListener {
                    onResolveClick(alert)
                }
            }
        }
    }
}

