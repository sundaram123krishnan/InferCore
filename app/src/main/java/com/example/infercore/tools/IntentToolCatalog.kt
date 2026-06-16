package com.example.infercore.tools

import android.content.Intent
import android.provider.Settings

private const val NO_PARAMS = """{"type":"object","properties":{}}"""

val deviceIntentTools: List<IntentToolSpec> = listOf(
    IntentToolSpec(
        name = "open_wifi_settings",
        description = "Open the device Wi-Fi settings screen",
        parametersJsonSchema = NO_PARAMS,
        action = Settings.ACTION_WIFI_SETTINGS,
        successMessage = "Opened Wi-Fi settings.",
    ),
    IntentToolSpec(
        name = "open_bluetooth_settings",
        description = "Open the device Bluetooth settings screen",
        parametersJsonSchema = NO_PARAMS,
        action = Settings.ACTION_BLUETOOTH_SETTINGS,
        successMessage = "Opened Bluetooth settings.",
    ),
    IntentToolSpec(
        name = "open_display_settings",
        description = "Open the device display settings screen",
        parametersJsonSchema = NO_PARAMS,
        action = Settings.ACTION_DISPLAY_SETTINGS,
        successMessage = "Opened display settings.",
    ),
    IntentToolSpec(
        name = "open_url",
        description = "Open a web URL in the browser",
        parametersJsonSchema =
            """{"type":"object","properties":{"url":{"type":"string","description":"Full https URL"}},"required":["url"]}""",
        action = Intent.ACTION_VIEW,
        dataArg = "url",
        successMessage = "Opened the link.",
    ),
    IntentToolSpec(
        name = "dial_number",
        description = "Open the phone dialer pre-filled with a number (does not place the call)",
        parametersJsonSchema =
            """{"type":"object","properties":{"number":{"type":"string","description":"Phone number"}},"required":["number"]}""",
        action = Intent.ACTION_DIAL,
        dataArg = "number",
        dataPrefix = "tel:",
        successMessage = "Opened the dialer.",
    ),
)
