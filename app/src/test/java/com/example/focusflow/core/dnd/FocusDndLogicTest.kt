package com.example.focusflow.core.dnd

import org.junit.Assert.assertEquals
import org.junit.Test

class FocusDndLogicTest {

    @Test
    fun `enable returns None when policy permission is missing`() {
        val action = FocusDndLogic.decide(
            shouldEnableDnd = true,
            hasPermission = false,
            currentFilter = FocusDndLogic.FILTER_ALL,
            managedPreviousFilter = null
        )
        assertEquals(DndAction.None, action)
    }

    @Test
    fun `enable activates priority DND and saves FILTER_ALL when idle`() {
        val action = FocusDndLogic.decide(
            shouldEnableDnd = true,
            hasPermission = true,
            currentFilter = FocusDndLogic.FILTER_ALL,
            managedPreviousFilter = null
        )
        assertEquals(
            DndAction.EnableDnd(
                targetFilter = FocusDndLogic.FILTER_PRIORITY,
                savePreviousFilter = FocusDndLogic.FILTER_ALL
            ),
            action
        )
    }

    @Test
    fun `enable does not overwrite user manual DND`() {
        val action = FocusDndLogic.decide(
            shouldEnableDnd = true,
            hasPermission = true,
            currentFilter = FocusDndLogic.FILTER_PRIORITY,
            managedPreviousFilter = null
        )
        assertEquals(DndAction.None, action)
    }

    @Test
    fun `enable returns None when already managed by app`() {
        val action = FocusDndLogic.decide(
            shouldEnableDnd = true,
            hasPermission = true,
            currentFilter = FocusDndLogic.FILTER_PRIORITY,
            managedPreviousFilter = FocusDndLogic.FILTER_ALL
        )
        assertEquals(DndAction.None, action)
    }

    @Test
    fun `disable restores previous filter when managed by app`() {
        val action = FocusDndLogic.decide(
            shouldEnableDnd = false,
            hasPermission = true,
            currentFilter = FocusDndLogic.FILTER_PRIORITY,
            managedPreviousFilter = FocusDndLogic.FILTER_ALL
        )
        assertEquals(DndAction.RestoreDnd(FocusDndLogic.FILTER_ALL), action)
    }

    @Test
    fun `disable returns None when app did not activate DND`() {
        val action = FocusDndLogic.decide(
            shouldEnableDnd = false,
            hasPermission = true,
            currentFilter = FocusDndLogic.FILTER_PRIORITY,
            managedPreviousFilter = null
        )
        assertEquals(DndAction.None, action)
    }
}
