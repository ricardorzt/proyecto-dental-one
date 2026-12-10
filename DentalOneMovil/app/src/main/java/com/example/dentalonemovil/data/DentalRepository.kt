package com.example.dentalonemovil.data

import android.content.Context
import androidx.core.content.edit
import com.example.dentalonemovil.data.auth.session
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * Guarda citas y pagos de demostración en preferencias privadas de la cuenta activa.
 */
class DentalRepository(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("${PREFS_NAME}_${checkNotNull(session.accountId())}", Context.MODE_PRIVATE)

    // ===== Citas =====

    fun appointments(): List<Appointment> =
        readAppointments().sortedWith(compareBy<Appointment>({ it.date }, { it.time }))

    fun appointment(id: String): Appointment? = readAppointments().firstOrNull { it.id == id }

    /** Horarios ya ocupados ese día. Las citas canceladas liberan su horario. */
    fun takenTimes(date: LocalDate): Set<LocalTime> =
        readAppointments()
            .filter { it.date == date && it.status != AppointmentStatus.CANCELED }
            .map { it.time }
            .toSet()

    fun createAppointment(
        date: LocalDate,
        time: LocalTime,
        service: DentalService,
        reason: String,
    ): Appointment {
        val appointment = Appointment(
            id = UUID.randomUUID().toString(),
            date = date,
            time = time,
            service = service.name,
            price = service.price,
            reason = reason,
            status = AppointmentStatus.PAYMENT_PENDING,
        )
        saveAppointments(readAppointments() + appointment)
        return appointment
    }

    fun cancelAppointment(id: String) = updateStatus(id, AppointmentStatus.CANCELED)

    fun choosePayAtClinic(id: String) = updateStatus(id, AppointmentStatus.PENDING_CLINIC_PAYMENT)

    // ===== Pagos =====

    fun payments(): List<Payment> = readPayments().sortedByDescending { it.paidAt }

    fun payment(id: String): Payment? = readPayments().firstOrNull { it.id == id }

    /** Registra el pago con tarjeta y marca la cita como pagada. */
    fun payAppointment(appointmentId: String, cardLast4: String): Payment {
        val appointment = requireNotNull(appointment(appointmentId)) {
            "No existe la cita $appointmentId"
        }
        val payment = Payment(
            id = "DO-" + UUID.randomUUID().toString().take(8).uppercase(),
            appointmentId = appointment.id,
            concept = appointment.service,
            appointmentDate = appointment.date,
            appointmentTime = appointment.time,
            amount = appointment.price,
            cardLast4 = cardLast4,
            paidAt = System.currentTimeMillis(),
        )
        savePayments(readPayments() + payment)
        updateStatus(appointmentId, AppointmentStatus.CONFIRMED)
        return payment
    }

    // ===== Lectura / escritura en JSON =====

    private fun updateStatus(id: String, status: AppointmentStatus) {
        saveAppointments(readAppointments().map { if (it.id == id) it.copy(status = status) else it })
    }

    private fun readAppointments(): List<Appointment> =
        readArray(KEY_APPOINTMENTS).map { it.toAppointment() }

    private fun saveAppointments(appointments: List<Appointment>) =
        saveArray(KEY_APPOINTMENTS, appointments.map { it.toJson() })

    private fun readPayments(): List<Payment> =
        readArray(KEY_PAYMENTS).map { it.toPayment() }

    private fun savePayments(payments: List<Payment>) =
        saveArray(KEY_PAYMENTS, payments.map { it.toJson() })

    private fun readArray(key: String): List<JSONObject> {
        val array = JSONArray(prefs.getString(key, null) ?: return emptyList())
        return List(array.length()) { array.getJSONObject(it) }
    }

    private fun saveArray(key: String, items: List<JSONObject>) {
        prefs.edit { putString(key, JSONArray(items).toString()) }
    }

    private fun Appointment.toJson() = JSONObject()
        .put("id", id)
        .put("date", date.toString()) // YYYY-MM-DD, igual que el web
        .put("time", time.toString()) // HH:mm
        .put("service", service)
        .put("price", price)
        .put("reason", reason)
        .put("status", status.apiValue)

    private fun JSONObject.toAppointment() = Appointment(
        id = getString("id"),
        date = LocalDate.parse(getString("date")),
        time = LocalTime.parse(getString("time")),
        service = getString("service"),
        price = getDouble("price"),
        reason = getString("reason"),
        status = AppointmentStatus.fromApi(optString("status")),
    )

    private fun Payment.toJson() = JSONObject()
        .put("id", id)
        .put("appointmentId", appointmentId)
        .put("concept", concept)
        .put("appointmentDate", appointmentDate.toString())
        .put("appointmentTime", appointmentTime.toString())
        .put("amount", amount)
        .put("cardLast4", cardLast4)
        .put("paidAt", paidAt)

    private fun JSONObject.toPayment() = Payment(
        id = getString("id"),
        appointmentId = getString("appointmentId"),
        concept = getString("concept"),
        appointmentDate = LocalDate.parse(getString("appointmentDate")),
        appointmentTime = LocalTime.parse(getString("appointmentTime")),
        amount = getDouble("amount"),
        cardLast4 = getString("cardLast4"),
        paidAt = getLong("paidAt"),
    )

    private companion object {
        const val PREFS_NAME = "dental-one"
        const val KEY_APPOINTMENTS = "dental-one-appointments"
        const val KEY_PAYMENTS = "dental-one-payments"
    }
}
