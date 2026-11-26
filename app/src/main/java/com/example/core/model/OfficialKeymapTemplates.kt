package com.example.core.model

/**
 * Built-in Official Keymap templates shown in the Configs drawer ("Official Keymaps" tab),
 * inspired by the multi-preset battle royale / tactical HUD layouts.
 */
object OfficialKeymapTemplates {

    fun allTemplates(): List<KeymapProfile> = listOf(
        battleRoyaleProTemplate(),
        fpsTacticalTemplate(),
        mobaArenaTemplate(),
        minimalActionTemplate(),
    )

    private fun battleRoyaleProTemplate(): KeymapProfile = KeymapProfile(
        schemaVersion = 1,
        profileId = "official_keymap_4",
        profileName = "Official Keymap 4 — Battle Royale",
        createdAt = "2026-11-23T12:00:00Z",
        updatedAt = "2026-11-23T12:00:00Z",
        gameName = "Battle Royale Preset",
        gamePackageName = "",
        displayReference = DisplayReference("landscape", 2400, 1080, "normalized"),
        controls = listOf(
            ControlMapping("wasd", "WASD Move", ControlType.WASD_MOVEMENT, InputSourceType.KEYBOARD, "WASD", ActionType.JOYSTICK, 0.14f, 0.72f, 0.17f, 0.17f),
            ControlMapping("view_aim", "View Aim", ControlType.CAMERA_LOOK_EXPERIMENTAL, InputSourceType.MOUSE, "View", ActionType.CAMERA_LOOK_EXPERIMENTAL, 0.66f, 0.34f, 0.10f, 0.10f),
            ControlMapping("fire", "Fire", ControlType.MOUSE_BUTTON, InputSourceType.MOUSE, "Mouse-L", ActionType.MOUSE_CLICK, 0.89f, 0.74f, 0.085f, 0.085f),
            ControlMapping("scope", "Scope / Jump", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "Space", ActionType.TAP, 0.96f, 0.56f, 0.075f, 0.075f),
            ControlMapping("crouch", "Crouch", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "C", ActionType.TAP, 0.96f, 0.68f, 0.07f, 0.07f),
            ControlMapping("prone", "Prone", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "Z", ActionType.TAP, 0.96f, 0.88f, 0.07f, 0.07f),
            ControlMapping("bag", "Backpack", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "TAB", ActionType.TAP, 0.04f, 0.34f, 0.07f, 0.07f),
            ControlMapping("map", "Map", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "M", ActionType.TAP, 0.06f, 0.14f, 0.07f, 0.07f),
            ControlMapping("sprint", "Sprint", ControlType.HOLD_POINT, InputSourceType.KEYBOARD, "L-Shift", ActionType.HOLD, 0.04f, 0.46f, 0.07f, 0.07f),
            ControlMapping("free_look", "Free Look", ControlType.CAMERA_LOOK_EXPERIMENTAL, InputSourceType.KEYBOARD, "L-Alt", ActionType.CAMERA_LOOK_EXPERIMENTAL, 0.70f, 0.40f, 0.07f, 0.07f),
            ControlMapping("reload", "Reload", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "R", ActionType.TAP, 0.90f, 0.10f, 0.07f, 0.07f),
            ControlMapping("weapon_1", "Weapon 1", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "1", ActionType.TAP, 0.85f, 0.10f, 0.07f, 0.07f),
            ControlMapping("weapon_2", "Weapon 2", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "2", ActionType.TAP, 0.79f, 0.28f, 0.07f, 0.07f),
            ControlMapping("weapon_3", "Weapon 3", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "3", ActionType.TAP, 0.86f, 0.28f, 0.07f, 0.07f),
            ControlMapping("grenade", "Grenade", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "4", ActionType.TAP, 0.93f, 0.28f, 0.07f, 0.07f),
            ControlMapping("interact", "Interact", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "E", ActionType.TAP, 0.72f, 0.54f, 0.07f, 0.07f),
            ControlMapping("heal", "Medkit", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "T", ActionType.TAP, 0.05f, 0.64f, 0.07f, 0.07f),
            ControlMapping("loot_1", "Loot 1", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "F1", ActionType.TAP, 0.91f, 0.44f, 0.065f, 0.065f),
            ControlMapping("loot_2", "Loot 2", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "F2", ActionType.TAP, 0.86f, 0.44f, 0.065f, 0.065f),
            ControlMapping("loot_3", "Loot 3", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "F3", ActionType.TAP, 0.81f, 0.44f, 0.065f, 0.065f),
        ),
        notes = "Official 20-component Battle Royale layout preset.",
    )

