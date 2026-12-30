package com.olusegunlight.mockbank.nip.dto;

public record NameEnquiryResponse(String sessionId, String destinationBankCode, String accountNumber,
                                  String accountName, String responseCode) {
}
