package org.example.mobile;

import io.appium.java_client.android.AndroidDriver;
import io.appium.java_client.android.options.UiAutomator2Options;
import org.example.core.Config;

import java.net.URI;
import java.time.Duration;

public final class MobileDriverFactory {

    private MobileDriverFactory() {
        // утилитарный класс, инстансы не нужны
    }

    public static AndroidDriver createAndroidDriver() {
        // Appium server URL
        String serverUrl = read("mobile.appiumServerUrl", "http://127.0.0.1:4723");

        // Для реального девайса udid обязателен (берём из `adb devices`)
        String udid = read("mobile.udid", "");

        // deviceName для Appium формально обязателен, но значение не критично.
        String deviceName = read("mobile.deviceName", "Android");

        // platformVersion опционален
        String platformVersion = read("mobile.platformVersion", "");

        // - true быстрее (не сбрасывает состояние)
        // - false стабильнее в период “подружить тесты с приложением”
        boolean noReset = readBool("mobile.noReset", false);

        // Указываем capabilities в Appium 2
        UiAutomator2Options options = new UiAutomator2Options()
                .setPlatformName("Android")
                .setAutomationName("UIAutomator2")
                .setDeviceName(deviceName)
                .setNoReset(noReset)

                // если тест завис дольше этого времени, Appium может закрыть сессию
                .setNewCommandTimeout(Duration.ofSeconds(120))

                // Работаем именно с Wikipedia
                .setAppPackage("org.wikipedia")
                .setAppActivity("org.wikipedia.main.MainActivity")

                .setAppWaitPackage("org.wikipedia")
                .setAppWaitActivity("*")
                .setAppWaitDuration(Duration.ofSeconds(60));

        if (!udid.isBlank()) options.setUdid(udid);
        if (!platformVersion.isBlank()) options.setPlatformVersion(platformVersion);

        // на свежих установках не ловим всплывашки разрешений
        options.amend("appium:autoGrantPermissions", true);

        // чуть меньше залипаний на анимациях
        options.amend("appium:disableWindowAnimation", true);

        // помогает на некоторых девайсах/Android версиях
        options.amend("appium:ignoreHiddenApiPolicyError", true);

        // лечит ситуацию когда noReset оставил приложение в фоне
        options.amend("appium:forceAppLaunch", true);

        // Таймауты под реальный девайс
        options.amend("appium:adbExecTimeout", 120_000);
        options.amend("appium:uiautomator2ServerInstallTimeout", 120_000);
        options.amend("appium:uiautomator2ServerLaunchTimeout", 120_000);

        try {
            // создаём сессию Appium
            AndroidDriver driver = new AndroidDriver(URI.create(serverUrl).toURL(), options);

            // Иногда приложение физически запущено, но не активировано на переднем плане, поэтому пробуем activateApp
            try { driver.activateApp("org.wikipedia"); } catch (Exception ignored) {}

            return driver;
        } catch (Exception e) {
            // Явно оборачиваем, чтобы в логах сразу было видно serverUrl
            throw new IllegalStateException("Cannot create AndroidDriver. serverUrl=" + serverUrl, e);
        }
    }

    private static String read(String key, String def) {
        // 1) Сначала берём -Dkey=value (удобно для CI и локальных запусков)
        String sys = System.getProperty(key);
        if (sys != null && !sys.isBlank()) return sys.trim();

        // 2) Потом — из config.properties
        // Config.get кидает исключение, если ключа нет - тут это нормально, поэтому ловлю и игнорю
        try {
            String v = Config.get(key);
            if (v != null && !v.isBlank()) return v.trim();
        } catch (IllegalArgumentException ignored) {}

        // 3) Если нигде не нашли — берём дефолт
        return def;
    }

    private static boolean readBool(String key, boolean def) {
        // Аналогично read, только boolean
        String sys = System.getProperty(key);
        if (sys != null && !sys.isBlank()) return Boolean.parseBoolean(sys.trim());

        try {
            String v = Config.get(key);
            if (v != null && !v.isBlank()) return Boolean.parseBoolean(v.trim());
        } catch (IllegalArgumentException ignored) {}

        return def;
    }
}
