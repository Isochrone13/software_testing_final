# Тестирование сервисов и приложений - итоговый проект

Автоматизированные UI-тесты для:
- **Web**: Wikipedia (Selenium WebDriver + TestNG)
- **Mobile**: Android-приложение Wikipedia (Appium + TestNG)
---

## Структура проекта

```
src/test/java/org/example
  core/
    Config.java
    Waits.java

  web/
    BaseWebTest.java
    WebDriverFactory.java
    WikipediaWebTests.java
    pages/
      WikipediaArticlePage.java
      WikipediaEnglishMainPage.java

  mobile/
    MobileDriverFactory.java
    MobileWaits.java
    WikipediaAndroidTests.java
```

---

## Стек

- Java **23**
- TestNG
- Selenium WebDriver (+ WebDriverManager)
- Appium Java Client
- Appium Server **2.x**
- Android SDK / adb (эмулятор или реальное устройство)

---

# Механизм работы

## 1) Конфигурация: `core/Config.java`

Два источника настроек (приоритет сверху вниз):

1. **System properties** (`-Dключ=значение`) — удобно для CI/локальных запусков.
2. **`config.properties`** в `src/test/resources` — дефолты.

Если ключ передан через `-D...`, он перекрывает значение из файла.

Примеры:
- `-Dweb.browser=firefox`
- `-Dheadless=true`
- `-Dweb.timeoutSeconds=20`
- `-Dmobile.udid=emulator-5554`
- `-Dmobile.noReset=true`

## 2) Жизненный цикл TestNG (в целом)

1. Создаётся экземпляр тест-класса.
2. Вызывается `@BeforeClass` (1 раз на класс).
3. Для каждого `@Test`:
   - `@BeforeMethod` (если есть)
   - выполнение теста
   - `@AfterMethod` (если есть)
4. `@AfterClass` (1 раз на класс).

---

## 3) Web: создание драйвера и прогон

### 3.1 Драйвер: `web/WebDriverFactory.java`

Фабрика:
- выбирает браузер по `browser` или `web.browser`
- выбирает headless по `-Dheadless` или `web.headless`
- создаёт `ChromeDriver` / `FirefoxDriver` / `EdgeDriver`
- для Chrome/Firefox/Edge использует WebDriverManager (если не задан путь к драйверу вручную).

### 3.2 База: `web/BaseWebTest.java`

`BaseWebTest` делает 2 вещи:
- `@BeforeClass`: создаёт `driver` и читает `web.timeoutSeconds`
- `@AfterClass`: корректно закрывает браузер через `driver.quit()`

То есть один браузер на класс `WikipediaWebTests`.

### 3.3 Page Object’ы: `web/pages/*`

- `WikipediaEnglishMainPage.searchAndOpenArticle()`:
  - ввод запроса в поле поиска + `ENTER`
  - ожидание: либо сразу открылась статья, либо открылась выдача
  - если выдача — клик по первому результату

- `WikipediaArticlePage`:
  - `heading()` — заголовок статьи
  - `firstParagraphText()` — первый непустой абзац (опционально)

### 3.4 Web тесты: `web/WikipediaWebTests.java`

- `mainPage_loads_hasSearchInput`
- `search_opensArticle_headingMatches` (DataProvider: несколько запросов)
- `searchGibberish_showsNoResults`
- `randomArticle_opensAnyArticle_hasHeading`

---

## 4) Mobile: создание драйвера и прогон

### 4.1 Драйвер: `mobile/MobileDriverFactory.java`

Создаёт `AndroidDriver` с `UiAutomator2Options`.

Ключевые настройки для стабильности:
- `appPackage=org.wikipedia`
- `appActivity=org.wikipedia.main.MainActivity`
- `appWaitActivity="*"` (не завязано на конкретную activity)
- `autoGrantPermissions`, `disableWindowAnimation`, `forceAppLaunch`
- увеличенные таймауты uiautomator2/adb для реального устройства

### 4.2 Почему `implicitlyWait = 0`

Implicit wait на мобиле часто делает ожидания непредсказуемыми (особенно вместе с `WebDriverWait`).
Поэтому:
- `driver.manage().timeouts().implicitlyWait(Duration.ZERO);`
- ожидания делаются явными `WebDriverWait`/`FluentWait`.

### 4.3 Ожидания: `mobile/MobileWaits.java`

Обёртка над `FluentWait`:
- `visible(locator)`
- `click(locator)`
- `clickIfPresent(locator)` — мягко закрывать попапы, если они появились
- `anyVisible(...)` — поддержка альтернативных локаторов (разные версии UI)

