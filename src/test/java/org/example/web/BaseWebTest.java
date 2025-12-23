package org.example.web;

import org.example.core.Config;
import org.openqa.selenium.WebDriver;
import org.testng.annotations.*;

import java.time.Duration;

public abstract class BaseWebTest {

    // общий драйвер на весь класс тестов (одна сессия браузера)
    protected WebDriver driver;

    // общий таймаут для ожиданий/страниц
    protected Duration timeout;

    @BeforeClass(alwaysRun = true)
    public void setUp() {
        // создаём браузер по настройкам (chrome/firefox/edge + headless)
        this.driver = WebDriverFactory.create();

        // таймауты держу в конфиге, чтобы не хардкодить по тестам
        this.timeout = Config.getDurationSeconds("web.timeoutSeconds");
    }

    @AfterClass(alwaysRun = true)
    public void tearDown() {
        // важно закрывать драйвер всегда, иначе:
        // - браузеры будут копиться
        // - CI будет зависать на “висящих” процессах
        if (driver != null) {
            driver.quit();
        }
    }
}
