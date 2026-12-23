package com.movesmooth.core.model

import kotlinx.serialization.Serializable

/** A US dollar amount range in cents. Fixed fares have the same low and high. */
@Serializable
data class PriceRange(val lowCents: Int, val highCents: Int) {

    init {
        require(lowCents in 0..highCents) { "Bad price range: $lowCents..$highCents" }
    }

    val midCents: Int get() = (lowCents + highCents) / 2
    val isFree: Boolean get() = highCents == 0
    val isFixed: Boolean get() = lowCents == highCents

    operator fun plus(other: PriceRange) =
        PriceRange(lowCents + other.lowCents, highCents + other.highCents)

    companion object {
        val FREE = PriceRange(0, 0)
        fun fixed(cents: Int) = PriceRange(cents, cents)
    }
}
