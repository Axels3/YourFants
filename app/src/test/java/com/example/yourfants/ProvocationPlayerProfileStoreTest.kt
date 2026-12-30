package com.example.yourfants

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProvocationPlayerProfileStoreTest {

    @Test
    fun permissionCategories_containsExactlyTenApprovedCategories() {
        assertEquals(
            listOf(
                "classic_sex",
                "oral_genital",
                "vaginal_fingering",
                "masturbation",
                "mutual_masturbation",
                "anal_caress",
                "anilingus",
                "anal_fingering",
                "anal_sex",
                "cross_dressing"
            ),
            ProvocationPlayerProfileStore.permissionCategories
        )
    }

    @Test
    fun defaultPermissions_allowBothDoingAndReceivingForEveryCategory() {
        val defaults = ProvocationPlayerProfileStore.defaultPermissions()

        assertEquals(
            ProvocationPlayerProfileStore.permissionCategories.toSet(),
            defaults.keys
        )
        assertTrue(defaults.values.all { it == listOf("do", "receive") })
    }
}
