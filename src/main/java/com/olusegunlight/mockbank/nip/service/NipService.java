package com.olusegunlight.mockbank.nip.service;

import com.olusegunlight.mockbank.account.AccountDirectory;
import com.olusegunlight.mockbank.chaos.FaultInjector;
import com.olusegunlight.mockbank.config.MockBankProperties;
import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.nip.dto.TransferResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class NipService {

    private final AccountDirectory accounts;
    private final SessionIdGenerator sessionIds;
    private final Clock clock;
    private final Duration nameEnquiryValidity;
    private final FaultInjector faults;
    private final Map<String, NameEnquiry> nameEnquiries = new ConcurrentHashMap<>();
    private final Map<String, TransferRecord> transfers = new ConcurrentHashMap<>();
    private long settlementBalanceMinor;

    public NipService(AccountDirectory accounts, SessionIdGenerator sessionIds,
                      MockBankProperties properties, Clock clock, FaultInjector faults) {
        this.accounts = accounts;
        this.sessionIds = sessionIds;
        this.clock = clock;
        this.faults = faults;
        this.nameEnquiryValidity = properties.nameEnquiryValidity();
        this.settlementBalanceMinor = toMinor(properties.settlementOpeningBalance());
    }

    public NameEnquiryResponse nameEnquiry(NameEnquiryRequest request) {
        return accounts.find(request.destinationBankCode(), request.accountNumber())
                .map(account -> {
                    String sessionId = sessionIds.next();
                    nameEnquiries.put(sessionId, new NameEnquiry(account, clock.instant().plus(nameEnquiryValidity)));
                    return new NameEnquiryResponse(sessionId, account.bankCode(), account.accountNumber(),
                            account.accountName(), NipResponseCode.APPROVED.code());
                })
                .orElseGet(() -> new NameEnquiryResponse(null, request.destinationBankCode(),
                        request.accountNumber(), null, NipResponseCode.INVALID_ACCOUNT.code()));
    }

    public TransferResponse transfer(TransferRequest request) {
        faults.delay();
        return process(request);
    }

    private synchronized TransferResponse process(TransferRequest request) {
        if (transfers.containsKey(request.sessionId())) {
            return response(request.sessionId(), NipResponseCode.DUPLICATE);
        }
        TransferRecord record = decide(request);
        transfers.put(request.sessionId(), record);
        return response(request.sessionId(), record.reported());
    }

    public synchronized long settlementBalanceMinor() {
        return settlementBalanceMinor;
    }

    private TransferRecord decide(TransferRequest request) {
        NameEnquiry enquiry = nameEnquiries.get(request.nameEnquiryRef());
        if (enquiry == null || !clock.instant().isBefore(enquiry.expiresAt())) {
            return TransferRecord.of(NipResponseCode.INVALID_TRANSACTION);
        }
        long amountMinor = toMinor(request.amount());
        if (amountMinor > settlementBalanceMinor) {
            return TransferRecord.of(NipResponseCode.INSUFFICIENT_FUNDS);
        }
        return switch (faults.next()) {
            case NONE -> settle(amountMinor, NipResponseCode.APPROVED);
            case BANK_UNAVAILABLE -> TransferRecord.of(NipResponseCode.BANK_NOT_AVAILABLE);
            case PENDING -> unclear(amountMinor, NipResponseCode.IN_PROGRESS);
            case TIMEOUT -> unclear(amountMinor, NipResponseCode.TIMEOUT);
        };
    }

    private TransferRecord settle(long amountMinor, NipResponseCode reported) {
        settlementBalanceMinor -= amountMinor;
        return new TransferRecord(reported, NipResponseCode.APPROVED);
    }

    private TransferRecord unclear(long amountMinor, NipResponseCode reported) {
        if (faults.lateSuccess()) {
            return settle(amountMinor, reported);
        }
        return new TransferRecord(reported, NipResponseCode.BANK_NOT_AVAILABLE);
    }

    private static TransferResponse response(String sessionId, NipResponseCode code) {
        return new TransferResponse(sessionId, code.code(), code.description());
    }

    private static long toMinor(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }
}
