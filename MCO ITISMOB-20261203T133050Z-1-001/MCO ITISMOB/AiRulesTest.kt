package com.trashtotreasure.app.ai

import com.trashtotreasure.app.data.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiRulesTest {

    private val sharp = listOf(250.0, 300.0)

    @Test
    fun labelMatchesWholeWordsOnly() {
        assertTrue(AiRules.matches("Mobile phone", listOf("phone")))
        assertTrue(AiRules.matches("T-shirt", listOf("shirt")))
        assertFalse(AiRules.matches("Headphones", listOf("phone"))) // not a whole word
    }

    @Test
    fun phonePhotosPassForEwastePhone() {
        val labels = listOf(listOf(AiLabel("Mobile phone", 0.86f)), listOf(AiLabel("Gadget", 0.7f)))
        val result = AiRules.evaluate(false, "Phone", labels, sharp)
        assertTrue(result.allPass)
        assertEquals("ewaste", result.detectedType)
    }

    @Test
    fun clothesPhotosFailForEwaste() {
        val labels = listOf(listOf(AiLabel("Jeans", 0.9f)), listOf(AiLabel("Denim", 0.8f)))
        val result = AiRules.evaluate(false, "Phone", labels, sharp)
        assertFalse(result.passed)
        assertEquals(CheckStatus.FAIL, result.checks.first { it.title == "Item type" }.status)
    }

    @Test
    fun wrongCategoryOnlyWarns() {
        val labels = listOf(listOf(AiLabel("Shoe", 0.9f)), listOf(AiLabel("Footwear", 0.8f)))
        val result = AiRules.evaluate(true, "Tops", labels, sharp)
        assertTrue(result.passed)
        assertEquals(CheckStatus.WARN, result.checks.first { it.title == "Category" }.status)
    }

    @Test
    fun blurryPhotoFailsAndIsFlagged() {
        val labels = listOf(listOf(AiLabel("Laptop", 0.9f)), listOf(AiLabel("Laptop", 0.9f)))
        val result = AiRules.evaluate(false, "Laptop", labels, listOf(250.0, 12.0))
        assertFalse(result.passed)
        assertEquals(listOf(1), result.blurryPhotos)
    }

    @Test
    fun onePhotoFails() {
        val result = AiRules.evaluate(false, "Other", listOf(listOf(AiLabel("Gadget", 0.9f))), listOf(200.0))
        assertFalse(result.passed)
    }

    @Test
    fun routeUsesConditionAndAiResult() {
        val clean = AiRules.evaluate(false, "Phone",
            listOf(listOf(AiLabel("Mobile phone", 0.9f)), listOf(AiLabel("Mobile phone", 0.9f))), sharp)
        val unsure = AiRules.evaluate(false, "Phone",
            listOf(listOf(AiLabel("Wood", 0.9f)), listOf(AiLabel("Table", 0.9f))), sharp)

        assertEquals(Route.RESALE, AiRules.suggestRoute("Like new", false, clean))
        assertEquals(Route.DONATE, AiRules.suggestRoute("Like new", false, unsure))
        assertEquals(Route.RECYCLE, AiRules.suggestRoute("Broken", false, clean))
        assertEquals(Route.UPCYCLE, AiRules.suggestRoute("Broken", true, clean))
        assertEquals(Route.DONATE, AiRules.suggestRoute("Good", true, clean))
    }

    @Test
    fun laplacianIsHigherForSharpEdges() {
        val w = 20
        val h = 20
        val flat = IntArray(w * h) { 128 }
        val edges = IntArray(w * h) { i -> if ((i % w) % 2 == 0) 0 else 255 }
        assertEquals(0.0, AiRules.laplacianVariance(flat, w, h), 0.0001)
        assertTrue(AiRules.laplacianVariance(edges, w, h) > AiRules.BLUR_WARN)
    }
}
