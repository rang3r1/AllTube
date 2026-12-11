package com.liskovsoft.smartyoutubetv2.mobile.ui.base;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SheetDragTest {
    @Test
    public void dismissesPastAQuarterOfTheCard() {
        assertTrue(SheetDrag.shouldDismiss(101, 400));
        assertFalse(SheetDrag.shouldDismiss(99, 400));
        assertFalse(SheetDrag.shouldDismiss(50, 0)); // noch nicht gelayoutet
    }
}
