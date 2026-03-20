package com.ohgiraffers.test;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;

public class PlaywrightPractice {
    public static void main(String[] args) {
        try (Playwright playwright = Playwright.create()) {
            // 브라우저를 실행할 때 headless를 false로 하면 화면이 뜹니다!
            Browser browser = playwright.chromium().launch(
                    new BrowserType.LaunchOptions().setHeadless(false).setSlowMo(500)
            );

            Page page = browser.newPage();
            page.navigate("https://www.google.com");

            page.locator("textarea[name='q']").fill("Playwright Java");

            System.out.println("현재 주소: " + page.url());

            Thread.sleep(3000); // 눈으로 확인하기 위해 잠시 대기
            browser.close();
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}
