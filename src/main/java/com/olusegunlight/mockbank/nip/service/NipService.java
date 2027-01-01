package com.olusegunlight.mockbank.nip.service;

import com.olusegunlight.mockbank.account.AccountDirectory;
import com.olusegunlight.mockbank.chaos.FaultInjector;
import com.olusegunlight.mockbank.config.MockBankProperties;
import com.olusegunlight.mockbank.nip.NipResponseCode;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryRequest;
import com.olusegunlight.mockbank.nip.dto.NameEnquiryResponse;
import com.olusegunlight.mockbank.nip.dto.TransferRequest;
import com.olusegunlight.mockbank.nip.dto.TransferResponse;
import com.olusegunlight.mockbank.settlement.domain.SettlementAccount;
import com.olusegunlight.mockbank.settlement.event.TransferRecorded;
import com.olusegunlight.mockbank.settlement.repository.ConcurrentAppendException;
import com.olusegunlight.mockbank.settlement.repository.EventStore;
import org.springframework.stereotype.Service;
import com.olusegunlight.mockbank.settlement.domain.SettlementSnapshot;
import com.olusegunlight.mockbank.settlement.repository.SnapshotStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;

import java.util.List;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class NipService {

    private static final int MAX_ATTEMPTS = 10;

    private static final Logger log = LoggerFactory.getLogger(NipService.class);

    private final AccountDirectory accounts;
    private final SessionIdGenerator sessionIds;
    private final Clock clock;
    private final Duration nameEnquiryValidity;
    private final FaultInjector faults;
    private final EventStore events;
    private final SnapshotStore snapshots;
    private final int snapshotEvery;
    private final Duration settlementWindow;
    private final Map<String, NameEnquiry> nameEnquiries = new ConcurrentHashMap<>();

    public NipService(AccountDirectory accounts, SessionIdGenerator sessionIds,
                      MockBankProperties properties, Clock clock, FaultInjector faults,
                      EventStore events, SnapshotStore snapshots) {
        this.accounts = accounts;
        this.sessionIds = sessionIds;
        this.clock = clock;
        this.faults = faults;
        this.events = events;
        this.snapshots = snapshots;
        this.snapshotEvery = properties.snapshotEvery();
        this.nameEnquiryValidity = properties.nameEnquiryValidity();
        this.settlementWindow = properties.settlementWindow();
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
        for (int attempt = 1; ; attempt++) {
            if (events.findTransfer(request.sessionId()).isPresent()) {
                return response(request.sessionId(), NipResponseCode.DUPLICATE);
            }
            SettlementAccount account = loadAccount();
            TransferRecord record = decide(request, account);
            Instant now = clock.instant();
            Instant settlesAt = record.unclear() ? now.plus(settlementWindow) : now;
            TransferRecorded recorded = new TransferRecorded(request.sessionId(), toMinor(request.amount()),
                    record.reported(), record.actual(), now, settlesAt);
            try {
                events.append(account.version(), recorded);
                snapshotIfDue(SettlementAccount.replay(account.snapshot(), List.of(recorded)));
                return response(request.sessionId(), record.reported());
            } catch (ConcurrentAppendException e) {
                if (attempt == MAX_ATTEMPTS) {
                    return response(request.sessionId(), NipResponseCode.SYSTEM_MALFUNCTION);
                }
            }
        }
    }

    public TransferResponse statusQuery(String sessionId) {
        NipResponseCode status = events.findTransfer(sessionId)
                .map(transfer -> transfer.statusAt(clock.instant()))
                .orElse(NipResponseCode.NOT_FOUND);
        return response(sessionId, status);
    }

    public long settlementBalanceMinor() {
        return loadAccount().balanceMinor();
    }

    public long settlementBalanceMinorAt(Instant at) {
        return SettlementAccount.replay(events.loadAll().stream()
                .filter(event -> !event.occurredAt().isAfter(at))
                .toList()).balanceMinor();
    }

    private SettlementAccount loadAccount() {
        SettlementSnapshot from = snapshots.latest().orElse(SettlementSnapshot.EMPTY);
        return SettlementAccount.replay(from, events.loadAfter(from.version()));
    }

    private void snapshotIfDue(SettlementAccount account) {
        if (account.version() % snapshotEvery != 0) {
            return;
        }
        try {
            snapshots.save(account.snapshot());
        } catch (DataAccessException e) {
            log.warn("Could not save a settlement snapshot at version {}", account.version(), e);
        }
    }

    private TransferRecord decide(TransferRequest request, SettlementAccount account) {
        NameEnquiry enquiry = nameEnquiries.get(request.nameEnquiryRef());
        if (enquiry == null || !clock.instant().isBefore(enquiry.expiresAt())) {
            return TransferRecord.of(NipResponseCode.INVALID_TRANSACTION);
        }
        long amountMinor = toMinor(request.amount());
        if (amountMinor > account.balanceMinor()) {
            return TransferRecord.of(NipResponseCode.INSUFFICIENT_FUNDS);
        }
        return switch (faults.next()) {
            case NONE -> TransferRecord.of(NipResponseCode.APPROVED);
            case BANK_UNAVAILABLE -> TransferRecord.of(NipResponseCode.BANK_NOT_AVAILABLE);
            case PENDING -> unclear(NipResponseCode.IN_PROGRESS);
            case TIMEOUT -> unclear(NipResponseCode.TIMEOUT);
        };
    }

    private TransferRecord unclear(NipResponseCode reported) {
        NipResponseCode actual = faults.lateSuccess() ? NipResponseCode.APPROVED : NipResponseCode.BANK_NOT_AVAILABLE;
        return new TransferRecord(reported, actual, true);
    }

    private static TransferResponse response(String sessionId, NipResponseCode code) {
        return new TransferResponse(sessionId, code.code(), code.description());
    }

    private static long toMinor(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }
}
