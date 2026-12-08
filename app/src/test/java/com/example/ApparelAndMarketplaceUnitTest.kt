package com.example

import com.example.model.DesignLayerData
import com.example.model.GarmentFit
import com.example.model.GarmentSide
import com.example.model.GarmentType
import com.example.model.LayerKind
import com.example.model.MarketplaceCategory
import com.example.model.MarketplaceTemplate
import com.example.model.SavedTemplate
import com.example.ui.preview3d.GarmentMeshBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApparelAndMarketplaceUnitTest {

    @Test
    fun buildMesh_allGarmentsProduceValidIndexedGeometry() {
        for (type in GarmentType.entries) {
            for (fit in GarmentFit.entries) {
                val mesh = GarmentMeshBuilder.buildMesh(type, fit)
                assertTrue("Expected vertices for $type/$fit", mesh.vertices.isNotEmpty())
                assertEquals("Stride must be 8 floats per vertex", 0, mesh.vertices.size % 8)
                assertTrue("Expected triangle indices for $type/$fit", mesh.indices.isNotEmpty())
                assertEquals("Indices must form triangles", 0, mesh.indices.size % 3)

                val vertexCount = mesh.vertices.size / 8
                for (index in mesh.indices) {
                    val idx = index.toInt() and 0xFFFF
                    assertTrue("Index out of bounds for $type/$fit: $idx >= $vertexCount", idx < vertexCount)
                }
                for (v in mesh.vertices) {
                    assertTrue("Vertex attribute is non-finite in $type/$fit", v.isFinite())
                }
            }
        }
    }

    @Test
    fun marketplaceTemplate_toApparelDesignPreservesLayersAndResetsOwner() {
        val layer = DesignLayerData(
            layerId = "layer_1",
            side = GarmentSide.FRONT.name,
            kind = LayerKind.IMAGE.name,
            imageBase64 = "AAEC",
            x = 0.5,
            y = 0.42
        )
        val template = MarketplaceTemplate(
            id = "tpl_1",
            creatorId = "creator_1",
            creatorName = "atelier",
            title = "Heavy Drop",
            garmentType = GarmentType.HOODIE.name,
            garmentColorHex = "#18191E",
            garmentColorName = "Obsidian Black",
            categoryTag = MarketplaceCategory.STREETWEAR.name,
            layers = listOf(layer)
        )

        val remixed = template.toApparelDesign(ownerUid = "user_2")
        assertEquals("", remixed.id)
        assertEquals("user_2", remixed.userId)
        assertEquals(GarmentType.HOODIE, remixed.resolvedGarmentType())
        assertEquals(1, remixed.layers.size)
        assertEquals("AAEC", remixed.layers.first().imageBase64)

        val saved = SavedTemplate(
            id = template.id,
            userId = "user_3",
            sourceTemplateId = template.id,
            creatorName = template.creatorName,
            title = template.title,
            categoryTag = template.categoryTag,
            garmentType = template.garmentType,
            garmentColorHex = template.garmentColorHex,
            garmentColorName = template.garmentColorName,
            layers = template.layers
        )
        val fromSaved = saved.toApparelDesign("user_3")
        assertEquals("user_3", fromSaved.userId)
        assertEquals(1, fromSaved.layers.size)
    }
}
