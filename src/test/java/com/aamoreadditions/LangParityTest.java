package com.aamoreadditions;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.fail;

/**
 * en_us and zh_cn must carry the same keys. New strings only need an entry in both
 * language files; do not add a separate wording test for them.
 */
class LangParityTest {
    private static final Path DIR = Path.of("src/main/resources/assets/aamoreadditions/lang");

    /**
     * Config entries kept in English: they have an en_us key (so the config screen can
     * show a label and tooltip) and are deliberately absent from zh_cn.
     */
    static final Set<String> ENGLISH_ONLY = Set.of(
            "aamoreadditions.configuration.dependency_upgrade_plugins",
            "aamoreadditions.configuration.dependency_upgrade_plugins.tooltip"
    );

    @Test void enUsAndZhCnHaveTheSameKeys() throws Exception {
        Map<String, String> en = load("en_us.json");
        Map<String, String> zh = load("zh_cn.json");

        var missingInZh = new TreeSet<>(en.keySet());
        missingInZh.removeAll(zh.keySet());
        missingInZh.removeAll(ENGLISH_ONLY);

        var missingInEn = new TreeSet<>(zh.keySet());
        missingInEn.removeAll(en.keySet());

        var staleAllow = new TreeSet<>(ENGLISH_ONLY);
        staleAllow.removeAll(en.keySet());

        var allowlistedButTranslated = new TreeSet<>(ENGLISH_ONLY);
        allowlistedButTranslated.retainAll(zh.keySet());

        if (missingInZh.isEmpty() && missingInEn.isEmpty()
                && staleAllow.isEmpty() && allowlistedButTranslated.isEmpty()) return;

        var msg = new StringBuilder();
        if (!missingInZh.isEmpty())
            msg.append("Keys in en_us.json missing from zh_cn.json: ").append(missingInZh).append('\n');
        if (!missingInEn.isEmpty())
            msg.append("Keys in zh_cn.json missing from en_us.json: ").append(missingInEn).append('\n');
        if (!staleAllow.isEmpty())
            msg.append("ENGLISH_ONLY keys not present in en_us.json: ").append(staleAllow).append('\n');
        if (!allowlistedButTranslated.isEmpty())
            msg.append("ENGLISH_ONLY keys unexpectedly present in zh_cn.json: ").append(allowlistedButTranslated).append('\n');
        fail(msg.toString().strip());
    }

    private static Map<String, String> load(String file) throws Exception {
        var path = DIR.resolve(file);
        var json = Files.readString(path);
        Map<String, String> map = new Gson().fromJson(json, new TypeToken<Map<String, String>>(){}.getType());
        if (map == null) fail(path + " did not parse as a JSON object");
        return map;
    }
}
