package com.vera.open.accessibility

/**
 * Clean no-op stub for the standard Play-Protect-friendly build flavor (no AccessibilityService declared).
 */
class VeraAccessibilityService {
    fun performNav(key: String): Boolean = false
    fun scroll(direction: String): Boolean = false
    fun readVisibleTextSummary(maxChars: Int = 280): String =
        "பாஸ், ஸ்கிரீன் ரீட் பண்ண optional Full Accessibility build தேவை."
    fun tapByLabel(label: String): Boolean = false

    companion object {
        val instance: VeraAccessibilityService? = null
        val isEnabled: Boolean = false
    }
}
