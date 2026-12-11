package io.legado.app.domain.model

/**
 * A reusable character bible for image generation. Fields are deliberately structured so the
 * prompt preview can show what is fixed and what is allowed to vary between illustrations.
 */
data class AiCharacterProfile(
    val id: String,
    val name: String,
    val appearance: String = "",
    val bodyAndAge: String = "",
    val hairAndFace: String = "",
    val personality: String = "",
    val defaultOutfit: String = "",
    val fixedProps: String = "",
    val referenceImageIds: List<String> = emptyList(),
    val negativeTraits: List<String> = emptyList(),
)

data class AiSceneProfile(
    val id: String,
    val name: String,
    val location: String = "",
    val timeAndWeather: String = "",
    val lighting: String = "",
    val composition: String = "",
    val continuityNotes: String = "",
)

data class AiStyleProfile(
    val id: String,
    val name: String,
    val medium: String = "",
    val palette: String = "",
    val rendering: String = "",
    val cameraLanguage: String = "",
    val fixedStyleTokens: List<String> = emptyList(),
    val negativeStyleTokens: List<String> = emptyList(),
)

data class AiImageGenerationBrief(
    val action: String,
    val composition: String = "",
    val wardrobeOverride: String = "",
    val extraConstraints: String = "",
)

data class AiImagePromptPreview(
    val positivePrompt: String,
    val negativePrompt: String,
    val fixedElements: List<String>,
    val variableElements: List<String>,
    val referenceImageIds: List<String>,
)

/**
 * Builds a deterministic, user-visible prompt from the consistency profiles.
 * It does not call a provider and never includes secrets or hidden instructions.
 */
object AiImagePromptBuilder {
    fun build(
        character: AiCharacterProfile,
        scene: AiSceneProfile,
        style: AiStyleProfile,
        brief: AiImageGenerationBrief,
    ): AiImagePromptPreview {
        val fixed = listOfNotNull(
            character.name.takeIf(String::isNotBlank)?.let { "人物身份：$it" },
            character.bodyAndAge.takeIf(String::isNotBlank)?.let { "年龄与体型：$it" },
            character.appearance.takeIf(String::isNotBlank)?.let { "外观：$it" },
            character.hairAndFace.takeIf(String::isNotBlank)?.let { "发型与面部：$it" },
            (brief.wardrobeOverride.ifBlank { character.defaultOutfit })
                .takeIf(String::isNotBlank)?.let { "服装：$it" },
            character.fixedProps.takeIf(String::isNotBlank)?.let { "固定道具：$it" },
            scene.location.takeIf(String::isNotBlank)?.let { "场景：$it" },
            scene.timeAndWeather.takeIf(String::isNotBlank)?.let { "时间与天气：$it" },
            scene.lighting.takeIf(String::isNotBlank)?.let { "光线：$it" },
            style.medium.takeIf(String::isNotBlank)?.let { "媒介：$it" },
            style.palette.takeIf(String::isNotBlank)?.let { "色彩：$it" },
            style.rendering.takeIf(String::isNotBlank)?.let { "画面质感：$it" },
            style.cameraLanguage.takeIf(String::isNotBlank)?.let { "镜头语言：$it" },
        ) + character.fixedProps.splitTokens() + style.fixedStyleTokens.clean()

        val variable = listOfNotNull(
            brief.action.takeIf(String::isNotBlank)?.let { "动作：$it" },
            brief.composition.takeIf(String::isNotBlank)?.let { "构图：$it" },
            scene.composition.takeIf(String::isNotBlank)?.let { "本次构图：$it" },
            scene.continuityNotes.takeIf(String::isNotBlank)?.let { "连续性：$it" },
            brief.extraConstraints.takeIf(String::isNotBlank)?.let { "本次约束：$it" },
            character.personality.takeIf(String::isNotBlank)?.let { "人物状态：$it" },
        )

        val negative = (character.negativeTraits + style.negativeStyleTokens)
            .clean()
            .joinToString("、")
            .ifBlank { "人物身份漂移、服装漂移、发型漂移、场景时代错误、风格不一致、低清晰度、畸形手指、重复人物" }

        return AiImagePromptPreview(
            positivePrompt = (fixed + variable).joinToString("；"),
            negativePrompt = negative,
            fixedElements = fixed,
            variableElements = variable,
            referenceImageIds = character.referenceImageIds.distinct().filter(String::isNotBlank),
        )
    }

    private fun List<String>.clean(): List<String> = map(String::trim).filter(String::isNotBlank).distinct()

    private fun String.splitTokens(): List<String> =
        split(',', '，', ';', '；', '\n').map(String::trim).filter(String::isNotBlank).distinct()
}
