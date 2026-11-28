package com.veila.journal.legaladvice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalAdviceRequestTest {
    private fun request(status: LegalAdviceStatus) = LegalAdviceRequest(
        id = "r1", status = status, selectedEntryIds = listOf("e1"), question = null, conflictNames = null,
        createdAtIso = "2026-11-28T14:00:00+01:00", envelopeCiphertextBase64 = "c", wrappedKeyBase64 = "w",
    )

    @Test fun canWithdrawBeforeTheLawyerOpensIt() {
        assertTrue(request(LegalAdviceStatus.SENT).canWithdraw)
    }

    /** Brief §4: she can still withdraw after the lawyer opens it - the UI must show the honest
     *  "may have to keep records" caveat instead, not hide the option. */
    @Test fun canStillWithdrawAfterTheLawyerOpensIt() {
        assertTrue(request(LegalAdviceStatus.OPENED).canWithdraw)
    }

    @Test fun cannotWithdrawOnceAnswered() {
        assertFalse(request(LegalAdviceStatus.ANSWERED).canWithdraw)
    }

    @Test fun cannotWithdrawTwice() {
        assertFalse(request(LegalAdviceStatus.WITHDRAWN).canWithdraw)
    }
}
