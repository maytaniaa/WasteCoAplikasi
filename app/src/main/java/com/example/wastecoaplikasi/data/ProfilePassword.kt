package com.example.wastecoaplikasi.data

internal fun passwordChangeError(current: String, replacement: String): String? = when {
    current.isBlank() || replacement.isBlank() -> "Password lama dan baru tidak boleh kosong."
    replacement.length < 6 -> "Password baru minimal 6 karakter."
    current == replacement -> "Password baru harus berbeda dari password lama."
    else -> null
}
