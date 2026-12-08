package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.UUID

enum class GarmentType(val label: String, val fabricSpec: String) {
    TEE("Heavyweight Tee", "280 GSM Combed Cotton"),
    HOODIE("Boxy Hoodie", "460 GSM Loopback Fleece"),
    SWEATPANTS("Fleece Sweatpants", "440 GSM Heavy Fleece")
}

enum class GarmentFit(val label: String) {
    BOXY("Boxy Cut"),
    OVERSIZED("Oversized"),
    RELAXED("Relaxed")
}

enum class GarmentSizeTag(val label: String) {
    S("S"),
    M("M"),
    L("L"),
    XL("XL"),
    XXL("XXL")
}

enum class GarmentSide(val label: String) {
    FRONT("FRONT"),
    BACK("BACK")
}

enum class LayerKind {
    GRAPHIC,
    TEXT,
    IMAGE
}

enum class DecalFontStyle(val label: String) {
    DISPLAY("Display"),
    SANS("Clean Sans"),
    MONO("Tech Mono")
}

enum class DecalBadgeStyle(val label: String) {
    NONE("Plain"),
    PILL("Pill Fill"),
    OUTLINE("Box Frame")
}

enum class GraphicEmblemId(val label: String) {
    CROWN("Imperial Crown"),
    LAUREL("Crown Laurel"),
    STARBURST("Street Star"),
    MONOGRAM_CC("CC Monogram"),
    GLOBE("Wire Globe"),
    BOLT("Studio Bolt"),
    FLAME("Atelier Crest"),
    BARCODE("Drop Spec"),
    CHECKER("Finish Grid"),
    WING("Apex Wing"),
    DIAMOND("Facet Cut"),
    COMPASS("North Star")
}

enum class MarketplaceCategory(val label: String) {
    STREETWEAR("Streetwear"),
    MINIMAL("Minimal"),
    GRAPHIC("Graphic"),
    ESSENTIAL("Essential"),
    DROP("Limited Drop")
}

data class FabricColorway(
    val name: String,
    val hex: String
)

data class PrintInkColor(
    val name: String,
    val hex: String
)

object StudioPalettes {
    val fabricColorways = listOf(
        FabricColorway("Washed Onyx", "#1A1B22"),
        FabricColorway("Vintage Bone", "#EDE7DA"),
        FabricColorway("Chalk White", "#F7F6F2"),
        FabricColorway("Heather Ash", "#8B8E99"),
        FabricColorway("Royal Cobalt", "#23438E"),
        FabricColorway("Forest Moss", "#264234"),
        FabricColorway("Crimson Clay", "#99322D"),
        FabricColorway("Sunbaked Ochre", "#C68B38"),
        FabricColorway("Midnight Plum", "#3E2647"),
        FabricColorway("Sage Olive", "#6C7D68"),
        FabricColorway("Espresso", "#3D2B24"),
        FabricColorway("Acid Volt", "#B6CF44")
    )

    val printInks = listOf(
        PrintInkColor("Crown Gold", "#E2B74B"),
        PrintInkColor("Chalk Ink", "#F6F3EC"),
        PrintInkColor("Pitch Black", "#111216"),
        PrintInkColor("Crimson", "#DE4C42"),
        PrintInkColor("Electric Blue", "#4C8DF6"),
        PrintInkColor("Acid Lime", "#C8EE46"),
        PrintInkColor("Silver Foil", "#C6CBD6"),
        PrintInkColor("Burnt Coral", "#EA7C49"),
        PrintInkColor("Emerald", "#46B97D"),
        PrintInkColor("Violet Haze", "#A67DF2")
    )
}

inline fun <reified T : Enum<T>> safeEnumValueOf(raw: String, fallback: T): T {
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFF1A1B22)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val value = when (clean.length) {
            6 -> (0xFF000000L or clean.toLong(16))
            8 -> clean.toLong(16)
            else -> return fallback
        }
        Color(value)
    } catch (_: Exception) {
        fallback
    }
}

@Keep
@IgnoreExtraProperties
data class DesignLayerData(
    val layerId: String = UUID.randomUUID().toString().take(12),
    val side: String = GarmentSide.FRONT.name,
    val kind: String = LayerKind.GRAPHIC.name,
    val graphicId: String = GraphicEmblemId.CROWN.name,
    val text: String = "",
    val imageBase64: String = "",
    val fontStyle: String = DecalFontStyle.DISPLAY.name,
    val badgeStyle: String = DecalBadgeStyle.NONE.name,
    val colorHex: String = "#E2B74B",
    val x: Double = 0.5,
    val y: Double = 0.38,
    val scale: Double = 1.0,
    val rotation: Double = 0.0,
    val opacity: Double = 1.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "layerId" to layerId,
        "side" to side,
        "kind" to kind,
        "graphicId" to graphicId,
        "text" to text.take(40),
        "imageBase64" to imageBase64.take(48_000),
        "fontStyle" to fontStyle,
        "badgeStyle" to badgeStyle,
        "colorHex" to colorHex,
        "x" to x.coerceIn(0.05, 0.95),
        "y" to y.coerceIn(0.05, 0.95),
        "scale" to scale.coerceIn(0.35, 2.4),
        "rotation" to rotation.coerceIn(-180.0, 180.0),
        "opacity" to opacity.coerceIn(0.2, 1.0)
    )
}

