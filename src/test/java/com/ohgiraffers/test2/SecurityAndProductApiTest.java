package com.ohgiraffers.test2;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.RequestOptions;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class SecurityAndProductApiTest {
    private Playwright playwright;
    private APIRequestContext request;
    private final String BASE_URL = "https://proveny.live/";
    private String userToken;

    @BeforeAll
    void setup() {
        playwright = Playwright.create();
        request = playwright.request().newContext(new APIRequest.NewContextOptions()
                .setBaseURL(BASE_URL)
                .setExtraHTTPHeaders(Map.of("Content-Type", "application/json")));

        // 코드잼 계정 정보를 활용해 실제 사용 가능한 토큰을 가져옵니다.
        this.userToken = "Bearer " + fetchAccessToken("qwer@test.1234", "Qwer1234");
    }

    private String fetchAccessToken(String email, String password) {
        APIResponse response = request.post("login", RequestOptions.create()
                .setData(Map.of("email", email, "password", password)));
        if (response.status() == 200) {
            JsonObject json = JsonParser.parseString(response.text()).getAsJsonObject();
            return json.get("accessToken").getAsString();
        }
        return "FAIL";
    }

    // --- 9.1 인증 엣지 케이스 ---
    @Test @DisplayName("헤더에 인증 토큰 누락 시 접근 차단 (401)")
    void testAuthMissingToken() {
        APIResponse res = request.get("mypage"); // 헤더 없이 요청
        assertEquals(401, res.status(), "토큰 누락 시 401을 반환해야 합니다.");
    }

    @Test @DisplayName("로그인 시 빈 값(Null/Empty) 전송 시 에러 처리 (400)")
    void testLoginEmptyFields() {
        APIResponse res = request.post("login", RequestOptions.create()
                .setData(Map.of("email", "", "password", "")));
        assertEquals(400, res.status(), "필수 필드 누락 시 400 Bad Request 반환");
    }

    @ParameterizedTest
    @ValueSource(strings = {"short", "lowercaseonly123", "UPPERCASEONLY!", "12345678", "no!speci@l", "' OR 1=1 --"})
    @DisplayName("9.1.2 다양한 비정상 비밀번호 패턴 가입 차단 확인 (400)")
    void testInvalidPasswords(String password) {
        APIResponse res = request.post("signup", RequestOptions.create().setData(Map.of(
                "email", "test" + System.currentTimeMillis() + "@test.com",
                "password", password, "phone", "010-1111-2222")));
        assertNotEquals(200, res.status(), "보안 규칙에 어긋나는 비밀번호는 차단되어야 합니다.");
    }

    // --- 9.1 인증 & 권한 (Security) ---
    @Test @DisplayName("9.1.1 회원가입/로그인/토큰발급 정상 흐름")
    void test9_1_1() {
        String email = "test" + System.currentTimeMillis() + "@test.com";
        APIResponse res = request.post("signup", RequestOptions.create().setData(Map.of(
                "email", email, "password", "Admin1234!", "phone", "010-1111-2222")));
        assertEquals(200, res.status());
    }

    @Test @DisplayName("9.1.4 만료 토큰 차단 확인 (401)")
    void test9_1_4() {
        APIResponse res = request.get("mypage", RequestOptions.create()
                .setHeader("Authorization", "Bearer expired_token_value"));
        assertEquals(401, res.status());
    }

    @Test @DisplayName("9.1.5 테넌트 격리 위반 차단 (403)")
    void test9_1_5() {
        APIResponse res = request.get("admin/memberships", RequestOptions.create()
                .setHeader("Authorization", userToken).setQueryParam("tenantId", "other-uuid"));
        assertEquals(403, res.status());
    }

    @Test @DisplayName("9.1.8 역할 자기 승격 시도 차단")
    void test9_1_8() {
        APIResponse res = request.post("admin/memberships/my-id/roles/ADMIN",
                RequestOptions.create().setHeader("Authorization", userToken));
        assertNotEquals(200, res.status(), "보안 결함: 일반 사용자가 스스로 ADMIN 승격이 가능합니다.");
    }

    // --- 9.2 온보딩 (Onboarding) ---
    @Test @DisplayName("9.2.3 PDF 외 파일 업로드 거부 (400)")
    void test9_2_3() {
        APIResponse res = request.post("onboarding/evidences/complete", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("fileName", "test.png", "contentType", "image/png")));
        assertEquals(400, res.status());
    }

    @Test @DisplayName("9.2.6 중복 조직명 신청 거부 (409)")
    void test9_2_6() {
        APIResponse res = request.post("onboarding/applications", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("orgName", "ALREADY_EXIST_NAME", "type", "BRAND", "country", "KR")));
        assertEquals(409, res.status());
    }

    // --- 9.3 제품 발행 & 관리 (Product) ---
    @Test @DisplayName("9.3.1 제품 단건 발행 및 해시 64자 검증")
    void test9_3_1() {
        // 해시 길이 부족 시 실패(400) 검증 포함
        APIResponse failRes = request.post("products/minted", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("serialNumber", "SN-FAIL", "modelName", "M", "manufacturedAt", "2026-03-16T00:00:00Z", "componentRootHash", "short")));
        assertEquals(400, failRes.status());

        // 정상 발행 성공(200)
        APIResponse successRes = request.post("products/minted", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("serialNumber", "SN-"+System.currentTimeMillis(), "modelName", "QA-Model", "manufacturedAt", "2026-03-16T00:00:00Z", "componentRootHash", "a".repeat(64))));
        assertEquals(200, successRes.status());
    }

    @Test @DisplayName("9.3.6 제품 재폐기 시도 차단 (409)")
    void test9_3_6() {
        String voidedId = "ALREADY_VOIDED_ID"; // 실제 폐기된 ID 필요
        APIResponse res = request.post("products/passports/" + voidedId + "/void", RequestOptions.create()
                .setHeader("Authorization", userToken).setData(Map.of("reason", "LEGAL_ISSUE")));
        assertEquals(409, res.status());
    }

    @Test @DisplayName("9.3.9 소유자가 아닌 유저의 리스크 신고 거부 (403)")
    void test9_3_9() {
        String otherPassportId = "OTHER_USER_ID";
        APIResponse res = request.post("products/passports/" + otherPassportId + "/risk/stolen",
                RequestOptions.create().setHeader("Authorization", userToken));
        assertEquals(403, res.status());
    }

    @Test @DisplayName("시리얼 번호 중복 발행 차단 (409)")
    void testDuplicateSerialNumber() {
        String sameSerial = "DUPLICATE-SN-001";
        Map<String, String> data = Map.of("serialNumber", sameSerial, "modelName", "M1", "manufacturedAt", "2026-03-16T00:00:00Z", "componentRootHash", "a".repeat(64));
        // 1차 발행 시도
        request.post("products/minted", RequestOptions.create().setHeader("Authorization", userToken).setData(data));
        // 2차 발행 시도 (동일 데이터)
        APIResponse res = request.post("products/minted", RequestOptions.create().setHeader("Authorization", userToken).setData(data));
        assertEquals(409, res.status(), "중복된 시리얼 번호는 409 Conflict 반환");
    }

    @Test @DisplayName("미래 날짜(제조일자) 입력 방지 (400)")
    void testFutureManufacturedDate() {
        APIResponse res = request.post("products/minted", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("serialNumber", "SN-FUTURE", "modelName", "M", "manufacturedAt", "2100-01-01T00:00:00Z", "componentRootHash", "a".repeat(64))));
        assertEquals(400, res.status(), "제조일자는 미래일 수 없습니다.");
    }

    // 9.8 구매 클레임 엣지 케이스 ---
    @Test @DisplayName("이미 처리된 클레임 재요청 차단 (409)")
    void testDuplicateClaim() {
        String processedClaimId = "ALREADY_PROCESSED_CLAIM_ID";
        APIResponse res = request.post("claims/" + processedClaimId + "/process",
                RequestOptions.create().setHeader("Authorization", userToken));
        assertEquals(409, res.status(), "이미 완료/반려된 클레임은 다시 처리할 수 없습니다.");
    }

    @Test
    @DisplayName("로그인 시 존재하지 않는 계정 및 틀린 비밀번호 방어 (401/400)")
    void testLoginInvalidCredentials() {
        // 1. 없는 이메일
        APIResponse res1 = request.post("login", RequestOptions.create()
                .setData(Map.of("email", "notfound123@test.com", "password", "Qwer1234!")));
        assertTrue(res1.status() == 401 || res1.status() == 400, "없는 계정은 인증 실패해야 함");

        // 2. 존재하는 이메일 + 틀린 비밀번호
        APIResponse res2 = request.post("login", RequestOptions.create()
                .setData(Map.of("email", "qwer@test.1234", "password", "WrongPassword!")));
        assertTrue(res2.status() == 401 || res2.status() == 400, "틀린 비밀번호는 인증 실패해야 함");
    }

    @Test @DisplayName("비정상적인 이메일 형식 가입 차단 (400)")
    void testInvalidEmailFormatSignup() {
        APIResponse res = request.post("signup", RequestOptions.create().setData(Map.of(
                "email", "invalid-email-format", // @ 없음
                "password", "Admin1234!", "phone", "010-1111-2222")));
        assertEquals(400, res.status(), "이메일 형식이 아니면 400 반환");
    }

    @Test @DisplayName("사업자 번호 양식 위반 시 조직 신청 거부 (400) - 버그 재현")
    void testInvalidBusinessNumberOnboarding() {
        // 오늘 수동 QA에서 발견한 "사업자 번호 양식 위반해도 통과됨" 버그를 막기 위한 코드
        APIResponse res = request.post("onboarding/applications", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("orgName", "Test Org", "type", "BRAND", "country", "KR", "businessNumber", "123-456-WRONG")));

        assertNotEquals(200, res.status(), "사업자 번호 양식이 틀리면 신청이 거부되어야 합니다.");
    }

    @Test @DisplayName("5개 초과 파일 업로드 거부 (400)")
    void testExceedMaxFileUploads() {
        // 다중 파일 업로드 API가 있다고 가정 (경로는 스펙에 맞게 수정 필요)
        APIResponse res = request.post("onboarding/evidences/complete", RequestOptions.create()
                .setHeader("Authorization", userToken)
                .setData(Map.of("fileNames", java.util.List.of("1.pdf", "2.pdf", "3.pdf", "4.pdf", "5.pdf", "6.pdf"))));
        assertEquals(400, res.status(), "최대 파일 업로드 개수(5개)를 초과할 수 없습니다.");
    }


    @Test
    @DisplayName("다른 테넌트의 동일 시리얼 번호는 허용됨 (200)")
    void testSameSerialDifferentTenantAllowed() {
        // 시리얼 번호는 '테넌트 내에서만 유니크'해야 합니다.
        // A 브랜드에서 만든 SN-001을 B 브랜드에서도 만들 수 있어야 함.
        String sameSerial = "SN-GLOBAL-001";
        String anotherTenantToken = "Bearer ANOTHER_TENANT_TOKEN"; // 다른 브랜드의 토큰이라 가정

        APIResponse res = request.post("products/minted", RequestOptions.create()
                .setHeader("Authorization", anotherTenantToken)
                .setData(Map.of("serialNumber", sameSerial, "modelName", "M", "manufacturedAt", "2026-03-16T00:00:00Z", "componentRootHash", "a".repeat(64))));

        // 이 코드가 200이 나와야 멀티 테넌시(Multi-Tenancy) 구조가 정상인 것입니다.
        assertEquals(200, res.status(), "다른 브랜드는 동일한 시리얼 번호를 쓸 수 있어야 합니다.");
    }

    @Test
    @DisplayName("도난 신고(STOLEN)된 제품에 중복 도난 신고 차단 (409)")
    void testDuplicateStolenReport() {
        String stolenPassportId = "ALREADY_STOLEN_PASSPORT_ID";
        APIResponse res = request.post("products/passports/" + stolenPassportId + "/risk/stolen",
                RequestOptions.create().setHeader("Authorization", userToken));
        assertEquals(409, res.status(), "이미 도난 신고된 상태에서 중복 신고는 거부되어야 합니다.");
    }

    @AfterAll
    void tearDown() {
        if (request != null) request.dispose();
        if (playwright != null) playwright.close();
    }
}
