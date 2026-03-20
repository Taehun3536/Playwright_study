package com.ohgiraffers.test2;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.*;
import java.nio.file.Paths;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class AuthTest {
    private Playwright playwright;
    private Browser browser;
    private BrowserContext context;
    private Page page;
    private final String BASE_URL = "https://proveny.live";

    @BeforeAll
    void launchBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(false).setSlowMo(500));
    }

    @BeforeEach
    void setup() {
        context = browser.newContext();
        page = context.newPage();

        // [코드잼 로그인]
        page.navigate(BASE_URL + "/");
        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("로그인").setExact(true)).click();
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("name@company.com")).fill("qwer@test.1234");
        page.getByRole(AriaRole.TEXTBOX, new Page.GetByRoleOptions().setName("••••••••")).fill("Qwer1234");
        page.getByRole(AriaRole.BUTTON, new Page.GetByRoleOptions().setName("로그인")).click();
        page.waitForURL(BASE_URL + "/**");
    }

    @Test @DisplayName("9.1.2 비밀번호 유효성 가이드 확인")
    void test9_1_2() {
        page.navigate(BASE_URL + "/signup");
        page.locator("input[type='password']").fill("short");
        page.locator("button:has-text('회원가입')").click();
        assertThat(page.locator(".error-message")).containsText("비밀번호 규칙");
    }

    @Test @DisplayName("9.1.3 이메일 중복 한글 메시지 확인")
    void test9_1_3() {
        page.navigate(BASE_URL + "/signup");
        page.locator("input[type='email']").fill("qwer@gmail.com");
        page.locator("button:has-text('회원가입')").click();
        assertThat(page.locator("text=이미 등록된 이메일")).isVisible();
    }

    @Test @DisplayName("이메일 .123 도메인 가입 차단 확인")
    void testInvalidEmail() {
        page.navigate(BASE_URL + "/signup");
        page.locator("input[type='email']").fill("test@test.123");
        page.locator("button:has-text('회원가입')").click();
        assertThat(page.locator("text=형식이 아닙니다")).isVisible();
    }

    @AfterEach
    void tearDown() { context.close(); }

    @AfterAll
    void closeBrowser() { playwright.close(); }
}
