package com.ohgiraffers.test;

import com.ohgiraffers.test.Base.BaseTest;
import com.ohgiraffers.test.pages.LoginPage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

public class SauceDemoTest extends BaseTest {

    @Test
    @DisplayName("장바구니 담기 후 삭제 테스트")
    void addToCartAndRemoveTest() {
        // 1. LoginPage 객체 생성 (부모 클래스의 page를 넘겨줌)
        LoginPage loginPage = new LoginPage(page);

        // 2. 로그인을 실행합니다.
        loginPage.login("standard_user", "secret_sauce");

        // 3. 메인 화면(Inventory) 동작들
        page.locator("[data-test=\"add-to-cart-sauce-labs-backpack\"]").click();
        page.locator("[data-test=\"shopping-cart-link\"]").click();
        page.locator("[data-test=\"remove-sauce-labs-backpack\"]").click();

        // 4. 검증: 장바구니에 아이템이 없는지 확인
        assertThat(page.locator(".shopping_cart_badge")).isHidden();
    }
}
