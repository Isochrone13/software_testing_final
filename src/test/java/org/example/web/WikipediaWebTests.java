package org.example.web;

import org.example.core.Waits;
import org.example.web.pages.WikipediaArticlePage;
import org.example.web.pages.WikipediaEnglishMainPage;
import org.openqa.selenium.By;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public class WikipediaWebTests extends BaseWebTest {

    // работаем сразу с enwiki, чтобы не зависеть от локали Wikipedia home page и не ловить редиректы на другие языки
    private static final String EN_MAIN = "https://en.wikipedia.org/wiki/Main_Page";

    // отдельный таймаут на всякий случай
    private Duration t() {
        return Duration.ofSeconds(Long.parseLong(System.getProperty("web.timeoutSeconds", "20")));
    }

    @Test
    public void mainPage_loads_hasSearchInput() {
        driver.get(EN_MAIN);

        // firstHeading иногда может не совпасть (редиректы/оверлеи/шаблоны)
        // поэтому тут проверяем более стабильное - наличие поля поиска и title содержит Wikipedia
        new Waits(driver, t()).visible(By.cssSelector("input[name='search'], input#searchInput"));
        Assert.assertTrue(driver.getTitle().toLowerCase().contains("wikipedia"),
                "Page title should contain 'Wikipedia'");
    }

    @DataProvider(name = "articleQueries")
    public Object[][] articleQueries() {
        // параметризованный тест: одним методом проверяю несколько запросов
        return new Object[][]{
                {"Isaac_Newton", "Isaac Newton"},
                {"Atom", "Atom"}
        };
    }

    @Test(dataProvider = "articleQueries")
    public void search_opensArticle_headingMatches(String query, String expectedInHeading) {
        driver.get(EN_MAIN);

        // вся механика поиска внутри страницы, тест только проверяет результат
        WikipediaEnglishMainPage page = new WikipediaEnglishMainPage(driver, t());
        WikipediaArticlePage article = page.searchAndOpenArticle(query, t());

        // базовая проверка - заголовок статьи соответствует ожиданиям
        String heading = article.heading();
        Assert.assertTrue(
                heading.toLowerCase().contains(expectedInHeading.toLowerCase()),
                "Expected heading to contain: " + expectedInHeading + ", but was: " + heading
        );

        // доп. проверка - мы не остались на странице Special:Search
        Assert.assertFalse(
                driver.getCurrentUrl().contains("Special:Search"),
                "Should not stay on Special:Search page"
        );
    }

    @Test
    public void searchGibberish_showsNoResults() {
        // намеренно мусорный запрос, чтобы гарантированно получить no results
        String q = "asdasdflkjasdflkj1234567890";
        String encoded = URLEncoder.encode(q, StandardCharsets.UTF_8);

        // открываем Special:Search напрямую, чтобы не зависеть от UI поиска и локали
        String url = "https://en.wikipedia.org/w/index.php?title=Special:Search&fulltext=1&search=" + encoded;
        driver.get(url);

        By noResults = By.cssSelector(".mw-search-nonefound, .searchresults .mw-search-nonefound");
        By anyResult = By.cssSelector(".mw-search-results li .mw-search-result-heading a");

        // ждём один из двух исходов:
        // - появилось сообщение ничего не найдено
        // - появились результаты (если вдруг запрос совпал)
        new WebDriverWait(driver, t()).until(d ->
                !d.findElements(noResults).isEmpty() || !d.findElements(anyResult).isEmpty()
        );

        Assert.assertTrue(
                !driver.findElements(noResults).isEmpty(),
                "Expected 'no results' message for gibberish query"
        );
    }

    @Test
    public void randomArticle_opensAnyArticle_hasHeading() {
        // Special:Random - удобный сценарий проверить что открывается статья
        driver.get("https://en.wikipedia.org/wiki/Special:Random");

        WikipediaArticlePage article = new WikipediaArticlePage(driver, t());
        String heading = article.heading();

        // минимальные sanity-checks
        Assert.assertTrue(heading != null && !heading.isBlank(), "Random article heading should not be blank");
        Assert.assertTrue(driver.getCurrentUrl().contains("/wiki/"), "Random article URL should contain /wiki/");
    }
}