@Keep
@IgnoreExtraProperties
data class ApparelDesign(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "Untitled Drop",
    val garmentType: String = GarmentType.TEE.name,
    val fit: String = GarmentFit.BOXY.name,
    val sizeTag: String = GarmentSizeTag.L.name,
    val garmentColorHex: String = "#1A1B22",
    val garmentColorName: String = "Washed Onyx",
    val layers: List<DesignLayerData> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedGarmentType(): GarmentType = safeEnumValueOf(garmentType, GarmentType.TEE)
    fun resolvedFit(): GarmentFit = safeEnumValueOf(fit, GarmentFit.BOXY)
    fun resolvedSizeTag(): GarmentSizeTag = safeEnumValueOf(sizeTag, GarmentSizeTag.L)

    fun toCreateMap(ownerUid: String): Map<String, Any> = mapOf(
        "userId" to ownerUid,
        "title" to title.trim().ifBlank { "Untitled Drop" }.take(60),
        "garmentType" to resolvedGarmentType().name,
        "fit" to resolvedFit().name,
        "sizeTag" to resolvedSizeTag().name,
        "garmentColorHex" to garmentColorHex,
        "garmentColorName" to garmentColorName.trim().ifBlank { "Custom" }.take(40),
        "layers" to layers.take(24).map { it.toMap() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "title" to title.trim().ifBlank { "Untitled Drop" }.take(60),
        "garmentType" to resolvedGarmentType().name,
        "fit" to resolvedFit().name,
        "sizeTag" to resolvedSizeTag().name,
        "garmentColorHex" to garmentColorHex,
        "garmentColorName" to garmentColorName.trim().ifBlank { "Custom" }.take(40),
        "layers" to layers.take(24).map { it.toMap() },
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MarketplaceTemplate(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "Studio Creator",
    val visibility: String = "PUBLIC",
    val title: String = "Untitled Template",
    val description: String = "",
    val categoryTag: String = MarketplaceCategory.STREETWEAR.name,
    val garmentType: String = GarmentType.TEE.name,
    val fit: String = GarmentFit.BOXY.name,
    val sizeTag: String = GarmentSizeTag.L.name,
    val garmentColorHex: String = "#1A1B22",
    val garmentColorName: String = "Washed Onyx",
    val layers: List<DesignLayerData> = emptyList(),
    val saveCount: Long = 0L,
    val useCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedGarmentType(): GarmentType = safeEnumValueOf(garmentType, GarmentType.TEE)
    fun resolvedFit(): GarmentFit = safeEnumValueOf(fit, GarmentFit.BOXY)
    fun resolvedSizeTag(): GarmentSizeTag = safeEnumValueOf(sizeTag, GarmentSizeTag.L)
    fun resolvedCategory(): MarketplaceCategory = safeEnumValueOf(categoryTag, MarketplaceCategory.STREETWEAR)

    fun toApparelDesign(ownerUid: String = ""): ApparelDesign = ApparelDesign(
        userId = ownerUid,
        title = title,
        garmentType = resolvedGarmentType().name,
        fit = resolvedFit().name,
        sizeTag = resolvedSizeTag().name,
        garmentColorHex = garmentColorHex,
        garmentColorName = garmentColorName,
        layers = layers
    )
}

@Keep
@IgnoreExtraProperties
data class SavedTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceTemplateId: String = "",
    val creatorName: String = "Studio Creator",
    val title: String = "Saved Template",
    val categoryTag: String = MarketplaceCategory.STREETWEAR.name,
    val garmentType: String = GarmentType.TEE.name,
    val fit: String = GarmentFit.BOXY.name,
    val sizeTag: String = GarmentSizeTag.L.name,
    val garmentColorHex: String = "#1A1B22",
    val garmentColorName: String = "Washed Onyx",
    val layers: List<DesignLayerData> = emptyList(),
    @ServerTimestamp val savedAt: Timestamp? = null
) {
    fun resolvedGarmentType(): GarmentType = safeEnumValueOf(garmentType, GarmentType.TEE)
    fun resolvedFit(): GarmentFit = safeEnumValueOf(fit, GarmentFit.BOXY)
    fun resolvedSizeTag(): GarmentSizeTag = safeEnumValueOf(sizeTag, GarmentSizeTag.L)
    fun resolvedCategory(): MarketplaceCategory = safeEnumValueOf(categoryTag, MarketplaceCategory.STREETWEAR)

    fun toApparelDesign(ownerUid: String = ""): ApparelDesign = ApparelDesign(
        userId = ownerUid,
        title = title,
        garmentType = resolvedGarmentType().name,
        fit = resolvedFit().name,
        sizeTag = resolvedSizeTag().name,
        garmentColorHex = garmentColorHex,
        garmentColorName = garmentColorName,
        layers = layers
    )
}

object LookbookPresets {
    fun createBlank(garmentType: GarmentType): ApparelDesign {
        val defaultColor = when (garmentType) {
            GarmentType.TEE -> StudioPalettes.fabricColorways[0]
            GarmentType.HOODIE -> StudioPalettes.fabricColorways[1]
            GarmentType.SWEATPANTS -> StudioPalettes.fabricColorways[0]
        }
        val defaultTitle = when (garmentType) {
            GarmentType.TEE -> "Heavyweight Tee 01"
            GarmentType.HOODIE -> "Boxy Hoodie 01"
            GarmentType.SWEATPANTS -> "Fleece Track 01"
        }
        return ApparelDesign(
            title = defaultTitle,
            garmentType = garmentType.name,
            fit = GarmentFit.BOXY.name,
            sizeTag = GarmentSizeTag.L.name,
            garmentColorHex = defaultColor.hex,
            garmentColorName = defaultColor.name,
            layers = emptyList()
        )
    }

    val starterTemplates: List<ApparelDesign> = listOf(
        ApparelDesign(
            title = "Imperial Onyx Hoodie",
            garmentType = GarmentType.HOODIE.name,
            fit = GarmentFit.OVERSIZED.name,
            sizeTag = GarmentSizeTag.L.name,
            garmentColorHex = "#1A1B22",
            garmentColorName = "Washed Onyx",
            layers = listOf(
                DesignLayerData(
                    layerId = "preset_h1",
                    side = GarmentSide.FRONT.name,
                    kind = LayerKind.GRAPHIC.name,
                    graphicId = GraphicEmblemId.CROWN.name,
                    colorHex = "#E2B74B",
                    x = 0.5,
                    y = 0.36,
                    scale = 1.15
                ),
                DesignLayerData(
                    layerId = "preset_h2",
                    side = GarmentSide.FRONT.name,
                    kind = LayerKind.TEXT.name,
                    text = "CROWN CULTURE",
                    fontStyle = DecalFontStyle.DISPLAY.name,
                    badgeStyle = DecalBadgeStyle.NONE.name,
                    colorHex = "#F6F3EC",
                    x = 0.5,
                    y = 0.50,
                    scale = 0.95
                ),
                DesignLayerData(
                    layerId = "preset_h3",
                    side = GarmentSide.BACK.name,
                    kind = LayerKind.GRAPHIC.name,
                    graphicId = GraphicEmblemId.LAUREL.name,
                    colorHex = "#E2B74B",
                    x = 0.5,
                    y = 0.42,
                    scale = 1.45
                )
            )
        ),
        ApparelDesign(
            title = "Bone Atelier Tee",
            garmentType = GarmentType.TEE.name,
            fit = GarmentFit.BOXY.name,
            sizeTag = GarmentSizeTag.M.name,
            garmentColorHex = "#EDE7DA",
            garmentColorName = "Vintage Bone",
            layers = listOf(
                DesignLayerData(
                    layerId = "preset_t1",
                    side = GarmentSide.FRONT.name,
                    kind = LayerKind.GRAPHIC.name,
                    graphicId = GraphicEmblemId.MONOGRAM_CC.name,
                    colorHex = "#111216",
                    x = 0.65,
                    y = 0.32,
                    scale = 0.72
                ),
                DesignLayerData(
                    layerId = "preset_t2",
                    side = GarmentSide.BACK.name,
                    kind = LayerKind.GRAPHIC.name,
                    graphicId = GraphicEmblemId.GLOBE.name,
                    colorHex = "#23438E",
                    x = 0.5,
                    y = 0.38,
                    scale = 1.35
                ),
                DesignLayerData(
                    layerId = "preset_t3",
                    side = GarmentSide.BACK.name,
                    kind = LayerKind.TEXT.name,
                    text = "ATELIER // 2026",
                    fontStyle = DecalFontStyle.MONO.name,
                    badgeStyle = DecalBadgeStyle.PILL.name,
                    colorHex = "#111216",
                    x = 0.5,
                    y = 0.58,
                    scale = 0.9
                )
            )
        ),
        ApparelDesign(
            title = "Cobalt Track Pant",
            garmentType = GarmentType.SWEATPANTS.name,
            fit = GarmentFit.RELAXED.name,
            sizeTag = GarmentSizeTag.L.name,
            garmentColorHex = "#23438E",
            garmentColorName = "Royal Cobalt",
            layers = listOf(
                DesignLayerData(
                    layerId = "preset_s1",
                    side = GarmentSide.FRONT.name,
                    kind = LayerKind.GRAPHIC.name,
                    graphicId = GraphicEmblemId.STARBURST.name,
                    colorHex = "#C8EE46",
                    x = 0.34,
                    y = 0.34,
                    scale = 0.78
                ),
                DesignLayerData(
                    layerId = "preset_s2",
                    side = GarmentSide.FRONT.name,
                    kind = LayerKind.TEXT.name,
                    text = "CROWN",
                    fontStyle = DecalFontStyle.DISPLAY.name,
                    badgeStyle = DecalBadgeStyle.OUTLINE.name,
                    colorHex = "#F6F3EC",
                    x = 0.66,
                    y = 0.54,
                    scale = 0.75,
                    rotation = -90.0
                )
            )
        )
    )
}
