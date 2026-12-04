// Exercises phone brand detection and the battery steps per brand, without Android.
package com.wareply.app.battery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandGuideTest {
    @Test fun commonManufacturersAreDetected() {
        assertEquals(Brand.SAMSUNG, BrandGuide.detect("samsung", "samsung"))
        assertEquals(Brand.XIAOMI, BrandGuide.detect("Xiaomi", "Xiaomi"))
        assertEquals(Brand.HUAWEI, BrandGuide.detect("HUAWEI", "HUAWEI"))
        assertEquals(Brand.OPPO, BrandGuide.detect("OPPO", "OPPO"))
        assertEquals(Brand.ONEPLUS, BrandGuide.detect("OnePlus", "OnePlus"))
        assertEquals(Brand.VIVO, BrandGuide.detect("vivo", "vivo"))
        assertEquals(Brand.REALME, BrandGuide.detect("realme", "realme"))
        assertEquals(Brand.GOOGLE, BrandGuide.detect("Google", "google"))
    }

    @Test fun subBrandsUseTheirParentsGuide() {
        assertEquals(Brand.XIAOMI, BrandGuide.detect("Xiaomi", "Redmi"))
        assertEquals(Brand.XIAOMI, BrandGuide.detect("Xiaomi", "POCO"))
        assertEquals(Brand.XIAOMI, BrandGuide.detect(null, "redmi"))
        assertEquals(Brand.HUAWEI, BrandGuide.detect("HONOR", "HONOR"))
        assertEquals(Brand.VIVO, BrandGuide.detect("vivo", "iQOO"))
    }

    @Test fun theBrandFieldIsUsedWhenTheManufacturerIsGeneric() {
        assertEquals(Brand.SAMSUNG, BrandGuide.detect("unknown", "samsung"))
        assertEquals(Brand.REALME, BrandGuide.detect("unknown", "realme"))
    }

    @Test fun capitalsAndSpacesDontMatter() {
        assertEquals(Brand.SAMSUNG, BrandGuide.detect("  SAMSUNG ", null))
        assertEquals(Brand.XIAOMI, BrandGuide.detect("XIAOMI", null))
    }

    @Test fun unknownOrMissingValuesAreOther() {
        assertEquals(Brand.OTHER, BrandGuide.detect(null, null))
        assertEquals(Brand.OTHER, BrandGuide.detect("", ""))
        assertEquals(Brand.OTHER, BrandGuide.detect("Nokia", "Nokia"))
        assertEquals(Brand.OTHER, BrandGuide.detect("Motorola", "motorola"))
    }

    @Test fun namesThatMerelyContainABrandAreNotMatched() {
        assertEquals(Brand.OTHER, BrandGuide.detect("Vivoplus Ltd", null))
        assertEquals(Brand.OTHER, BrandGuide.detect("notsamsung", null))
    }

    @Test fun everyBrandStartsWithUnrestrictedAndEndsWithBatterySaver() {
        for (brand in Brand.entries) {
            val steps = BrandGuide.steps(brand)
            assertEquals("$brand first", Step.UNRESTRICTED, steps.first())
            assertEquals("$brand last", Step.BATTERY_SAVER, steps.last())
        }
    }

    @Test fun noBrandRepeatsAStep() {
        for (brand in Brand.entries) {
            val steps = BrandGuide.steps(brand)
            assertEquals("$brand", steps.size, steps.toSet().size)
        }
    }

    @Test fun samsungGetsSleepingAppsAndNoAutostart() {
        val steps = BrandGuide.steps(Brand.SAMSUNG)
        assertTrue(Step.SAMSUNG_SLEEP in steps)
        assertFalse(Step.AUTOSTART in steps)
    }

    @Test fun brandsWithAutostartGetIt() {
        for (brand in listOf(Brand.XIAOMI, Brand.HUAWEI, Brand.OPPO, Brand.VIVO, Brand.REALME, Brand.ONEPLUS)) {
            val steps = BrandGuide.steps(brand)
            assertTrue("$brand autostart", Step.AUTOSTART in steps)
            assertTrue("$brand lock", Step.LOCK_RECENTS in steps)
            assertFalse("$brand samsung step", Step.SAMSUNG_SLEEP in steps)
        }
    }

    @Test fun plainAndroidNeedsOnlyTheBasics() {
        assertEquals(listOf(Step.UNRESTRICTED, Step.BATTERY_SAVER), BrandGuide.steps(Brand.GOOGLE))
        assertEquals(listOf(Step.UNRESTRICTED, Step.BATTERY_SAVER), BrandGuide.steps(Brand.OTHER))
    }

    @Test fun batteryStepFollowsTheSystemAndOthersFollowTicks() {
        val steps = BrandGuide.steps(Brand.SAMSUNG)
        assertEquals(0, BrandGuide.doneCount(steps, emptySet(), unrestricted = false))
        assertEquals(1, BrandGuide.doneCount(steps, emptySet(), unrestricted = true))
        assertEquals(1, BrandGuide.doneCount(steps, setOf(Step.LOCK_RECENTS), unrestricted = false))
        // Ticking the battery step by hand does not count while Android still says optimized.
        assertEquals(0, BrandGuide.doneCount(steps, setOf(Step.UNRESTRICTED), unrestricted = false))
        assertEquals(steps.size, BrandGuide.doneCount(steps, steps.toSet(), unrestricted = true))
    }

    @Test fun tickedStepsRoundTripAndIgnoreUnknownNames() {
        val ticked = setOf(Step.AUTOSTART, Step.LOCK_RECENTS)
        assertEquals(ticked, BrandGuide.parseTicked(BrandGuide.formatTicked(ticked)))
        assertEquals(emptySet<Step>(), BrandGuide.parseTicked(""))
        assertEquals(setOf(Step.AUTOSTART), BrandGuide.parseTicked("AUTOSTART,GONE,"))
    }
}
