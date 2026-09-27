package com.example.engine

import android.content.Context
import com.example.domain.model.LocationType
import com.example.domain.model.TtvLocation
import java.util.UUID

/**
 * LocationConsistencyEngine:
 * Manages reusable set designs and architectural environments with strict consistency anchors
 * (lighting, color palette, architectural geometry, props, time of day).
 */
class LocationConsistencyEngine(private val context: Context? = null) {

    /**
     * Default reusable cinematic environments
     */
    fun getDefaultLocations(): List<TtvLocation> {
        return listOf(
            TtvLocation(
                id = "loc_bedroom_studio",
                name = "Bedroom Workspace",
                type = LocationType.BEDROOM,
                visualDescription = "Cozy modern bedroom converted into high-tech creative coding studio with acoustic wall panels and LED perimeter strip lights.",
                architecture = "Contemporary compact studio with exposed concrete and matte black accents",
                lighting = "Dual monitor cool blue glow paired with warm amber Edison desktop lamp",
                colorPalette = "Deep midnight blue, neon cyan, warm tungsten amber",
                props = listOf("Dual ultrawide monitors", "Mechanical keyboard", "Ergonomic chair", "Wall whiteboard"),
                timeOfDay = "Late Night 2:00 AM",
                isLocked = true
            ),
            TtvLocation(
                id = "loc_tech_office",
                name = "Modern Tech Office",
                type = LocationType.OFFICE,
                visualDescription = "Spacious glass-walled open office with polished timber floors, potted indoor greenery, and sleek standing desks.",
                architecture = "Scandinavian modern architectural design with high industrial exposed ceilings",
                lighting = "Floor-to-ceiling daylight with soft diffuse white overhead panels",
                colorPalette = "Crisp white, light oak wood, slate gray, energetic green foliage",
                props = listOf("Glass whiteboards", "Standing desks", "Aeron chairs", "Espresso machine"),
                timeOfDay = "Bright Midday",
                isLocked = true
            ),
            TtvLocation(
                id = "loc_urban_street",
                name = "Urban Street",
                type = LocationType.STREET,
                visualDescription = "Metropolitan street bathed in rain reflections with neon storefront signs and distant streaming car tail lights.",
                architecture = "Dense metropolitan downtown streetscape with modern high-rises",
                lighting = "Wet pavement specular reflections with colorful neon signage and warm street lamps",
                colorPalette = "Wet asphalt black, neon magenta, deep cyan, street gold",
                props = listOf("Crosswalk markings", "Traffic lights", "Subway station entrance", "Glass bus stop"),
                timeOfDay = "Rainy Dusk",
                isLocked = true
            ),
            TtvLocation(
                id = "loc_arena_stadium",
                name = "Arena Keynote Stage",
                type = LocationType.STADIUM,
                visualDescription = "Massive high-tech auditorium amphitheater with sweeping curved LED presentation screen and stadium seating.",
                architecture = "Futuristic curved titanium and brushed dark steel arena",
                lighting = "Focused theater spotlight on center stage with blue ambient fill over audience",
                colorPalette = "Electric blue, clean white key light, shadowy audience silhouettes",
                props = listOf("Curved 8K presentation screen", "Sleek glass podium", "Stage monitors"),
                timeOfDay = "Keynote Event",
                isLocked = true
            ),
            TtvLocation(
                id = "loc_city_skyline",
                name = "Rooftop City Vista",
                type = LocationType.CITY,
                visualDescription = "Open-air luxury rooftop observation deck overlooking a panoramic sea of skyscrapers during sunset.",
                architecture = "Minimalist glass balustrades with polished stone decking",
                lighting = "Golden hour sunset rim lighting with gradient orange-to-indigo sky",
                colorPalette = "Radiant sunset orange, magenta sky, golden horizon, architectural shadows",
                props = listOf("Glass safety railing", "Modern outdoor lounge seating", "Telescope viewer"),
                timeOfDay = "Golden Hour Sunset",
                isLocked = true
            )
        )
    }

    /**
     * Builds prompt token guaranteeing architectural and lighting consistency.
     */
    fun buildLockedLocationToken(location: TtvLocation): String {
        return buildString {
            append("LOCATION_LOCK: [Environment: ${location.name}; ")
            append("Architecture: ${location.architecture}; ")
            append("Lighting: ${location.lighting}; ")
            append("Color Palette: ${location.colorPalette}; ")
            append("Key Props: ${location.props.joinToString(", ")}; ")
            append("Time of Day: ${location.timeOfDay}; ")
            append("Spatial Consistency: Maintain architectural scale, wall textures, and lighting orientation]")
        }
    }

    /**
     * Injects location consistency token into raw scene prompt.
     */
    fun injectLocationIntoPrompt(scenePrompt: String, location: TtvLocation): String {
        if (!location.isLocked) return scenePrompt
        return "$scenePrompt\n\n${buildLockedLocationToken(location)}"
    }
}
