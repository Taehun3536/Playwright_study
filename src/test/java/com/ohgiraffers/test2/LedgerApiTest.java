package com.ohgiraffers.test2;

import com.microsoft.playwright.*;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.microsoft.playwright.options.RequestOptions;
import org.junit.jupiter.api.*;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class LedgerApiTest {
    private Playwright playwright;
    private APIRequestContext request;
    private final String BASE_URL = "https://proveny.live/api/v1/ledgers";

    @BeforeAll
    void setup() {
        playwright = Playwright.create();
        request = playwright.request().newContext(new APIRequest.NewContextOptions()
                .setBaseURL(BASE_URL));
    }

    @Test
    @DisplayName("9.9.1 원장 조회 (공개 API) 접근 확인")
    void test9_9_1_LedgerPublicAccess() {
        String passportId = "VALID_PASSPORT_UUID";
        // 인증 토큰 없이 GET 요청
        APIResponse res = request.get("/passports/" + passportId + "/entries");
        assertEquals(200, res.status(), "공개 API이므로 200 OK를 반환해야 합니다.");
    }

    @Test
    @DisplayName("9.9.2 원장 무결성 검증 (valid: true 확인)")
    void test9_9_2_LedgerIntegrityValidation() {
        String passportId = "VALID_PASSPORT_UUID";
        APIResponse res = request.get("/passports/" + passportId + "/verify");
        assertEquals(200, res.status());

        // JSON 파싱 후 valid 필드가 true인지 검증
        JsonObject json = JsonParser.parseString(res.text()).getAsJsonObject();
        assertTrue(json.get("valid").getAsBoolean(), "원장 해시 체인이 무결해야 합니다 (valid=true).");
    }

    @Test
    @DisplayName("존재하지 않거나 잘못된 형식의 패스포트 ID 원장 조회 시 404/400 차단")
    void testInvalidPassportIdLedgerAccess() {
        APIResponse res = request.get("/passports/INVALID-FORMAT-ID-123/entries");
        assertTrue(res.status() == 404 || res.status() == 400, "잘못된 ID는 404 또는 400을 반환해야 합니다.");
    }

    @Test
    @DisplayName("9.9.3 멱등성 키 중복 처리 (동일 결과 반환 확인)")
    void test9_9_3_IdempotencyKeyDuplicate() {
        // 원장 기록 API 경로 (실제 프로젝트 스펙에 맞게 조정 필요)
        String entryEndpoint = "/passports/VALID_PASSPORT_UUID/entries";
        String idempotencyKey = "IDEMP-KEY-" + System.currentTimeMillis();

        RequestOptions opt = RequestOptions.create()
                .setHeader("Idempotency-Key", idempotencyKey)
                .setHeader("Authorization", "Bearer VALID_ADMIN_TOKEN") // 원장 기록은 인증 필요 가정
                .setData(Map.of("action", "RISK_FLAG_ADDED", "details", "LOST"));

        // 첫 번째 요청
        APIResponse firstRes = request.post(entryEndpoint, opt);

        // 두 번째 요청 (동일한 멱등성 키)
        APIResponse secondRes = request.post(entryEndpoint, opt);

        assertTrue(secondRes.status() == 200 || secondRes.status() == 201, "중복 요청이어도 에러가 아닌 성공 상태를 반환해야 합니다.");
        assertEquals(firstRes.text(), secondRes.text(), "멱등성에 의해 두 응답 본문은 정확히 일치해야 합니다.");
    }

    @AfterAll
    void tearDown() {
        if (request != null) request.dispose();
        if (playwright != null) playwright.close();
    }
}
