package com.deff.browsera

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferResumeResponseTest {
    @Test fun acceptsPartialContentForResume() {
        assertFalse(TransferResponsePolicy.requiresRestart(128L, 206))
    }

    @Test fun restartsWhenServerIgnoresRangeRequest() {
        assertTrue(TransferResponsePolicy.requiresRestart(128L, 200))
    }

    @Test fun acceptsOkForFreshDownload() {
        assertTrue(TransferResponsePolicy.isFreshResponseValid(200))
    }

    @Test fun rejectsPartialContentForFreshDownload() {
        assertFalse(TransferResponsePolicy.isFreshResponseValid(206))
    }
}
