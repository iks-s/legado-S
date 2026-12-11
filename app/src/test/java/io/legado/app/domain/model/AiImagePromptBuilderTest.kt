package io.legado.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiImagePromptBuilderTest {
    @Test
    fun `keeps character wardrobe scene and style stable while exposing action as variable`() {
        val preview = AiImagePromptBuilder.build(
            character = AiCharacterProfile(
                id = "lin",
                name = "林澈",
                bodyAndAge = "24岁，修长体型",
                appearance = "冷白皮",
                hairAndFace = "黑色长发，左眉有疤",
                defaultOutfit = "深蓝长风衣",
                fixedProps = "银色怀表",
                referenceImageIds = listOf("ref-1", "ref-1"),
            ),
            scene = AiSceneProfile(
                id = "station",
                name = "旧车站",
                location = "雨夜的旧车站月台",
                timeAndWeather = "深夜，大雨",
                lighting = "冷色顶灯和车灯逆光",
            ),
            style = AiStyleProfile(
                id = "ink",
                name = "电影感插画",
                medium = "电影感数字插画",
                palette = "低饱和蓝灰色",
                fixedStyleTokens = listOf("统一角色设计", "统一服装细节"),
            ),
            brief = AiImageGenerationBrief(action = "回头看向远处的列车", composition = "中景侧面构图"),
        )

        assertTrue(preview.positivePrompt.contains("服装：深蓝长风衣"))
        assertTrue(preview.positivePrompt.contains("动作：回头看向远处的列车"))
        assertTrue(preview.fixedElements.any { it.contains("场景：雨夜的旧车站月台") })
        assertTrue(preview.variableElements.any { it.contains("动作：") })
        assertTrue(preview.negativePrompt.contains("服装漂移"))
        assertEquals(listOf("ref-1"), preview.referenceImageIds)
    }

    @Test
    fun `wardrobe override does not mutate the character profile`() {
        val character = AiCharacterProfile(id = "a", name = "A", defaultOutfit = "白衬衫")
        val preview = AiImagePromptBuilder.build(
            character = character,
            scene = AiSceneProfile(id = "s", name = "S"),
            style = AiStyleProfile(id = "x", name = "X"),
            brief = AiImageGenerationBrief(action = "站立", wardrobeOverride = "黑色礼服"),
        )

        assertTrue(preview.positivePrompt.contains("服装：黑色礼服"))
        assertEquals("白衬衫", character.defaultOutfit)
    }
}
