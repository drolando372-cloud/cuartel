package com.cuartel.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimationVariantTest {
    @Test fun everyCatalogExerciseHasAnAnimationScene() {
        val missing = EXS.map { it.name }.filterNot { it in ANIMS }
        assertTrue("Faltan escenas para: $missing", missing.isEmpty())
    }

    @Test fun pushUpFloorAndElevatedVariationsUseDifferentGeometry() {
        val floor = variantAnimation("Flexiones", 1)!!
        val elevated = variantAnimation("Flexiones", 2)!!
        assertNotEquals(floor.a.ft, elevated.a.ft)
        assertNotEquals(floor.props, elevated.props)
    }

    @Test fun declinePushUpChairLevelsShareMotionWhenOnlyTempoChanges() {
        val chair = variantAnimation("Flexiones declinadas", 1)
        val slowChair = variantAnimation("Flexiones declinadas", 2)
        assertEquals(chair, slowChair)
    }

    @Test fun initialDeadBugVariationIsAnimatedRatherThanStatic() {
        val initial = variantAnimation("Dead bug", 0)!!
        assertNotEquals(initial.a.ft, initial.b.ft)
    }

    @Test fun loadOnlyChangesReuseTheSameMovement() {
        assertEquals(variantAnimation("Goblet squat", 0), variantAnimation("Goblet squat", 2))
        assertEquals(variantAnimation("Peso muerto rumano", 0), variantAnimation("Peso muerto rumano", 1))
        assertEquals(variantAnimation("Curl de bíceps", 0), variantAnimation("Curl de bíceps", 2))
    }

    @Test fun supportAndPostureChangesHaveTheirOwnScenes() {
        assertNotEquals(variantAnimation("Flexiones pike", 0), variantAnimation("Flexiones pike", 2))
        assertNotEquals(variantAnimation("Fondos de tríceps", 0), variantAnimation("Fondos de tríceps", 1))
        assertNotEquals(variantAnimation("Zancada atrás asistida", 0), variantAnimation("Zancada atrás asistida", 1))
        assertNotNull(variantAnimation("Dead bug", 2))
    }
}
