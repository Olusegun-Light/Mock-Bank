package com.olusegunlight.mockbank.nip.service;

import com.olusegunlight.mockbank.account.BeneficiaryAccount;
import java.time.Instant;

record NameEnquiry(BeneficiaryAccount account, Instant expiresAt) {
}
