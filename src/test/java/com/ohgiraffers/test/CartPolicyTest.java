package com.ohgiraffers.test;

import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Page;
import com.ohgiraffers.test.Base.BaseTest;
import com.ohgiraffers.test.pages.LoginPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class CartPolicyTest extends BaseTest {

    @Test
    @DisplayName("세션 기반 장바구니 독립성 검증")
    void sessionBasedCartIsolationTest() {

        // 단말 A
        BrowserContext contextA = browser.newContext();
        Page pageA = contextA.newPage();
        LoginPage loginA = new LoginPage(pageA);

        loginA.login("standard_user", "secret_sauce");
        pageA.locator("[data-test=\"add-to-cart-sauce-labs-backpack\"]").click();

        // 단말 B
        BrowserContext contextB = browser.newContext();
        Page pageB = contextB.newPage();
        LoginPage loginB = new LoginPage(pageB);

        loginB.login("standard_user", "secret_sauce");

        // 장바구니 이동
        pageB.locator("[data-test=\"shopping-cart-link\"]").click();

        // 🔎 검증: B에는 아무 상품도 없어야 함 (세션 독립 가정)
        assertThat(pageB.locator(".cart_item")).hasCount(0);

        contextA.close();
        contextB.close();
    }

    @Test
    @DisplayName("계정 기반 장바구니 공유 정책 검증")
    void accountBasedCartSharingTest() {

        // 단말 A
        BrowserContext contextA = browser.newContext();
        Page pageA = contextA.newPage();
        LoginPage loginA = new LoginPage(pageA);

        loginA.login("standard_user", "secret_sauce");
        pageA.locator("[data-test=\"add-to-cart-sauce-labs-backpack\"]").click();

        // 단말 B
        BrowserContext contextB = browser.newContext();
        Page pageB = contextB.newPage();
        LoginPage loginB = new LoginPage(pageB);

        loginB.login("standard_user", "secret_sauce");

        // 장바구니 이동
        pageB.locator("[data-test=\"shopping-cart-link\"]").click();

        // 🔎 검증: A에서 담은 상품이 B에서도 보여야 함 (계정 공유 가정)
        assertThat(pageB.locator(".cart_item")).hasCount(1);

        contextA.close();
        contextB.close();
    }
}
