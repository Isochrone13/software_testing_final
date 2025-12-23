package org.example.mobile;

import io.appium.java_client.AppiumBy;
import io.appium.java_client.android.AndroidDriver;
import org.openqa.selenium.*;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.openqa.selenium.support.ui.ExpectedCondition;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.*;

import java.time.Duration;
import java.util.List;

import static java.util.Collections.singletonList;

public class WikipediaAndroidTests {

    // driver создаём один раз на класс, чтобы не тратить время на новую сессию для каждого теста
    private AndroidDriver driver;

    // UI_TIMEOUT - быстрые ожидания появления элементов
    // NET_TIMEOUT - длинные ожидания результатов поиска/контента (там реально сеть/рендер)
    private WebDriverWait waitUi;
    private WebDriverWait waitNet;

    private static final Duration UI_TIMEOUT = Duration.ofSeconds(40);
    private static final Duration NET_TIMEOUT = Duration.ofSeconds(90);

    // пропускаем onboarding / dialogs
    private static final By ONBOARDING_SKIP =
            AppiumBy.id("org.wikipedia:id/fragment_onboarding_skip_button");

    // список входов в поиск
    private static final List<By> HOME_SEARCH_ENTRYPOINTS = List.of(
            AppiumBy.id("org.wikipedia:id/search_container"),
            AppiumBy.id("org.wikipedia:id/search_card"),
            AppiumBy.id("org.wikipedia:id/search_bar"),

            // более широкий вариант: любой кликабельный ресурс с "search" в id
            AppiumBy.androidUIAutomator("new UiSelector().resourceIdMatches(\".*:id/.*search.*\").clickable(true)"),

            // fallback по тексту/локали
            AppiumBy.androidUIAutomator("new UiSelector().textContains(\"Search\")"),
            AppiumBy.androidUIAutomator("new UiSelector().textContains(\"Поиск\")"),

            // fallback по content-desc (accessibility)
            AppiumBy.androidUIAutomator("new UiSelector().descriptionContains(\"Search\")")
    );

    // Якоря - чтобы понять мы точно на экране поиска
    private static final List<By> SEARCH_SCREEN_ANCHORS = List.of(
            AppiumBy.id("org.wikipedia:id/search_src_text"),
            AppiumBy.id("org.wikipedia:id/search_query"),
            AppiumBy.id("org.wikipedia:id/search_text"),
            AppiumBy.id("org.wikipedia:id/searchEditText"),
            AppiumBy.id("org.wikipedia:id/search_bar_text"),

            AppiumBy.id("org.wikipedia:id/search_close_btn"),
            AppiumBy.id("org.wikipedia:id/search_close_button"),
            AppiumBy.id("org.wikipedia:id/search_close"),

            AppiumBy.id("org.wikipedia:id/search_toolbar"),

            AppiumBy.className("android.widget.EditText"),
            AppiumBy.className("android.widget.AutoCompleteTextView"),

            AppiumBy.androidUIAutomator(
                    "new UiSelector().classNameMatches(\".*(EditText|AutoCompleteTextView).*\" )" +
                            ".resourceIdMatches(\".*:id/.*search.*\")"
            )
    );

    // Почти то же самое, но заточено именно под поле ввода, нужно получать WebElement поля и печатать туда
    private static final List<By> SEARCH_FIELD_VARIANTS = List.of(
            AppiumBy.id("org.wikipedia:id/search_src_text"),
            AppiumBy.id("org.wikipedia:id/search_query"),
            AppiumBy.id("org.wikipedia:id/search_text"),
            AppiumBy.id("org.wikipedia:id/searchEditText"),
            AppiumBy.id("org.wikipedia:id/search_bar_text"),
            AppiumBy.className("android.widget.EditText"),
            AppiumBy.className("android.widget.AutoCompleteTextView"),
            AppiumBy.androidUIAutomator(
                    "new UiSelector().classNameMatches(\".*(EditText|AutoCompleteTextView).*\" )" +
                            ".enabled(true)"
            )
    );

    // В идеале у результата есть title, но иногда проще кликать контейнер
    private static final By RESULT_TITLE = AppiumBy.id("org.wikipedia:id/page_list_item_title");
    private static final By RESULT_CONTAINER = AppiumBy.id("org.wikipedia:id/page_list_item_container");

