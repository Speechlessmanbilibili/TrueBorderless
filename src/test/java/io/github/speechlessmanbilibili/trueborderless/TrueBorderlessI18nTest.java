package io.github.speechlessmanbilibili.trueborderless;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * TrueBorderless 多语种国际化（i18n）纯 Java 契约单元测试。
 * <p>
 * 校验全部 6 份语言文件（{@code en_us}、{@code en_gb}、{@code zh_cn}、{@code zh_tw}、{@code zh_hk}、{@code lzh}）
 * 的 JSON 合法性、键集合 100% 一致性、无空值、格式化占位符匹配以及语种间真实本地化差异。
 */
final class TrueBorderlessI18nTest {
    private static final List<String> LOCALES = List.of("en_us", "en_gb", "zh_cn", "zh_tw", "zh_hk", "lzh");

    private static final Pattern ENTRY_PATTERN =
            Pattern.compile("\"((?:\\\\.|[^\"\\\\])*)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

    private static final Pattern PLACEHOLDER_PATTERN =
            Pattern.compile("%(?:(\\d+)\\$)?[-#+ 0,(]*\\d*(?:\\.\\d+)?([bBhHsScCdoxXeEfgGaAtT%])");

    @Test
    void allSixLocalesShareExactKeysNonEmptyValuesAndSortedOrder() throws IOException {
        Map<String, Map<String, String>> all = new LinkedHashMap<>();
        for (String locale : LOCALES) {
            String raw = loadRaw(locale);
            assertFalse(raw.startsWith("\uFEFF"), locale + ".json 不得包含 UTF-8 BOM");
            assertFalse(raw.contains("\r"), locale + ".json 必须统一使用 LF 换行");
            assertTrue(raw.endsWith("\n"), locale + ".json 必须以换行符结尾");
            Map<String, String> parsed = parseFlatJsonObject(raw, locale);
            List<String> keys = new ArrayList<>(parsed.keySet());
            assertEquals(keys.stream().sorted().toList(), keys, locale + ".json 键名必须按字典序排序");
            all.put(locale, parsed);
        }

        Map<String, String> baseline = all.get("en_us");
        Set<String> baselineKeys = baseline.keySet();
        assertTrue(baselineKeys.contains("neoforge.screen.mods.info.description.trueborderless"));
        assertTrue(baselineKeys.contains("trueborderless.mod.name"));
        assertTrue(baselineKeys.contains("trueborderless.mod.description"));

        for (Map.Entry<String, Map<String, String>> entry : all.entrySet()) {
            String locale = entry.getKey();
            Map<String, String> map = entry.getValue();
            assertEquals(baselineKeys, map.keySet(), locale + ".json 键集合与 en_us.json 不一致");
            for (String key : baselineKeys) {
                String value = map.get(key);
                assertFalse(value.isBlank(), locale + ".json 键 " + key + " 不得为空");
                assertEquals(
                        extractPlaceholders(baseline.get(key)),
                        extractPlaceholders(value),
                        locale + ".json 键 " + key + " 占位符序列与 en_us.json 不一致");
            }
        }

        assertNotEquals(all.get("en_us"), all.get("en_gb"), "en_gb.json 不得与 en_us.json 完全雷同");
        assertNotEquals(all.get("zh_cn"), all.get("zh_tw"), "zh_tw.json 不得与 zh_cn.json 完全雷同");
        assertNotEquals(all.get("zh_tw"), all.get("zh_hk"), "zh_hk.json 不得与 zh_tw.json 完全雷同");
        assertNotEquals(all.get("zh_tw"), all.get("lzh"), "lzh.json 不得与 zh_tw.json 完全雷同");
    }

    private static String loadRaw(String locale) throws IOException {
        String resource = "assets/trueborderless/lang/" + locale + ".json";
        try (InputStream is = TrueBorderlessI18nTest.class.getClassLoader().getResourceAsStream(resource)) {
            assertNotNull(is, "缺少语言文件：" + resource);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> parseFlatJsonObject(String raw, String locale) {
        String trimmed = raw.trim();
        assertTrue(trimmed.startsWith("{") && trimmed.endsWith("}"), locale + ".json 必须为 JSON 对象");
        String body = trimmed.substring(1, trimmed.length() - 1).trim();
        Map<String, String> result = new LinkedHashMap<>();
        int pos = 0;
        while (pos < body.length()) {
            while (pos < body.length() && Character.isWhitespace(body.charAt(pos))) {
                pos++;
            }
            Matcher matcher = ENTRY_PATTERN.matcher(body).region(pos, body.length());
            assertTrue(matcher.lookingAt(), locale + ".json 存在非法 JSON 键值对（偏移 " + pos + "）");
            String key = matcher.group(1);
            String value = matcher.group(2);
            assertFalse(result.containsKey(key), locale + ".json 存在重复键：" + key);
            result.put(key, value);
            pos = matcher.end();
            while (pos < body.length() && Character.isWhitespace(body.charAt(pos))) {
                pos++;
            }
            if (pos < body.length()) {
                assertEquals(',', body.charAt(pos), locale + ".json 缺少逗号分隔符（偏移 " + pos + "）");
                pos++;
                assertTrue(pos < body.length(), locale + ".json 存在非法尾随逗号");
            }
        }
        return result;
    }

    private static List<String> extractPlaceholders(String text) {
        List<String> result = new ArrayList<>();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
        while (matcher.find()) {
            String conv = matcher.group(2);
            if ("%".equals(conv)) {
                continue;
            }
            String pos = matcher.group(1);
            result.add((pos != null ? pos + "$" : "") + conv);
        }
        return result;
    }
}
