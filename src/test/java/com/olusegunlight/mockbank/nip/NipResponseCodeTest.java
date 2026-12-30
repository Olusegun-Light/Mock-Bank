package com.olusegunlight.mockbank.nip;

import com.olusegunlight.mockbank.nip.NipResponseCode.Outcome;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NipResponseCodeTest {

    @Test
    void approvedIsAFinalSuccess() {
        assertThat(NipResponseCode.APPROVED.outcome()).isEqualTo(Outcome.SUCCESS);
        assertThat(NipResponseCode.APPROVED.isFinal()).isTrue();
    }

    @Test
    void aTimeoutIsNotFinal() {
        assertThat(NipResponseCode.TIMEOUT.outcome()).isEqualTo(Outcome.UNKNOWN);
        assertThat(NipResponseCode.TIMEOUT.isFinal()).isFalse();
    }

    @Test
    void codesAreLookedUpByTheirTwoDigitValue() {
        assertThat(NipResponseCode.fromCode("51")).contains(NipResponseCode.INSUFFICIENT_FUNDS);
        assertThat(NipResponseCode.fromCode("42")).isEmpty();
    }

    @Test
    void aCodeWeDoNotRecogniseIsTreatedAsUnknownNeverAsFailed() {
        assertThat(NipResponseCode.outcomeOf("42")).isEqualTo(Outcome.UNKNOWN);
        assertThat(NipResponseCode.outcomeOf(null)).isEqualTo(Outcome.UNKNOWN);
    }

    @Test
    void noRecordOfATransferMeansItNeverArrived() {
        assertThat(NipResponseCode.fromCode("25")).contains(NipResponseCode.NOT_FOUND);
        assertThat(NipResponseCode.NOT_FOUND.outcome()).isEqualTo(Outcome.FAILED);
    }

    @Test
    void aDuplicateSaysNothingAboutWhetherTheFirstTransferWorked() {
        assertThat(NipResponseCode.fromCode("26")).contains(NipResponseCode.DUPLICATE);
        assertThat(NipResponseCode.DUPLICATE.outcome()).isEqualTo(Outcome.UNKNOWN);
    }

    @Test
    void onlyUnclearAnswersNeedAStatusQuery() {
        assertThat(NipResponseCode.APPROVED.requiresStatusQuery()).isFalse();
        assertThat(NipResponseCode.TIMEOUT.requiresStatusQuery()).isTrue();
        assertThat(NipResponseCode.DUPLICATE.requiresStatusQuery()).isTrue();
    }
}
