package com.storyverse.ai.data.ai

import com.storyverse.ai.data.db.Project

object ScriptPrompt {
    private fun promptLanguage(code: String): String = when (code) {
        "ar" -> "العربية الفصحى"
        "ar-EG" -> "العامية المصرية"
        "en" -> "English"
        else -> code
    }

    private fun promptType(code: String): String = when (code) {
        "film" -> "فيلم"
        "series" -> "مسلسل"
        "anime" -> "أنمي"
        "manhwa" -> "مانهوا"
        "ad" -> "إعلان"
        "documentary" -> "وثائقي"
        "short" -> "فيديو قصير"
        else -> code
    }

    fun buildMessages(
        project: Project,
        characterLines: List<String>,
        memoryLines: List<String>
    ): List<ApiMessage> {
        val lang = promptLanguage(project.language)

        val system = """
            أنت كاتب سكريبت محترف لـ StoryVerse AI. مهمتك كتابة سكريبت جاهز للإنتاج.
            اكتب باللغة: $lang.
            التنسيق المطلوب (نص عادي، بدون ماركداون):
            العنوان:
            اللوجلاين: (سطر واحد)
            الشخصيات: (لكل شخصية سطر: الاسم — وصف مختصر)
            المشاهد: (لكل مشهد: رقم المشهد، المكان/الزمان، وصف الحدث، والحوار إن وجد)
            اجعل المشاهد مرتبة ومتصلة، والتزم بذاكرة القصة والشخصيات لو موجودة، ولا تكتب أي شرح خارج السكريبت.
            لو كانت لغة السكريبت غير العربية فاكتب العناوين والمحتوى بنفس اللغة.
        """.trimIndent()

        val user = buildString {
            appendLine("النوع: ${promptType(project.type)}")
            appendLine("لغة السكريبت: $lang")
            appendLine("العنوان المقترح: ${project.title}")
            if (project.style.isNotBlank()) appendLine("الأسلوب: ${project.style}")
            if (project.premise.isNotBlank()) appendLine("الفكرة: ${project.premise}")
            if (characterLines.isNotEmpty()) {
                appendLine("الشخصيات الموجودة:")
                characterLines.forEach { appendLine("- $it") }
            }
            if (memoryLines.isNotEmpty()) {
                appendLine("ذاكرة القصة (التزم بها):")
                memoryLines.forEach { appendLine("- $it") }
            }
            appendLine("اكتب السكريبت الكامل الآن.")
        }

        return listOf(
            ApiMessage(role = "system", content = system),
            ApiMessage(role = "user", content = user)
        )
    }
}
