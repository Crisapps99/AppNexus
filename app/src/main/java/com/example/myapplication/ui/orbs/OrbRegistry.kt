package com.example.myapplication.ui.orbs

import com.example.myapplication.ui.orbs.core.*
import com.example.myapplication.ui.orbs.modes.*

val STATE_TO_MODE: Map<OrbState, String> = mapOf(
    OrbState.WORKING to "orbits",
    OrbState.SEARCHING to "globe",
    OrbState.SOLVING to "rubik",
    OrbState.LISTENING to "wave",
    OrbState.COMPOSING to "ribbon",
    OrbState.SHAPING to "morph"
)

val MODE_DRAWS: Map<String, ModeDraw> = mapOf(
    "orbits" to ::drawOrbits,
    "globe" to ::drawGlobe,
    "rubik" to ::drawRubik,
    "wave" to ::drawWave,
    "ribbon" to ::drawRibbon,
    "morph" to ::drawMorph
)
