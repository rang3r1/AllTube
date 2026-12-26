package de.ranger.alltube

import coil3.network.HttpException
import coil3.network.NetworkResponse
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BildladerTest {
    @Test fun wiederholtBisEsKlapptUndGibtIrgendwannAuf() = runTest {
        var n = 0
        assertEquals(3, wiederholt({ it < 3 }) { ++n })
        n = 0
        assertEquals(7, wiederholt({ true }) { ++n })
    }

    @Test fun fehlendeBilderNichtErneut() {
        assertTrue(lohntErneut(IOException()))
        assertTrue(lohntErneut(HttpException(NetworkResponse(504))))
        assertFalse(lohntErneut(HttpException(NetworkResponse(404))))
    }
}
