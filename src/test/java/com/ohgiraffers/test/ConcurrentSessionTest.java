package com.ohgiraffers.test;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.ohgiraffers.test.Base.BaseTest;
import com.ohgiraffers.test.pages.LoginPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class ConcurrentSessionTest extends BaseTest {

    @Test
    @DisplayName("동일 계정 동시 로그인 시 세션 정책 검증")
    void sessionPolicyTest() {

        // 단말 A
        BrowserContext contextA = browser.newContext();
        Page pageA = contextA.newPage();
        LoginPage loginA = new LoginPage(pageA);

        loginA.login("standard_user", "secret_sauce");
        assertThat(pageA).hasURL("https://www.saucedemo.com/inventory.html");

        // 단말 B
        BrowserContext contextB = browser.newContext();
        Page pageB = contextB.newPage();
        LoginPage loginB = new LoginPage(pageB);

        loginB.login("standard_user", "secret_sauce");
        assertThat(pageB).hasURL("https://www.saucedemo.com/inventory.html");

        // A 세션 유효성 재확인
        pageA.reload();

        System.out.println("A 현재 URL: " + pageA.url());

        // 정책에 따라 아래 assertion 활성화
        // assertThat(pageA).hasURL("https://www.saucedemo.com/");

        contextA.close();
        contextB.close();
    }

    @Test
    @DisplayName("다중 브라우저 환경 로그인 호환성 테스트")
    void multiBrowserLoginTest() {

        BrowserType[] browsers = {
                playwright.chromium(),
                playwright.firefox(),
                playwright.webkit()
        };

        for (BrowserType browserType : browsers) {
            Browser browser = browserType.launch(
                    new BrowserType.LaunchOptions().setHeadless(false)
            );

            Page page = browser.newPage();
            LoginPage loginPage = new LoginPage(page);

            loginPage.login("standard_user", "secret_sauce");
            assertThat(page).hasURL("https://www.saucedemo.com/inventory.html");

            browser.close();
        }
    }
}
