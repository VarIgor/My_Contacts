package edu.example.mycontacts.utils

import android.util.Patterns

object ValidationUtils {

    fun isValidEmail(email: String): Boolean {
        return !email.isBlank() && Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    fun isValidPhone(phone: String): Boolean {
        if (phone.isBlank()) return false
        val digits = phone.replace(Regex("[^\\d]"), "")
        return when {
            digits.length == 10 -> true
            digits.length == 11 && (digits.startsWith("7") || digits.startsWith("8")) -> true
            else -> false
        }
    }

    // #: +7 (999) 123-45-67
    fun formatPhone(phone: String): String {
        val digits = phone.replace(Regex("[^\\d]"), "")
        return when {
            digits.length == 11 && digits.startsWith("7") -> {
                "+7 (${digits.substring(1, 4)}) ${digits.substring(4, 7)}" +
                        "-${digits.substring(7, 9)}-${digits.substring(9, 11)}"
            }

            digits.length == 11 && digits.startsWith("8") -> {
                "+7 (${digits.substring(1, 4)}) ${digits.substring(4, 7)}" +
                        "-${digits.substring(7, 9)}-${digits.substring(9, 11)}"
            }

            digits.length == 10 -> {
                "+7 (${digits.substring(0,3)}) ${digits.substring(3,6)}-${digits.substring(6,8)}" +
                        "-${digits.substring(8,10)}"
            }
            else -> phone
        }
    }
}