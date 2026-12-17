package com.purrmodoro.app

import com.purrmodoro.app.domain.model.CatCatalog
import com.purrmodoro.app.domain.model.CatPose
import com.purrmodoro.app.domain.model.CatRarity
import com.purrmodoro.app.domain.model.SpriteKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatCatalogTest {

    @Test
    fun `mvp catalog has exactly 3 unique species across basic epic and legendary`() {
        val species = CatCatalog.species
        assertEquals(3, species.size)
        assertEquals(listOf(1, 2, 3), species.map { it.catId })
        assertEquals(setOf("Mochi", "Matcha", "Yuzu"), species.map { it.name }.toSet())
        assertEquals(1, species.count { it.rarity == CatRarity.BASIC })
        assertEquals(1, species.count { it.rarity == CatRarity.EPIC })
        assertEquals(1, species.count { it.rarity == CatRarity.LEGENDARY })
    }

    @Test
    fun `each species defines all poses with valid frame count and fps`() {
        val requiredPoses = CatPose.entries.toSet()
        CatCatalog.species.forEach { cat ->
            assertEquals(requiredPoses, cat.animations.keys)
            cat.animations.values.forEach { anim ->
                assertTrue("${cat.name} frameCount must be > 0", anim.frameCount > 0)
                assertTrue("${cat.name} fps must be > 0", anim.fps > 0)
            }
        }
    }

    @Test
    fun `lookup helpers return expected specs and null for unknown id`() {
        val mochi = CatCatalog.getById(1)
        assertNotNull(mochi)
        assertEquals("Mochi", mochi?.name)

        val idleSpec = CatCatalog.animationFor(1, CatPose.IDLE_SIT)
        assertEquals(SpriteKey.CAT_GINGER_IDLE_SIT, idleSpec?.spriteKey)
        assertEquals(7, idleSpec?.frameCount)
        assertEquals(7, idleSpec?.totalFramesInSheet)

        assertNull(CatCatalog.getById(99))
        assertNull(CatCatalog.animationFor(99, CatPose.IDLE_SIT))
    }
}
