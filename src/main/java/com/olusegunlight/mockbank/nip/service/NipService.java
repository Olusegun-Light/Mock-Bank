package com.olusegunlight.mockbank.nip.service;

import com.olusegunlight.mockbank.account.AccountDirectory;
import com.olusegunlight.mockbank.account.BeneficiaryAccount;
import com.olusegunlight.mockbank.config.MockBankProperties;
import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.nip.dto.TransferResponse;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class NipService {

    private final AccountDirectory accounts;
    private final SessionIdGenerator sessionIds;
    private final Map<String, BeneficiaryAccount> nameEnquiries = new ConcurrentHashMap<>();
    private final Map<String, NipResponseCode> transfers = new ConcurrentHashMap<>();
    private long settlementBalanceMinor;

    public NipService(AccountDirectory accounts, SessionIdGenerator sessionIds, MockBankProperties properties) {
        this.accounts = accounts;
        this.sessionIds = sessionIds;
        this.settlementBalanceMinor = toMinor(properties.settlementOpeningBalance());
    }

    public NameEnquiryResponse nameEnquiry(NameEnquiryRequest request) {
        return accounts.find(request.destinationBankCode(), request.accountNumber())
                .map(account -> {
                    String sessionId = sessionIds.next();
                    nameEnquiries.put(sessionId, account);
                    return new NameEnquiryResponse(sessionId, account.bankCode(), account.accountNumber(),
                            account.accountName(), NipResponseCode.APPROVED.code());
                })
                .orElseGet(() -> new NameEnquiryResponse(null, request.destinationBankCode(),
                        request.accountNumber(), null, NipResponseCode.INVALID_ACCOUNT.code()));
    }

    public synchronized TransferResponse transfer(TransferRequest request) {
        if (transfers.containsKey(request.sessionId())) {
            return response(request.sessionId(), NipResponseCode.DUPLICATE);
        }
        NipResponseCode result = decide(request);
        transfers.put(request.sessionId(), result);
        return response(request.sessionId(), result);
    }

    public synchronized long settlementBalanceMinor() {
        return settlementBalanceMinor;
    }

    private NipResponseCode decide(TransferRequest request) {
        if (!nameEnquiries.containsKey(request.nameEnquiryRef())) {
            return NipResponseCode.INVALID_TRANSACTION;
        }
        long amountMinor = toMinor(request.amount());
        if (amountMinor > settlementBalanceMinor) {
            return NipResponseCode.INSUFFICIENT_FUNDS;
        }
        settlementBalanceMinor -= amountMinor;
        return NipResponseCode.APPROVED;
    }

    private static TransferResponse response(String sessionId, NipResponseCode code) {
        return new TransferResponse(sessionId, code.code(), code.description());
    }

    private static long toMinor(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }
}
