package org.example.web.pages;

import org.example.core.Waits;
import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

public final class WikipediaEnglishMainPage {
    private final WebDriver driver;
    private final Waits waits;
    private final Duration timeout;

    // Заголовок статьи на enwiki может быть разным (старый/новый шаблон)
    private final By pageHeading = By.cssSelector("#firstHeading, h1#firstHeading, h1.mw-first-heading, h1#section_0");

    // Поле поиска - на страницах статьи есть searchInput, на некоторых шаблонах - name=search
    private final By searchInput = By.cssSelector("input[name='search'], input#searchInput, form#searchform input[name='search']");

    // Первый результат на странице результатов поиска
    private final By firstSearchResult = By.cssSelector(".mw-search-result-heading a, ul.mw-search-results li a");

    // Ссылка на Portal:Contents
    private final By contentsLink = By.cssSelector("a[title='Portal:Contents'], a[title='Portal:Contents/Introduction']");

    public WikipediaEnglishMainPage(WebDriver driver, Duration timeout) {
        this.driver = driver;
        this.timeout = timeout;
        this.waits = new Waits(driver, timeout);
    }

    public String heading() {
        return waits.visible(pageHeading).getText();
    }

    /**
     * Устойчивый поиск:
     * - вводим запрос
     * - жмём Enter
     * - если открылся список результатов — кликаем первый результат
     * - если сразу открылась статья — просто ждём заголовок
     */
    public WikipediaArticlePage searchAndOpenArticle(String query, Duration timeout) {
        // Дожидаемся полной готовности документа
        waitDocumentReadySilently();

        // Ввод с ретраем на stale
        typeQueryAndSubmitWithRetry(query, 2);

        // ждём: либо заголовок статьи, либо появление результатов
        new WebDriverWait(driver, this.timeout).until(d ->
                !d.findElements(pageHeading).isEmpty() || !d.findElements(firstSearchResult).isEmpty()
        );

        // если это страница результатов — открываем первый результат
        if (!driver.findElements(firstSearchResult).isEmpty()) {
            // не кеширую элемент: сразу кликаю по свежему найденному
            driver.findElement(firstSearchResult).click();
            waits.visible(pageHeading);
        } else {
            // уже на статье
            waits.visible(pageHeading);
        }

        return new WikipediaArticlePage(driver, timeout);
    }

    public WikipediaArticlePage openContentsPortal(Duration timeout) {
        waits.clickable(contentsLink).click();
        return new WikipediaArticlePage(driver, timeout);
    }

    private void typeQueryAndSubmitWithRetry(String query, int attempts) {
        RuntimeException last = null;

        for (int attempt = 1; attempt <= attempts; attempt++) {
            try {
                // каждый шаг через locator, чтобы не держать stale WebElement
                waits.visible(searchInput);

                WebElement input = driver.findElement(searchInput);
                input.click();

                // clear иногда тоже может бросать stale - поэтому всё внутри try
                input.clear();

                input.sendKeys(query, Keys.ENTER);
                return;

            } catch (StaleElementReferenceException e) {
                last = e;
                // небольшая пауза, чтобы DOM успел стабилизироваться
                sleep(150);
            } catch (WebDriverException e) {
                last = e;
                sleep(150);
            }
        }

        // если после ретраев не получилось — падаем с последней ошибкой
        throw last != null ? last : new WebDriverException("Failed to type query into search field");
    }

    private void waitDocumentReadySilently() {
        try {
            if (!(driver instanceof JavascriptExecutor js)) return;

            new WebDriverWait(driver, this.timeout).until(d -> {
                try {
                    Object state = js.executeScript("return document.readyState");
                    return "complete".equals(state) || "interactive".equals(state);
                } catch (Exception ignored) {
                    return true; // если JS недоступен/падает - не блокируем тест
                }
            });
        } catch (Exception ignored) {
            // если не сработало, просто продолжаем
        }
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
