package com.olusegunlight.mockbank.nip.service;

import com.olusegunlight.mockbank.nip.NipResponseCode;

record TransferRecord(NipResponseCode reported, NipResponseCode actual, boolean unclear) {

    static TransferRecord of(NipResponseCode code) {
        return new TransferRecord(code, code, false);
    }
}
