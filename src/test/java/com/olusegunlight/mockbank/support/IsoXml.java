package com.olusegunlight.mockbank.support;

public final class IsoXml {

    private IsoXml() {
    }

    public static String pacs008(String endToEndId, String currency, String amount, String account) {
        return """
                <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.008.001.08">
                  <FIToFICstmrCdtTrf>
                    <GrpHdr>
                      <MsgId>MSG-1</MsgId>
                      <CreDtTm>2026-12-31T10:00:00+01:00</CreDtTm>
                      <NbOfTxs>1</NbOfTxs>
                    </GrpHdr>
                    <CdtTrfTxInf>
                      <PmtId><EndToEndId>%s</EndToEndId></PmtId>
                      <IntrBkSttlmAmt Ccy="%s">%s</IntrBkSttlmAmt>
                      <Cdtr><Nm>TUNDE BAKARE</Nm></Cdtr>
                      <CdtrAcct><Id><Othr><Id>%s</Id></Othr></Id></CdtrAcct>
                      <CdtrAgt><FinInstnId><ClrSysMmbId><MmbId>999001</MmbId></ClrSysMmbId></FinInstnId></CdtrAgt>
                      <RmtInf><Ustrd>Rent</Ustrd></RmtInf>
                    </CdtTrfTxInf>
                  </FIToFICstmrCdtTrf>
                </Document>
                """.formatted(endToEndId, currency, amount, account);
    }

    public static String pacs028(String originalEndToEndId) {
        return """
                <Document xmlns="urn:iso:std:iso:20022:tech:xsd:pacs.028.001.03">
                  <FIToFIPmtStsReq>
                    <GrpHdr>
                      <MsgId>STS-1</MsgId>
                      <CreDtTm>2026-12-31T10:05:00+01:00</CreDtTm>
                    </GrpHdr>
                    <TxInf><OrgnlEndToEndId>%s</OrgnlEndToEndId></TxInf>
                  </FIToFIPmtStsReq>
                </Document>
                """.formatted(originalEndToEndId);
    }
}
