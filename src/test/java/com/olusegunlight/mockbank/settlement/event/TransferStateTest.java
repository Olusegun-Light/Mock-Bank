package com.olusegunlight.mockbank.settlement.event;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TransferStateTest {

    @Test
    void aProcessingTransferCanSettleFailOrKeepProcessing() {
        assertThat(TransferState.PROCESSING.canMoveTo(TransferState.SETTLED)).isTrue();
        assertThat(TransferState.PROCESSING.canMoveTo(TransferState.FAILED)).isTrue();
        assertThat(TransferState.PROCESSING.canMoveTo(TransferState.PROCESSING)).isTrue();
    }

    @Test
    void aFinishedTransferNeverChangesAgain() {
        for (TransferState terminal : new TransferState[] {TransferState.SETTLED, TransferState.FAILED}) {
            assertThat(terminal.isTerminal()).isTrue();
            for (TransferState next : TransferState.values()) {
                assertThat(terminal.canMoveTo(next)).isEqualTo(next == terminal);
            }
        }
        assertThat(TransferState.PROCESSING.isTerminal()).isFalse();
    }
}
