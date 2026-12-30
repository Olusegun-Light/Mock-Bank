package com.olusegunlight.mockbank.account;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

@Component
public class AccountDirectory {

    private static final List<BeneficiaryAccount> ACCOUNTS = List.of(
            new BeneficiaryAccount("999001", "0123456789", "TUNDE BAKARE"),
            new BeneficiaryAccount("999001", "0234567891", "NGOZI EZE"),
            new BeneficiaryAccount("999002", "0345678912", "BOLA ADEYEMI"));

    private final Map<String, BeneficiaryAccount> byKey = ACCOUNTS.stream()
            .collect(Collectors.toUnmodifiableMap(a -> key(a.bankCode(), a.accountNumber()), Function.identity()));

    public Optional<BeneficiaryAccount> find(String bankCode, String accountNumber) {
        return Optional.ofNullable(byKey.get(key(bankCode, accountNumber)));
    }

    private static String key(String bankCode, String accountNumber) {
        return bankCode + ":" + accountNumber;
    }
}
