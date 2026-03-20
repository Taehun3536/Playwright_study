package com.ohgiraffers.test.pages;

import com.microsoft.playwright.Page;

public class LoginPage {
    private final Page page;

    // 생성자: 테스트 클래스에서 전달해주는 page를 받습니다.
    public LoginPage(Page page) {
        this.page = page;
    }

    public void login(String username, String password) {
        page.navigate("https://www.saucedemo.com/");

        // 아이디와 비밀번호 입력
        page.locator("[data-test=\"username\"]").fill(username);
        page.locator("[data-test=\"password\"]").fill(password);

        // 로그인 버튼 클릭
        page.locator("[data-test=\"login-button\"]").click();
    }
}
