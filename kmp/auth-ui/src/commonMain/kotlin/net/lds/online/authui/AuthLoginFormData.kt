package net.lds.online.authui

/** Product-agnostic login form fields for [AuthLoginScreen]. */
data class AuthLoginFormData(
    val login: String = "",
    val password: String = "",
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val sessionIdPreview: String? = null,
)