    // Якоря статьи - не заголовок, потому что title может появляться/исчезать/меняться
    // WebView/контейнер - более надёжный признак, что статья реально открылась
    private static final List<By> ARTICLE_ANCHORS = List.of(
            AppiumBy.id("org.wikipedia:id/page_web_view"),
            AppiumBy.id("org.wikipedia:id/page_container"),
            AppiumBy.id("org.wikipedia:id/page_fragment"),
            AppiumBy.className("android.webkit.WebView"),
            AppiumBy.androidUIAutomator("new UiSelector().className(\"android.webkit.WebView\")")
    );

    @BeforeClass
    public void beforeClass() {
        // создаю Appium сессию
        driver = MobileDriverFactory.createAndroidDriver();

        // implicit wait = 0, иначе findElements/findElement могут ждать сами по себе и перемножать таймауты
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);

        // waitUi - для интерфейса, waitNet - для длинных результатов, статей)
        waitUi = new WebDriverWait(driver, UI_TIMEOUT);
        waitNet = new WebDriverWait(driver, NET_TIMEOUT);

        // приводим приложение к устойчивому стартовому состоянию
        prepareHomeState();
    }

    @AfterClass(alwaysRun = true)
    public void afterClass() {
        // закрываем сессию, иначе Appium/adb останутся висеть
        if (driver != null) driver.quit();
    }

    @BeforeMethod
    public void beforeMethod() {
        // Иногда между тестами приложение остаётся в фоне - активируем явно
        try { driver.activateApp("org.wikipedia"); } catch (Exception ignored) {}
        prepareHomeState();
    }

    @Test
    public void app_starts_andHomeSearchIsVisible() {
        // проверяем, что на домашнем экране есть вход в поиск
        Assert.assertTrue(isAnyVisible(HOME_SEARCH_ENTRYPOINTS), "Expected search entrypoint on Home/Explore");
    }

    @Test
    public void search_opens_andSearchFieldExists() {
        // проверяем можем ли мы открыть поиск и там действительно есть поле
        openSearchScreen();
        WebElement field = waitAnyPresent(waitUi, SEARCH_FIELD_VARIANTS);
        Assert.assertNotNull(field, "Expected search field to exist on Search screen");
    }

    @Test
    public void search_typingPopularQuery_showsAtLeastOneResult() {
        // проверка - печать запроса -> появляются результаты
        WebElement field = openSearchAndGetField();

        typeInto(field, "Isaac_Newton");

        waitNet.until(d -> resultsCount() > 0);
        Assert.assertTrue(resultsCount() > 0, "Expected at least one search result");
    }

    @Test
    public void search_openFirstResult_articleOpens_andBackReturnsToResults() {
        // проверка - открыл статью, вернулся назад - снова вижу результаты
        WebElement field = openSearchAndGetField();

        typeInto(field, "Albert_Einstein");

        waitNet.until(d -> resultsCount() > 0);
        clickFirstResultSafely();

        waitNet.until(d -> isAnyVisible(ARTICLE_ANCHORS));
        Assert.assertTrue(isAnyVisible(ARTICLE_ANCHORS), "Expected article page (WebView/container) to be visible");

        driver.navigate().back();

        // после back иногда нужен момент на перерисовку списка
        waitNet.until(d -> resultsCount() > 0);
        Assert.assertTrue(resultsCount() > 0, "Expected results list after back");
    }

    private void prepareHomeState() {
        // 1) закрыть попапы/онбординг
        dismissBlockingStuff();

        // 2) вернуться назад до домашнего экрана, если нас перенесло не на ту страницу
        backToHomeIfNeeded();

        // 3) ещё раз закрыть попапы (они могут появиться уже после back)
        dismissBlockingStuff();

        // 4) дождаться, что реально видим вход в поиск
        waitUi.until(d -> isAnyVisible(HOME_SEARCH_ENTRYPOINTS));
    }

    // Стабильное открытие поиска: несколько попыток + разные entrypoints
    private void openSearchScreen() {
        dismissBlockingStuff();

        // если уже на поиске - не делаем лишних движений
        if (isAnyPresent(SEARCH_SCREEN_ANCHORS)) return;

        TimeoutException last = null;

        // Бывают флейки - тап не сработал, экран не успел обновиться, попап перекрыл, поэтому делаем несколько попыток
        for (int attempt = 1; attempt <= 4; attempt++) {
            try {
                backToHomeIfNeeded();
                dismissBlockingStuff();

                // ждём любой возможный вход в поиск и тапаем
                WebElement entry = waitAnyVisible(waitUi, HOME_SEARCH_ENTRYPOINTS);
                safeTap(entry);

                dismissBlockingStuff();

                // короткое ожидание именно якорей поиска (не тянем 40 секунд на каждый retry)
                WebDriverWait shortWait = new WebDriverWait(driver, Duration.ofSeconds(10));
                shortWait.until(d -> isAnyPresent(SEARCH_SCREEN_ANCHORS));
                return;

            } catch (TimeoutException e) {
                last = e;
                sleep(400);
            } catch (WebDriverException e) {
                // на мобиле иногда прилетает random WebDriverException - делаем паузу и повторяем
                sleep(500);
            }
        }

        // если всё-таки не открыли поиск - возвращаем ошибку
        throw new TimeoutException("Search screen did not open after retries. " +
                "currentPackage=" + safeGetPackage() + ", currentActivity=" + safeGetActivity(), last);
    }

    private WebElement openSearchAndGetField() {
        // открываем поиск и возвращаем элемент поля ввода
        openSearchScreen();
        WebElement field = waitAnyPresent(waitUi, SEARCH_FIELD_VARIANTS);

        // на некоторых девайсах без явного тапа клавиатура/фокус не появляются
        safeTap(field);
        return field;
    }

    private int resultsCount() {
        // Количество результатов считаем “по простому”, сначала по title, если он не найден - по контейнерам.
        try {
            int byTitle = driver.findElements(RESULT_TITLE).size();
            if (byTitle > 0) return byTitle;

            int byContainer = driver.findElements(RESULT_CONTAINER).size();
            return byContainer;
        } catch (Exception e) {
            return 0;
        }
    }

    private void clickFirstResultSafely() {
        // делаем несколько попыток + fallback на контейнер
        for (int attempt = 1; attempt <= 5; attempt++) {
            try {
                List<WebElement> titles = driver.findElements(RESULT_TITLE);
                if (!titles.isEmpty()) {
                    safeClickWithTapFallback(titles.get(0));
                    return;
                }

                List<WebElement> containers = driver.findElements(RESULT_CONTAINER);
                if (!containers.isEmpty()) {
                    safeClickWithTapFallback(containers.get(0));
                    return;
                }

                // если внезапно список ещё не появился - ждём
                waitNet.until(d -> resultsCount() > 0);
            } catch (StaleElementReferenceException e) {
                sleep(250);
            } catch (WebDriverException e) {
                sleep(350);
                if (attempt == 5) throw e;
            }
        }
        throw new NoSuchElementException("No result elements found to click");
    }

    private void typeInto(WebElement field, String text) {
        // на случай, если поле не в фокусе или clear не срабатывает.
        safeTap(field);

        try { field.click(); } catch (Exception ignored) {}
        try { field.clear(); } catch (Exception ignored) {}

        field.sendKeys(text);

        // скрываю клавиатуру, чтобы она не перекрывала результаты/кнопки
        try { driver.hideKeyboard(); } catch (Exception ignored) {}
    }

    private void dismissBlockingStuff() {
        // циклический клинер попапов:
        long end = System.currentTimeMillis() + 8_000;

        while (System.currentTimeMillis() < end) {
            boolean didSomething = false;

            didSomething |= clickIfVisible(ONBOARDING_SKIP);

            // системные Android диалоги
            didSomething |= clickIfVisible(AppiumBy.id("android:id/button2"));
            didSomething |= clickIfVisible(AppiumBy.id("android:id/button1"));

            // типовые кнопки в диалогах Wikipedia
            didSomething |= clickIfVisible(AppiumBy.id("org.wikipedia:id/positiveButton"));
            didSomething |= clickIfVisible(AppiumBy.id("org.wikipedia:id/negativeButton"));
            didSomething |= clickIfVisible(AppiumBy.id("org.wikipedia:id/primary_button"));
            didSomething |= clickIfVisible(AppiumBy.id("org.wikipedia:id/secondary_button"));
            didSomething |= clickIfVisible(AppiumBy.id("org.wikipedia:id/close_button"));
            didSomething |= clickIfVisible(AppiumBy.id("org.wikipedia:id/dismiss_button"));

            // если ничего не закрыли — выходим сразу, не ждём 8 секунд
            if (!didSomething) return;

            sleep(250);
        }
    }

    private void backToHomeIfNeeded() {
        // если не видим Home_search entrypoint → жмём back несколько раз.
        for (int i = 0; i < 6; i++) {
            if (isAnyVisible(HOME_SEARCH_ENTRYPOINTS)) return;
            try { driver.navigate().back(); } catch (Exception ignored) {}
            sleep(250);
        }
    }

    private void safeClickWithTapFallback(WebElement el) {
        // обычный click иногда падает (перекрытие, хитрый элемент), тогда делаем точечный тап через W3C actions.
        try {
            el.click();
        } catch (WebDriverException e) {
            safeTap(el);
        }
    }

    private void safeTap(WebElement el) {
        // тап по центру элемента
        try {
            Rectangle r = el.getRect();
            int x = r.getX() + r.getWidth() / 2;
            int y = r.getY() + r.getHeight() / 2;

            PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "finger");
            Sequence tap = new Sequence(finger, 1);
            tap.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), x, y));
            tap.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
            tap.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));

            driver.perform(singletonList(tap));
        } catch (Exception ignored) {
            // если actions не сработали — пробуем обычный click как fallback
            try { el.click(); } catch (Exception ignored2) {}
        }
    }

    private boolean clickIfVisible(By by) {
        // если элемента нет или он не видим - просто false
        try {
            List<WebElement> els = driver.findElements(by);
            if (els.isEmpty()) return false;

            WebElement el = els.get(0);
            if (!el.isDisplayed()) return false;

            safeClickWithTapFallback(el);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isAnyVisible(List<By> variants) {
        // Проверка - виден ли хоть один локатор
        // Используем для определения состояния экрана (дом/поиск/статья).
        for (By by : variants) {
            try {
                List<WebElement> els = driver.findElements(by);
                if (!els.isEmpty() && els.get(0).isDisplayed()) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private boolean isAnyPresent(List<By> variants) {
        // То же самое, что и выше, только без требования isDisplayed()
        for (By by : variants) {
            try {
                if (!driver.findElements(by).isEmpty()) return true;
            } catch (Exception ignored) {}
        }
        return false;
    }

    private WebElement waitAnyPresent(WebDriverWait wait, List<By> variants) {
        // ждём, что появится любой элемент из списка
        return wait.until(anyPresent(variants));
    }

    private WebElement waitAnyVisible(WebDriverWait wait, List<By> variants) {
        // ждём, что станет видимым любой элемент из списка
        return wait.until(anyVisible(variants));
    }

    private ExpectedCondition<WebElement> anyPresent(List<By> variants) {
        // возвращаем первый найденный элемент (без видимости)
        return d -> {
            for (By by : variants) {
                try {
                    List<WebElement> els = d.findElements(by);
                    if (!els.isEmpty()) return els.get(0);
                } catch (Exception ignored) {}
            }
            return null;
        };
    }

    private ExpectedCondition<WebElement> anyVisible(List<By> variants) {
        // возвращаем первый видимый элемент
        return d -> {
            for (By by : variants) {
                try {
                    List<WebElement> els = d.findElements(by);
                    if (!els.isEmpty() && els.get(0).isDisplayed()) return els.get(0);
                } catch (Exception ignored) {}
            }
            return null;
        };
    }

    private String safeGetPackage() {
        // если тест упал, полезно видеть, в каком пакете мы оказались
        try { return driver.getCurrentPackage(); } catch (Exception e) { return "unknown"; }
    }

    private String safeGetActivity() {
        // Для диагностики: какая activity активна в момент фейла
        try { return driver.currentActivity(); } catch (Exception e) { return "unknown"; }
    }

    private void sleep(long ms) {
        // маленькая пауза между ретраями
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }
}
