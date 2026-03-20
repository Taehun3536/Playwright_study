package com.ohgiraffers.test2;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.RequestOptions;
import org.junit.jupiter.api.*;
import java.util.Map;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class WorkflowApiTest {
    private Playwright playwright;
    private APIRequestContext request;
    private final String BASE_URL = "https://proveny.live/api/v1/workflows";
    private String userToken;
    private final String TEST_PASSPORT_ID = "test-passport-uuid";

    @BeforeAll
    void setup() {
        playwright = Playwright.create();
        request = playwright.request().newContext(new APIRequest.NewContextOptions()
                .setBaseURL(BASE_URL)
                .setExtraHTTPHeaders(Map.of("Content-Type", "application/json")));
        this.userToken = "Bearer VALID_USER_TOKEN";
    }

    // --- 9.4 이전 (Transfer) ---
    @Test @DisplayName("9.4.5 만료된 이전 수락 시도 차단 (410)")
    void test9_4_5_ExpiredTransfer() {
        String expiredTransferId = "EXPIRED_TRANSFER_UUID";
        APIResponse res = request.post("/transfers/" + expiredTransferId + "/accept",
                RequestOptions.create().setHeader("Authorization", userToken));
        assertEquals(410, res.status(), "만료된 이전은 410 Gone을 반환해야 합니다.");
    }

    @Test @DisplayName("9.4.6 이전 수락 무차별 대입 5회 실패 차단 (429)")
    void test9_4_6_BruteForceBlock() {
        String activeTransferId = "ACTIVE_TRANSFER_UUID";
        for(int i=0; i<5; i++) {
            request.post("/transfers/" + activeTransferId + "/accept",
                    RequestOptions.create().setHeader("Authorization", userToken).setData(Map.of("qrNonce", "WRONG_NONCE")));
        }
        APIResponse blockedRes = request.post("/transfers/" + activeTransferId + "/accept",
                RequestOptions.create().setHeader("Authorization", userToken).setData(Map.of("qrNonce", "WRONG_NONCE")));
        assertEquals(429, blockedRes.status(), "5회 실패 시 429 반환");
    }

    @Test @DisplayName("9.4.7 대기중인 이전이 있을 때 새 이전 생성 거부 (409)")
    void test9_4_7_DuplicatePendingTransfer() {
        APIResponse res = request.post("/passports/" + TEST_PASSPORT_ID + "/transfers",
                RequestOptions.create().setHeader("Authorization", userToken).setData(Map.of("acceptMethod", "QR")));
        assertEquals(409, res.status(), "이미 대기중인 이전이 있으면 409 Conflict 반환");
    }

    // --- 9.4 상태 엣지 케이스 ---
    @Test @DisplayName("리스크 플래그(STOLEN/LOST)가 있는 패스포트 이전 시도 차단 (403/409)")
    void testTransferRiskFlagPassport() {
        String stolenPassportId = "STOLEN_PASSPORT_UUID";
        APIResponse res = request.post("/passports/" + stolenPassportId + "/transfers",
                RequestOptions.create().setHeader("Authorization", userToken).setData(Map.of("acceptMethod", "CODE")));
        assertNotEquals(200, res.status(), "도난/분실 신고된 제품은 소유권을 이전할 수 없어야 합니다.");
    }

    // --- 9.5 출하 (Shipment) ---
    @Test @DisplayName("9.5.3 이미 RELEASED 상태인 패스포트 재출하 거부 (409)")
    void test9_5_3_DuplicateShipment() {
        APIResponse res = request.post("/passports/" + TEST_PASSPORT_ID + "/shipments/release",
                RequestOptions.create().setHeader("Authorization", userToken));
        assertTrue(res.status() == 409 || res.status() == 400, "재출하 시도 시 에러가 발생해야 합니다.");
    }

    // --- 9.5 조회 엣지 케이스 ---
    @Test @DisplayName("출하 목록 조회 시 비정상적인 페이징 파라미터 방어 (400)")
    void testShipmentListInvalidPaging() {
        APIResponse res = request.get("/shipments", RequestOptions.create()
                .setHeader("Authorization", userToken).setQueryParam("size", "-10"));
        assertEquals(400, res.status(), "페이징 size 파라미터가 음수일 경우 400을 반환해야 합니다.");
    }

    // --- 9.6 서비스 요청 (Service Request) ---
    @Test @DisplayName("9.6.6 중복 서비스 요청 차단 (409)")
    void test9_6_6_DuplicateServiceRequest() {
        APIResponse res = request.post("/service-requests",
                RequestOptions.create().setHeader("Authorization", userToken)
                        .setData(Map.of("passportId", TEST_PASSPORT_ID, "serviceType", "REPAIR")));
        assertEquals(409, res.status(), "진행 중인 서비스 요청이 있을 때 409 반환");
    }

    // --- 9.6 상태 엣지 케이스 ---
    @Test @DisplayName("이미 수락(ACCEPTED)된 서비스 요청 취소 시도 차단 (409)")
    void testCancelAcceptedServiceRequest() {
        String acceptedRequestId = "ACCEPTED_SERVICE_REQ_UUID";
        APIResponse res = request.post("/service-requests/" + acceptedRequestId + "/cancel",
                RequestOptions.create().setHeader("Authorization", userToken).setData(Map.of("reason", "Changed my mind")));
        assertEquals(409, res.status(), "수락된 서비스 요청은 사용자가 임의로 취소할 수 없어야 합니다.");
    }

    // --- 9.7 파트너 (Partner Link) ---
    @Test @DisplayName("9.7.5 자기 자신을 파트너로 링크 생성 시도 거부 (400/409)")
    void test9_7_5_SelfPartnerLinkDenied() {
        String myTenantId = "MY_TENANT_UUID";
        APIResponse res = request.post("/partner-links",
                RequestOptions.create().setHeader("Authorization", userToken)
                        .setData(Map.of("sourceTenantId", myTenantId, "targetTenantId", myTenantId)));
        assertNotEquals(200, res.status(), "자기 자신을 파트너로 등록할 수 없습니다.");
    }

    // --- 9.7 비즈니스 로직 및 버그 검증 ---
    @Test @DisplayName("파트너 링크 90일 초과 만료일 지정 시 차단 (400)")
    void testPartnerLinkExceeds90Days() {
        APIResponse res = request.post("/partner-links", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("targetTenantId", "TARGET_TENANT", "expirationDate", "2026-12-31T00:00:00Z")));
        assertEquals(400, res.status(), "파트너 링크는 90일을 초과하여 설정할 수 없습니다.");
    }

    @Test @DisplayName("🐞 [버그 검증] 서비스(SERVICE) 타입 파트너에게 유통 등록 시도 차단")
    void testDistributionToServicePartner() {
        String servicePartnerTenantId = "SERVICE_TENANT_UUID"; // 오늘 QA 시 문제됐던 서비스 업체 ID
        APIResponse res = request.post("/distributions", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("targetTenantId", servicePartnerTenantId, "passportIds", List.of(TEST_PASSPORT_ID))));

        assertNotEquals(200, res.status(), "유통(Distribution)은 RETAIL에만 가능하며, SERVICE 업체에는 차단되어야 합니다.");
    }

    @AfterAll
    void tearDown() {
        if (request != null) request.dispose();
        if (playwright != null) playwright.close();
    }
}
