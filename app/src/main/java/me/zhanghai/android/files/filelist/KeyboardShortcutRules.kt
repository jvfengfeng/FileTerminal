package me.zhanghai.android.files.filelist

/** 文件列表外接键盘菜单快捷键护栏纯逻辑（第 174 批）。
 *  菜单项字母快捷键仅在 ActionMode 激活且不在文本输入态时才执行；搜索框展开即文本输入态，
 *  此时字母应进搜索框而不是触发刷新、全选等命令。纯函数不读视图状态，调用方注入两个布尔。 */
object KeyboardShortcutRules {

    /** 是否应把本次按键交给 ActionMode 菜单：ActionMode 激活且非文本输入态。 */
    fun shouldDispatchToActionMode(isActionModeActive: Boolean, isTextInputActive: Boolean): Boolean =
        isActionModeActive && !isTextInputActive

    /** 文本输入态判定：搜索展开即输入态（调用方以展开状态注入，纯逻辑只做取反口径）。 */
    fun isTextInputActive(isSearchExpanded: Boolean): Boolean = isSearchExpanded
}
