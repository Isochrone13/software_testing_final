package org.example.mobile;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.FluentWait;

import java.time.Duration;
import java.util.List;

public final class MobileWaits {

    private final WebDriver driver;
    private final Duration timeout;

    public MobileWaits(WebDriver driver, Duration timeout) {
        this.driver = driver;
        this.timeout = timeout;
    }

    public WebElement visible(By locator) {
        // стандартное ожидание видимости
        return wait(timeout).until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    public void click(By locator) {
        // кликаем только когда элемент реально кликабелен
        wait(timeout).until(ExpectedConditions.elementToBeClickable(locator)).click();
    }

    public boolean isPresent(By locator, Duration within) {
        // проверка наличия элемента
        try {
            return !driver.findElements(locator).isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    public boolean clickIfPresent(By locator) {
        return clickIfPresent(locator, timeout);
    }

    public boolean clickIfPresent(By locator, Duration within) {
        // всплыл попап -> кликнули и пошли дальше, не всплыл -> просто продолжаем
        try {
            List<WebElement> els = driver.findElements(locator);
            for (WebElement el : els) {
                if (el.isDisplayed() && el.isEnabled()) {
                    el.click();
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            return false;
        }
    }

    public WebElement anyVisible(Duration within, By... locators) {
        // на случай, если экраны имеют разные id
        return wait(within).until(d -> {
            for (By loc : locators) {
                List<WebElement> els = d.findElements(loc);
                for (WebElement el : els) {
                    try {
                        if (el.isDisplayed()) return el;
                    } catch (StaleElementReferenceException ignored) {}
                }
            }
            return null;
        });
    }

    public boolean waitAny(Duration within, By... locators) {
        // либо находим любой элемент, либо false по таймауту
        try {
            anyVisible(within, locators);
            return true;
        } catch (TimeoutException e) {
            return false;
        }
    }

    private FluentWait<WebDriver> wait(Duration within) {
        // FluentWait даёт polling и список игнорируемых исключений
        return new FluentWait<>(driver)
                .withTimeout(within)
                .pollingEvery(Duration.ofMillis(250))
                .ignoring(NoSuchElementException.class)
                .ignoring(StaleElementReferenceException.class);
    }
}
