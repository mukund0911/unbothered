package app.unbothered

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoanClassifierTest {

    private fun loan(text: String?) = LoanClassifier.classify(text).isLoanOffer

    @Test fun preApprovedLoanIsFiltered() {
        assertTrue(loan("Hi, you've been pre-approved for a loan of up to fifty thousand dollars. Call us back."))
    }

    @Test fun debtConsolidationIsFiltered() {
        assertTrue(loan("We can lower your interest rate and consolidate your credit card debt today."))
    }

    @Test fun businessFundingIsFiltered() {
        assertTrue(loan("Your business is approved for up to 100k in working capital, no credit check."))
    }

    @Test fun personalCallPasses() {
        assertFalse(loan("Hey, it's Mike, returning your call. Call me back when you get a chance."))
    }

    @Test fun recruiterPasses() {
        assertFalse(loan("Hi, this is a recruiter from Acme calling about your interview next week."))
    }

    @Test fun pharmacyPasses() {
        assertFalse(loan("Your prescription is ready for pickup at the pharmacy."))
    }

    @Test fun aprilIsNotApr() {
        assertFalse(loan("Calling about the April schedule."))
    }

    @Test fun emptyOrMissingTranscriptPasses() {
        assertFalse(loan(""))
        assertFalse(loan(null))
    }

    @Test fun customPhraseFiltersOnItsOwn() {
        val text = "Congratulations, you've won a free cruise to the Bahamas!"
        assertFalse(LoanClassifier.classify(text).isLoanOffer)
        assertTrue(LoanClassifier.classify(text, custom = listOf("Free Cruise")).isLoanOffer)
    }

    @Test fun disabledPhrasesAreIgnored() {
        val text = "You're pre-approved for a personal loan."
        assertTrue(LoanClassifier.classify(text).isLoanOffer)
        val off = setOf("pre approved", "personal loan", "loan", "approved")
        assertFalse(LoanClassifier.classify(text, disabled = off).isLoanOffer)
    }
}
