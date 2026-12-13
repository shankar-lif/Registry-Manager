package com.example.core.branding

import androidx.compose.runtime.compositionLocalOf

/**
 * Centralized branding & application configuration for Sashi & Company.
 * Backed by the `app_settings` database table so updating branding in Settings
 * immediately propagates across Login, Dashboard, Navigation, Forms, Reports, and PDFs.
 */
data class BrandingConfig(
    val appName: String = DEFAULT_APP_NAME,
    val companyName: String = DEFAULT_COMPANY_NAME,
    val proprietorName: String = "Sashi & Company Admin",
    val tagline: String = "Property Deed & Land Registration Consultancy • Bihar",
    val officeAddress: String = "Patna, Bihar",
    val contactPhone: String = "",
    val contactEmail: String = "",
    val licenseNumber: String = "",
    val letterheadTitle: String = "$DEFAULT_COMPANY_NAME — $DEFAULT_APP_NAME",
    val letterheadSubtitle: String = "Property Deed & Land Registration Management • Bihar",
    val customLogoPath: String = "",
    val customDocumentCategories: List<String> = emptyList(),
    val sessionTimeoutMinutes: Int = 30,
    val enforceTwoFactorGlobally: Boolean = false
) {
    companion object {
        const val DEFAULT_APP_NAME = "Registry Manager"
        const val DEFAULT_COMPANY_NAME = "Sashi & Company"
    }
}

val LocalBranding = compositionLocalOf { BrandingConfig() }
