package org.example.web;

import io.github.bonigarcia.wdm.WebDriverManager;
import org.example.core.Config;
import org.openqa.selenium.WebDriver;

import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;

import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;

import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;

import java.util.Locale;

public final class WebDriverFactory {

    private WebDriverFactory() {
    }

    public static WebDriver create() {
        String browser = Config.getOrNull("browser");
        if (browser == null) browser = Config.get("web.browser");

        browser = browser.trim();

        // headless можно переопределить через -Dheadless=true/false, иначе берём web.headless из конфига
        boolean headless = Boolean.parseBoolean(
                System.getProperty("headless", Config.get("web.headless"))
        );

        // switch по браузеру: одно место, где контролируется вся cборка драйвера
        return switch (browser.toLowerCase(Locale.ROOT)) {
            case "firefox" -> createFirefox(headless);
            case "chrome" -> createChrome(headless);
            case "edge", "msedge" -> createEdge(headless);
            default -> throw new IllegalArgumentException("Unsupported browser: " + browser);
        };
    }

    private static WebDriver createChrome(boolean headless) {
        // WebDriverManager сам скачивает chromedriver под версию Chrome
        WebDriverManager.chromedriver().setup();

        ChromeOptions options = new ChromeOptions();

        // headless=new - современный headless режим хрома
        if (headless) options.addArguments("--headless=new");

        // фиксирую размер окна (иначе в headless может быть мобильная верстка)
        options.addArguments("--window-size=1365,900");

        // на некоторых системах без этого бывают странности с отрисовкой
        options.addArguments("--disable-gpu");

        // фиксирую язык на en-US, чтобы не упираться в локаль ОС
        options.addArguments("--lang=en-US");

        return new ChromeDriver(options);
    }

    private static WebDriver createFirefox(boolean headless) {
        if (System.getProperty("webdriver.gecko.logfile") == null) {
            System.setProperty("webdriver.gecko.logfile", "target/geckodriver.log");
        }

        // 1) если webdriver.gecko.driver задан — работаем офлайн (без WDM)
        // 2) иначе WebDriverManager сам скачает драйвер
        String geckoDriverPath = System.getProperty("webdriver.gecko.driver");
        if (geckoDriverPath == null || geckoDriverPath.isBlank()) {
            geckoDriverPath = Config.getOrNull("web.gecko.driverPath");
        }
        if (geckoDriverPath != null && !geckoDriverPath.isBlank()) {
            System.setProperty("webdriver.gecko.driver", geckoDriverPath.trim());
        } else {
            WebDriverManager.firefoxdriver().setup();
        }

        FirefoxOptions options = new FirefoxOptions();
        if (headless) options.addArguments("-headless");

        // принудительно en-US, чтобы тексты/форматы не зависели от системы
        options.addPreference("intl.accept_languages", "en-US,en");
        options.addPreference("intl.locale.requested", "en-US");

        // если Firefox установлен нестандартно (например, portable), тогда можно указать бинарник через webdriver.firefox.bin или web.firefox.bin
        String firefoxBin = System.getProperty("webdriver.firefox.bin");
        if (firefoxBin == null || firefoxBin.isBlank()) {
            firefoxBin = Config.getOrNull("web.firefox.bin");
        }
        if (firefoxBin != null && !firefoxBin.isBlank()) {
            options.setBinary(firefoxBin.trim());
        }

        // размер окна через аргументы
        options.addArguments("--width=1365");
        options.addArguments("--height=900");

        return new FirefoxDriver(options);
    }

    private static WebDriver createEdge(boolean headless) {
        EdgeOptions options = new EdgeOptions();

        if (headless) options.addArguments("--headless=new");
        options.addArguments("--window-size=1365,900");
        options.addArguments("--disable-gpu");
        options.addArguments("--lang=en-US");

        // Edge - WDM иногда не может скачать msedgedriver (сетевые ограничения)
        // 1) если задан путь вручную — используем его
        // 2) иначе пробуем WebDriverManager
        String edgeDriverPath = System.getProperty("webdriver.edge.driver");
        if (edgeDriverPath == null || edgeDriverPath.isBlank()) {
            edgeDriverPath = Config.getOrNull("web.edge.driverPath");
        }

        if (edgeDriverPath != null && !edgeDriverPath.isBlank()) {
            System.setProperty("webdriver.edge.driver", edgeDriverPath.trim());
            return new EdgeDriver(options);
        }

        // если сети нет - ошибка с инструкцией как починить офлайн
        try {
            WebDriverManager.edgedriver().setup();
            return new EdgeDriver(options);
        } catch (RuntimeException e) {
            throw new IllegalStateException(
                    "Не удалось настроить msedgedriver через WebDriverManager (похоже, нет доступа к msedgedriver.azureedge.net). " +
                            "Решение: скачай msedgedriver.exe вручную и запусти с -Dwebdriver.edge.driver=ПУТЬ_К_EXE",
                    e
            );
        }
    }
}
