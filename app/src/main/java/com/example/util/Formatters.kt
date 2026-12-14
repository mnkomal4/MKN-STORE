package com.example.util

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val currencyFormatter = DecimalFormat("#,##0.##")
private val exactCurrencyFormatter = DecimalFormat("#,##0.00")
private val dateTimeFormatter = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
private val dateOnlyFormatter = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

fun formatCurrency(amount: Double, forceDecimals: Boolean = false): String {
    val safe = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
    val hasFraction = abs(safe - safe.toLong()) > 0.004
    val formatted = if (forceDecimals || hasFraction) {
        exactCurrencyFormatter.format(safe)
    } else {
        currencyFormatter.format(safe)
    }
    return "₹$formatted"
}

fun formatQty(qty: Double): String {
    val safe = if (qty.isNaN() || qty.isInfinite()) 0.0 else qty
    return if (abs(safe - safe.toLong()) < 0.001) {
        safe.toLong().toString()
    } else {
        DecimalFormat("0.##").format(safe)
    }
}

fun formatDateTime(millis: Long): String = dateTimeFormatter.format(Date(millis))

fun formatDateOnly(millis: Long): String = dateOnlyFormatter.format(Date(millis))

fun buildUpiPaymentUri(
    upiId: String,
    payeeName: String,
    amount: Double,
    invoiceNumber: String
): String {
    val cleanUpi = upiId.trim().ifBlank { "mknstore@upi" }
    val cleanName = android.net.Uri.encode(payeeName.ifBlank { "MKN PROVISION STORE" })
    val formattedAmt = String.format(Locale.US, "%.2f", amount.coerceAtLeast(0.0))
    val note = android.net.Uri.encode("Bill $invoiceNumber - MKN PROVISION STORE")
    return "upi://pay?pa=$cleanUpi&pn=$cleanName&am=$formattedAmt&cu=INR&tn=$note"
}
