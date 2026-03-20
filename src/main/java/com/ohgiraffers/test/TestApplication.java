package com.ohgiraffers.test;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class TestApplication {
    public static void main(String[] args) {
        try (Playwright playwright = Playwright.create()) {
            // headless(false)를 설정해야 브라우저 화면이 보입니다.
            Browser browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(false));
            Page page = browser.newPage();
            page.navigate("https://playwright.dev/java");

            System.out.println("페이지 제목: " + page.title());

            // 3초간 대기 후 종료 (눈으로 확인하기 위함)
            Thread.sleep(3000);
            browser.close();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

}