    private fun fpsTacticalTemplate(): KeymapProfile = KeymapProfile(
        schemaVersion = 1,
        profileId = "official_keymap_3",
        profileName = "Official Keymap 3 — FPS Tactical",
        createdAt = "2026-11-23T12:00:00Z",
        updatedAt = "2026-11-23T12:00:00Z",
        gameName = "FPS Tactical Preset",
        gamePackageName = "",
        displayReference = DisplayReference("landscape", 2400, 1080, "normalized"),
        controls = listOf(
            ControlMapping("wasd", "WASD Move", ControlType.WASD_MOVEMENT, InputSourceType.KEYBOARD, "WASD", ActionType.JOYSTICK, 0.16f, 0.72f, 0.18f, 0.18f),
            ControlMapping("fire", "Primary Fire", ControlType.MOUSE_BUTTON, InputSourceType.MOUSE, "Mouse-L", ActionType.MOUSE_CLICK, 0.86f, 0.72f, 0.09f, 0.09f),
            ControlMapping("ads", "ADS Scope", ControlType.MOUSE_BUTTON, InputSourceType.MOUSE, "Mouse-R", ActionType.HOLD, 0.92f, 0.48f, 0.08f, 0.08f),
            ControlMapping("jump", "Jump", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "Space", ActionType.TAP, 0.82f, 0.56f, 0.075f, 0.075f),
            ControlMapping("crouch", "Crouch", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "C", ActionType.TAP, 0.78f, 0.80f, 0.075f, 0.075f),
            ControlMapping("reload", "Reload", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "R", ActionType.TAP, 0.74f, 0.64f, 0.075f, 0.075f),
            ControlMapping("switch", "Switch Weapon", ControlType.SCROLL_BINDING, InputSourceType.MOUSE, "Scroll", ActionType.MOUSE_SCROLL, 0.86f, 0.22f, 0.08f, 0.08f),
            ControlMapping("view", "FPS Look", ControlType.CAMERA_LOOK_EXPERIMENTAL, InputSourceType.MOUSE, "View", ActionType.CAMERA_LOOK_EXPERIMENTAL, 0.62f, 0.36f, 0.11f, 0.11f),
        ),
        notes = "Official 8-component FPS tactical preset.",
    )

    private fun mobaArenaTemplate(): KeymapProfile = KeymapProfile(
        schemaVersion = 1,
        profileId = "official_keymap_2",
        profileName = "Official Keymap 2 — MOBA Arena",
        createdAt = "2026-11-23T12:00:00Z",
        updatedAt = "2026-11-23T12:00:00Z",
        gameName = "MOBA Arena Preset",
        gamePackageName = "",
        displayReference = DisplayReference("landscape", 2400, 1080, "normalized"),
        controls = listOf(
            ControlMapping("wasd", "Move Stick", ControlType.WASD_MOVEMENT, InputSourceType.KEYBOARD, "WASD", ActionType.JOYSTICK, 0.16f, 0.74f, 0.18f, 0.18f),
            ControlMapping("attack", "Basic Attack", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "Space", ActionType.TAP, 0.88f, 0.78f, 0.09f, 0.09f),
            ControlMapping("skill_1", "Skill 1", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "Q", ActionType.TAP, 0.76f, 0.80f, 0.08f, 0.08f),
            ControlMapping("skill_2", "Skill 2", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "E", ActionType.TAP, 0.80f, 0.62f, 0.08f, 0.08f),
            ControlMapping("ult", "Ultimate", ControlType.ACTION_BUTTON, InputSourceType.KEYBOARD, "R", ActionType.TAP, 0.90f, 0.54f, 0.085f, 0.085f),
            ControlMapping("recall", "Recall", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "B", ActionType.TAP, 0.62f, 0.84f, 0.075f, 0.075f),
            ControlMapping("shop", "Item Shop", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "P", ActionType.TAP, 0.88f, 0.18f, 0.075f, 0.075f),
        ),
        notes = "Official MOBA 4-skill preset.",
    )

    private fun minimalActionTemplate(): KeymapProfile = KeymapProfile(
        schemaVersion = 1,
        profileId = "official_keymap_1",
        profileName = "Official Keymap 1 — Classic Action",
        createdAt = "2026-11-23T12:00:00Z",
        updatedAt = "2026-11-23T12:00:00Z",
        gameName = "Classic Action Preset",
        gamePackageName = "",
        displayReference = DisplayReference("landscape", 2400, 1080, "normalized"),
        controls = listOf(
            ControlMapping("wasd", "Move", ControlType.WASD_MOVEMENT, InputSourceType.KEYBOARD, "WASD", ActionType.JOYSTICK, 0.18f, 0.72f, 0.18f, 0.18f),
            ControlMapping("btn_a", "Action A", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "J", ActionType.TAP, 0.84f, 0.74f, 0.085f, 0.085f),
            ControlMapping("btn_b", "Action B", ControlType.TAP_POINT, InputSourceType.KEYBOARD, "K", ActionType.TAP, 0.92f, 0.56f, 0.085f, 0.085f),
            ControlMapping("swipe_dodge", "Dodge Swipe", ControlType.SWIPE_PATH, InputSourceType.KEYBOARD, "L-Shift", ActionType.SWIPE, 0.72f, 0.74f, 0.11f, 0.11f),
        ),
        notes = "Official minimal 4-control action preset.",
    )
}
