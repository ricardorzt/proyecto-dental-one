package com.example.dentalonemovil.ui.appointments

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.example.dentalonemovil.R
import com.example.dentalonemovil.data.Appointment
import com.example.dentalonemovil.data.DentalRepository
import com.example.dentalonemovil.databinding.FragmentAppointmentsBinding
import com.example.dentalonemovil.ui.payments.CheckoutActivity
import com.example.dentalonemovil.ui.toDisplayText
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Módulo Citas: lista de "Mis citas" y acceso a agendar una nueva. */
class AppointmentsFragment : Fragment(R.layout.fragment_appointments) {

    private var _binding: FragmentAppointmentsBinding? = null
    private val binding get() = _binding!!

    private lateinit var repository: DentalRepository
    private lateinit var adapter: AppointmentAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAppointmentsBinding.bind(view)
        repository = DentalRepository(requireContext())

        adapter = AppointmentAdapter(onPay = ::openCheckout, onCancel = ::confirmCancel)
        binding.appointmentList.adapter = adapter
        binding.newAppointmentButton.setOnClickListener { openNewAppointment() }
        binding.emptyStateLink.setOnClickListener { openNewAppointment() }
    }

    // Se recarga al volver de agendar o de pagar.
    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun render() {
        val appointments = repository.appointments()
        adapter.submitList(appointments)
        binding.emptyState.isVisible = appointments.isEmpty()
        binding.appointmentList.isVisible = appointments.isNotEmpty()
    }

    private fun openNewAppointment() {
        startActivity(Intent(requireContext(), NewAppointmentActivity::class.java))
    }

    private fun openCheckout(appointment: Appointment) {
        startActivity(CheckoutActivity.intent(requireContext(), appointment.id))
    }

    private fun confirmCancel(appointment: Appointment) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.cancel_dialog_title)
            .setMessage(
                getString(
                    R.string.cancel_dialog_message,
                    appointment.service,
                    appointment.date.toDisplayText(),
                    appointment.time.toDisplayText(),
                )
            )
            .setNegativeButton(R.string.cancel_dialog_no, null)
            .setPositiveButton(R.string.cancel_dialog_yes) { _, _ ->
                repository.cancelAppointment(appointment.id)
                render()
            }
            .show()
    }
}