### 4.4 Mobile тесты: `mobile/WikipediaAndroidTests.java`

Идея: тест-класс сам “стабилизирует” приложение перед каждым тестом.

- `@BeforeClass`:
  - создаёт `AndroidDriver`
  - отключает implicit wait
  - создаёт `waitUi` и `waitNet`
  - `prepareHomeState()` — приводит к домашнему состоянию

- `@BeforeMethod`:
  - `activateApp("org.wikipedia")` (если приложение было в фоне)
  - снова `prepareHomeState()`

Сценарии:
- `app_starts_andHomeSearchIsVisible`
- `search_opens_andSearchFieldExists`
- `search_typingPopularQuery_showsAtLeastOneResult`
- `search_openFirstResult_articleOpens_andBackReturnsToResults`


---

# Тесты

Цель тестов — проверить **критические пользовательские сценарии** без авторизации и без зависимости от “внутренней” бизнес‑логики: навигация/поиск/открытие контента.

## Web (Selenium) — `web/WikipediaWebTests`

### 1) `mainPage_loads_hasSearchInput`
Что проверяем:
- главная страница enwiki реально открылась (по факту — браузер загрузил документ);
- есть доступная строка поиска (ищу по нескольким вариантам селектора);
- title страницы содержит `Wikipedia` (простая sanity‑проверка, что мы не попали на заглушку/ошибку/редирект).

Почему так:
- `firstHeading` на Main Page иногда ведёт себя нестабильно из-за редиректов/оверлеев/разных шаблонов, поэтому проверка “поиска + title” надёжнее.

### 2) `search_opensArticle_headingMatches` (DataProvider)
Что проверяю:
- пользователь вводит запрос (например `Isaac_Newton`, `Atom`) и отправляет поиск Enter’ом;
- если открылась выдача — открывается **первый результат**;
- на странице статьи заголовок (`h1`) содержит ожидаемое имя;
- мы не остались на `Special:Search` (т.е. действительно перешли в статью).

Почему так:
- поиск на Wikipedia может вести сразу в статью (redirect) или в список результатов — тест покрывает оба пути.

### 3) `searchGibberish_showsNoResults`
Что проверяем:
- при заведомо “мусорном” запросе показывается блок `no results`.

Почему так:
- это негативный сценарий, который подтверждает, что поиск не “ломается” и корректно сообщает, что ничего не найдено.

### 4) `randomArticle_opensAnyArticle_hasHeading`
Что проверяем:
- `Special:Random` открывает **какую-то** статью;
- заголовок статьи не пустой;
- URL соответствует формату `/wiki/...` (значит это статья, а не спецстраница).

Почему так:
- это быстрый smoke на “контент открывается”, без зависимости от конкретного запроса.

---

## Mobile (Appium) — `mobile/WikipediaAndroidTests`

Мобильные тесты сделаны так, чтобы быть устойчивыми к:
- онбордингу/диалогам/разным локалям;
- различным entrypoint’ам поиска в UI (википедия периодически меняет разметку);
- лагам сети и отрисовки (для этого разделены `waitUi` и `waitNet`).

### 1) `app_starts_andHomeSearchIsVisible`
Что проверяем:
- приложение запущено и мы на экране, где реально есть вход в поиск (Explore/Home);
- найден хотя бы один “вход” в поиск из списка локаторов.

Зачем:
- это smoke на старт приложения и “мы не зависли на онбординге/попапе/пустом экране”.

### 2) `search_opens_andSearchFieldExists`
Что проверяем:
- по клику на entrypoint поиска открывается экран поиска;
- на экране поиска есть поле ввода (тоже по набору вариантов локаторов).

Зачем:
- это ключевой пользовательский сценарий: поиск должен открываться и быть интерактивным.

### 3) `search_typingPopularQuery_showsAtLeastOneResult`
Что проверяем:
- ввод запроса в поле поиска;
- появляется хотя бы один результат (по `page_list_item_title` или контейнеру результата).

Зачем:
- подтверждение, что поиск не пустой, сеть/контент подгружаются и список результатов реально отображается.

### 4) `search_openFirstResult_articleOpens_andBackReturnsToResults`
Что проверяем:
- ввод запроса → есть результаты;
- открываю первый результат;
- статья действительно открылась (жду “якоря статьи”: WebView/контейнер, а не заголовок, который может быть нестабильным);
- нажимаю Back;
- снова вижу результаты (то есть навигация назад работает корректно).

