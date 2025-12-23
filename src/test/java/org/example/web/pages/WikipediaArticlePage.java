package org.example.web.pages;

import org.example.core.Waits;
import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

import java.time.Duration;
import java.util.List;

public final class WikipediaArticlePage {
    private final WebDriver driver;
    private final Waits waits;

    // Заголовок может рендериться по-разному, поэтому несколько селекторов одним cssSelector
    private final By heading = By.cssSelector(
            "#firstHeading, h1#firstHeading, h1.mw-first-heading, h1#section_0"
    );

    // Параграфы статьи - беру первый нормальный абзац (часто нужен для доп. проверок/демо)
    private final By paragraphs = By.cssSelector("#mw-content-text .mw-parser-output > p");

    public WikipediaArticlePage(WebDriver driver, Duration timeout) {
        this.driver = driver;
        this.waits = new Waits(driver, timeout);
    }

    // Заголовок открытой страницы/статьи
    public String heading() {
        // waits.visible гарантирует, что мы реально дождались загрузки контента
        return waits.visible(heading).getText();
    }

    // Текст первого абзаца (не пустого)
    public String firstParagraphText() {
        // сначала убеждаюсь, что мы точно на статье (по заголовку)
        waits.visible(heading);

        List<WebElement> ps = driver.findElements(paragraphs);
        for (WebElement p : ps) {
            String text = p.getText();
            if (text != null && !text.isBlank()) {
                return text.trim();
            }
        }

        // бывает, что первые <p> пустые
        return "";
    }
}
