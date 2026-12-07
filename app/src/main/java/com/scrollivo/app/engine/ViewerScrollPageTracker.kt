package com.scrollivo.app.engine

import kotlin.math.abs
import kotlin.math.ceil

/**
 * Reconstructs session-local viewer page positions from a full-screen scroll offset cycle.
 *
 * Some short-video apps omit adapter indices. For a viewer that emits scroll offsets away from zero
 * and snaps back to zero after a page transition, this tracker commits one position only after the
 * offset reaches its threshold and returns to rest. A caller may also supply a matching resting
 * scroll delta when the viewer reports page movement separately from the child offset. Callers must
 * first verify that every event came from the active full-screen video viewer.
 */
class ViewerScrollPageTracker(
    private val minimumTransitionFraction: Float = DEFAULT_MINIMUM_TRANSITION_FRACTION,
    private val restingTolerancePx: Int = 0,
    private val maximumReversalRecoilFraction: Float = 0f
) {
    private var currentPage: Int? = null
    private var excursionDirection = 0
    private var largestExcursion = 0

    init {
        require(minimumTransitionFraction > 0f && minimumTransitionFraction <= 1f)
        require(restingTolerancePx >= 0)
        require(maximumReversalRecoilFraction in 0f..1f)
    }

    /** Starts page positions for a new app visit, using an optional native page index as baseline. */
    fun beginVisit(initialPageIndex: Int = 0): Int {
        currentPage = initialPageIndex
        clearExcursion()
        return initialPageIndex
    }

    /** Aligns the synthetic cursor if the app begins exposing a native page index. */
    fun setCurrentPage(pageIndex: Int) {
        currentPage = pageIndex
        clearExcursion()
    }

    /**
     * Returns the destination page index after a qualifying offset excursion returns to rest.
     * Positive offsets advance one page; negative offsets revisit the previous page.
     */
    fun observe(
        scrollY: Int,
        viewportHeight: Int,
        scrollDeltaY: Int = 0
    ): Int? {
        val page = currentPage ?: return null
        if (viewportHeight <= 0) return null

        val atRest = abs(scrollY) <= restingTolerancePx
        val direction = if (atRest) 0 else scrollY.compareTo(0)
        if (direction == 0) {
            val threshold = transitionThreshold(viewportHeight)
            val restingDeltaConfirmsTransition =
                excursionDirection != 0 &&
                    scrollDeltaY.compareTo(0) == excursionDirection &&
                    abs(scrollDeltaY) >= threshold
            val completedTransition =
                excursionDirection != 0 &&
                    (largestExcursion >= threshold || restingDeltaConfirmsTransition)
            val completedDirection = excursionDirection
            clearExcursion()
            if (!completedTransition) return null

            return (page + completedDirection).also { currentPage = it }
        }

        if (excursionDirection == 0 || excursionDirection == direction) {
            excursionDirection = direction
            largestExcursion = maxOf(largestExcursion, abs(scrollY))
        } else {
            val oppositeOffsetIsRecoil =
                maximumReversalRecoilFraction > 0f &&
                    largestExcursion >= transitionThreshold(viewportHeight) &&
                    abs(scrollY) <= ceil(viewportHeight * maximumReversalRecoilFraction).toInt()
            if (!oppositeOffsetIsRecoil) {
                // A larger reversal starts a new offset excursion; a small post-threshold
                // recoil keeps the direction of the completed page swipe.
                excursionDirection = direction
                largestExcursion = abs(scrollY)
            }
        }
        return null
    }

    fun currentPageIndex(): Int? = currentPage

    fun reset() {
        currentPage = null
        clearExcursion()
    }

    private fun transitionThreshold(viewportHeight: Int): Int =
        ceil(viewportHeight * minimumTransitionFraction).toInt()

    private fun clearExcursion() {
        excursionDirection = 0
        largestExcursion = 0
    }

    private companion object {
        const val DEFAULT_MINIMUM_TRANSITION_FRACTION = 0.82f
    }
}
