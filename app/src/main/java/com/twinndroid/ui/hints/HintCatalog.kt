package com.twinndroid.ui.hints

import com.twinndroid.R

/** Ids of every hint. Each one has `hint_<id>_title`, `hint_<id>_body` and `hint_<id>_more` strings. */
object HintIds {
    const val HOME_LIST = "home_list"
    const val HOME_MENU = "home_menu"
    const val NEW_PICK = "new_pick"
    const val EDITOR_BUILD = "editor_build"
    const val EDITOR_TAMPER = "editor_tamper"
    const val SANDBOX_ADD = "sandbox_add"
    const val SANDBOX_RULES = "sandbox_rules"
    const val SANDBOX_SPACES = "sandbox_spaces"
    const val EXTRACT_MAIN = "extract_main"
    const val SETTINGS_APPEARANCE = "settings_appearance"
    const val SETTINGS_HELP = "settings_help"
    const val SETTINGS_WHATS_NEW = "settings_whats_new"
    const val APPEARANCE_INTRO = "appearance_intro"
}

/** The hints of each screen, in the order they show. A hint with no target on screen is skipped. */
object HintCatalog {
    private fun hint(id: String, title: Int, body: Int, more: Int) = Hint(id, title, body, more)

    val home = listOf(
        hint(HintIds.HOME_LIST, R.string.hint_home_list_title, R.string.hint_home_list_body, R.string.hint_home_list_more),
        hint(HintIds.HOME_MENU, R.string.hint_home_menu_title, R.string.hint_home_menu_body, R.string.hint_home_menu_more),
    )
    val newPick = hint(HintIds.NEW_PICK, R.string.hint_new_pick_title, R.string.hint_new_pick_body, R.string.hint_new_pick_more)
    val editor = listOf(
        hint(HintIds.EDITOR_TAMPER, R.string.hint_editor_tamper_title, R.string.hint_editor_tamper_body, R.string.hint_editor_tamper_more),
        hint(HintIds.EDITOR_BUILD, R.string.hint_editor_build_title, R.string.hint_editor_build_body, R.string.hint_editor_build_more),
    )
    val sandbox = listOf(
        hint(HintIds.SANDBOX_ADD, R.string.hint_sandbox_add_title, R.string.hint_sandbox_add_body, R.string.hint_sandbox_add_more),
        hint(HintIds.SANDBOX_RULES, R.string.hint_sandbox_rules_title, R.string.hint_sandbox_rules_body, R.string.hint_sandbox_rules_more),
        hint(HintIds.SANDBOX_SPACES, R.string.hint_sandbox_spaces_title, R.string.hint_sandbox_spaces_body, R.string.hint_sandbox_spaces_more),
    )
    val extractMain = hint(HintIds.EXTRACT_MAIN, R.string.hint_extract_main_title, R.string.hint_extract_main_body, R.string.hint_extract_main_more)
    val settings = listOf(
        hint(HintIds.SETTINGS_APPEARANCE, R.string.hint_settings_appearance_title, R.string.hint_settings_appearance_body, R.string.hint_settings_appearance_more),
        hint(HintIds.SETTINGS_HELP, R.string.hint_settings_help_title, R.string.hint_settings_help_body, R.string.hint_settings_help_more),
        hint(HintIds.SETTINGS_WHATS_NEW, R.string.hint_settings_whats_new_title, R.string.hint_settings_whats_new_body, R.string.hint_settings_whats_new_more),
    )
    /** Its target arrives with the opening animation control. */
    val appearanceIntro = hint(HintIds.APPEARANCE_INTRO, R.string.hint_appearance_intro_title, R.string.hint_appearance_intro_body, R.string.hint_appearance_intro_more)

    /** Every hint, for checking that all of them have their strings. */
    val all: List<Hint> = home + newPick + editor + sandbox + extractMain + settings + appearanceIntro
}
