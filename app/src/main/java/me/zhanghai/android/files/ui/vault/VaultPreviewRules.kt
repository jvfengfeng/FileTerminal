package me.zhanghai.android.files.ui.vault

/** 第573批：保险箱文件预览界面纯逻辑——与图片/文本预览加载状态共用口径，避免界面层散算；
 *  无 Android 依赖，界面只消费本对象结果。 */
object VaultPreviewRules {

    // 第573批：文本预览禁止复制纯逻辑——保险箱内文本预览此前以 SelectionContainer 包裹正文，
    // 长按可选文并经系统浮动工具条复制到剪贴板，保险箱明文由此离开本应用进程；但小说侧
    // ParagraphCopy.canCopy 对保险箱恒 false、保险箱笔记仅导位置清单不含摘录，口径自相矛盾。
    // 此口径恒 false 锁口径：保险箱文本不得经可选文本写入系统剪贴板，界面移除可选容器并以此口径
    // 守卫未来复制入口；标题与状态文案本体不变。
    fun textPreviewSelectable573(): Boolean = false

    // 第573批：图片预览无障碍讲解名纯逻辑——图片内容描述此前恒回 node.name（与顶部标题窗同显完整名），
    // 读屏聚焦图片只得与标题重复的文件名、图片内容无从得知；此口径回「图片预览：完整名」（长名保留扩展名截断，
    // 与预览标题 247 截断同值）。完整名仍由标题与正文区承载，此处只收口讲解名一处。
    fun imagePreviewDescription573(name: String?): String =
        "图片预览：" + me.zhanghai.android.files.library.DialogText.previewNameText(name)
}