Зачем:
- это “сквозной” e2e‑сценарий: поиск → статья → возврат, максимально близко к реальному поведению пользователя.

---

## Что специально сделано для устойчивости (anti‑flaky)

- **Implicit wait = 0**: все ожидания явные, чтобы не было “умножения” таймаутов.
- **Списки альтернативных локаторов**: Wikipedia часто меняет id/разметку — поэтому в тестах не один локатор, а набор.
- **`prepareHomeState()`**: перед тестами приводим приложение к предсказуемому состоянию (закрываем диалоги, возвращаемся на Home).
- **`safeTap()`**: на мобиле `element.click()` иногда не срабатывает — тап через W3C actions обычно стабильнее.

---

# Требуемое окружение

## JDK
- **JDK 23**
```bash
java -version
```

## Для Web-тестов
- Chrome / Firefox / Edge
- (опционально) интернет, чтобы WebDriverManager мог скачать драйверы

## Для Mobile-тестов
- Android Studio (SDK + Emulator) или реальное устройство
- Android SDK Platform Tools (adb)
- Node.js 18+ (LTS) / 20+
- Appium Server 2.x
- UiAutomator2 driver для Appium

Проверки:
```bash
adb version
appium -v
```

Установка драйвера:
```bash
appium driver install uiautomator2
```

---

# Запуск Web-тестов

## IDE (IntelliJ IDEA)
1. Открой `web/WikipediaWebTests.java`
2. Запусти как TestNG
3. При необходимости добавь VM options:
   - `-Dheadless=true`
   - `-Dweb.browser=chrome`
   - `-Dweb.timeoutSeconds=20`

## Maven (пример)
```bash
mvn -Dtest=org.example.web.WikipediaWebTests test
```

С параметрами:
```bash
mvn -Dtest=org.example.web.WikipediaWebTests test \
  -Dweb.browser=chrome -Dheadless=true -Dweb.timeoutSeconds=20
```
---

# Запуск Mobile-тестов (Appium + Android)

## 0) Устройство / эмулятор

### Реальное устройство
1. Включи **Developer options** и **USB debugging**
2. Подключи телефон
3. Проверь:
```bash
adb devices
```
4. Установи Wikipedia (Google Play или APK из официального источника)

### Эмулятор
1. Создай AVD в Android Studio
2. Запусти
3. Проверь:
```bash
adb devices
```
Обычно UDID: `emulator-5554`.

## 1) Запуск Appium Server
```bash
appium
```

## 2) Запуск mobile тестов

### IDE
1. Открой `mobile/WikipediaAndroidTests.java`
2. Запусти как TestNG

### Maven (пример)
```bash
mvn -Dtest=org.example.mobile.WikipediaAndroidTests test
```

С параметрами:
```bash
mvn -Dtest=org.example.mobile.WikipediaAndroidTests test \
  -Dmobile.udid=emulator-5554 -Dmobile.deviceName=Android -Dmobile.noReset=true
```

---

# Пример CI

Обычно:
- **Web** гоняют в headless на GitHub Actions.
- **Mobile** — либо эмулятор в CI, либо self-hosted runner с реальным девайсом.

## GitHub Actions: Web (headless) — пример

`.github/workflows/web-tests.yml`:

```yaml
name: web-tests
on:
  push:
  pull_request:

jobs:
  web:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Set up JDK 23
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "23"

      - name: Run Web tests (headless)
        run: |
          mvn -Dtest=org.example.web.WikipediaWebTests test -Dheadless=true -Dweb.browser=chrome
```

## GitHub Actions: Mobile (эмулятор) — пример

```yaml
name: mobile-tests
on:
  workflow_dispatch:

jobs:
  android:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Set up JDK 23
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: "23"

      - name: Set up Node
        uses: actions/setup-node@v4
        with:
          node-version: "20"

      - name: Install Appium + driver
        run: |
          npm i -g appium
          appium driver install uiautomator2

      - name: Start Appium
        run: |
          nohup appium --log appium.log &
          sleep 3

      - name: Run emulator + tests
        uses: reactivecircus/android-emulator-runner@v2
        with:
          api-level: 34
          target: google_apis
          arch: x86_64
          script: |
            adb devices
            mvn -Dtest=org.example.mobile.WikipediaAndroidTests test -Dmobile.udid=emulator-5554 -Dmobile.deviceName=Android -Dmobile.noReset=true
```
