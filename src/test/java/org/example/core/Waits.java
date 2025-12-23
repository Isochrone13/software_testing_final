package org.example.core;

import org.openqa.selenium.*;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;

public final class Waits {
    // Обёртка над WebDriverWait
    private final WebDriver driver;
    private final Duration timeout;

    public Waits(WebDriver driver, Duration timeout) {
        this.driver = driver;
        this.timeout = timeout;
    }

    public WebElement visible(By locator) {
        // Дожидаемся, что элемент реально виден
        return new WebDriverWait(driver, timeout)
                .until(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    public WebElement clickable(By locator) {
        // Ждём, что элемент виден и доступен для взаимодействия (для клика)
        return new WebDriverWait(driver, timeout)
                .until(ExpectedConditions.elementToBeClickable(locator));
    }

    public boolean gone(By locator) {
        // Ждём исчезновения элемента (например, лоадер - возвращает true, когда элемент невидим/отсутствует)
        return new WebDriverWait(driver, timeout)
                .until(ExpectedConditions.invisibilityOfElementLocated(locator));
    }

    public boolean containsText(By locator, String text) {
        // Ждём, что в элементе появился текст (или подстрока)
        return new WebDriverWait(driver, timeout)
                .until(ExpectedConditions.textToBePresentInElementLocated(locator, text));
    }

    public void until(BooleanSupplierWithWebDriver condition) {
        // Универсальный wait для любых других случаев
        new WebDriverWait(driver, timeout).until(d -> condition.getAsBoolean(d));
    }

    @FunctionalInterface
    public interface BooleanSupplierWithWebDriver {
        boolean getAsBoolean(WebDriver d);
    }
}
