package com.example.engine

import android.content.Context
import android.graphics.ColorMatrix
import com.example.domain.model.ProEffectCategory
import com.example.domain.model.ProEffectType

typealias EffectCategory = ProEffectCategory
typealias ProEffectPreset = ProEffectType

/**
 * ProEffectsEngine:
 * Full GPU-friendly visual filter & stylistic effect rendering matrices
 * supporting all 50 Pro Filters & Effects.
 */
class ProEffectsEngine(private val context: Context) {

    companion object {
        /**
         * All 50 Pro Effects from ProEffectType
         */
        val ALL_50_EFFECTS: List<ProEffectType> = ProEffectType.entries
        val ALL_EFFECTS: List<ProEffectType> = ALL_50_EFFECTS
    }

    /**
     * Get ColorMatrix representation of any of the 50 effects for instant Compose/Canvas rendering
     */
    fun getEffectColorMatrix(type: ProEffectType, intensity: Float): ColorMatrix {
        val array = ProFilterPipeline.getEffectColorMatrix(type, intensity)
        return if (array != null) {
            ColorMatrix(array)
        } else {
            ColorMatrix()
        }
    }

    fun getEffectColorMatrix(effectId: String, intensity: Float): ColorMatrix {
        val type = ProEffectType.findById(effectId) ?: ProEffectType.CINEMATIC
        return getEffectColorMatrix(type, intensity)
    }
}
