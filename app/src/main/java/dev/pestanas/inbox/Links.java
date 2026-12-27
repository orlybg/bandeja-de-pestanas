package dev.pestanas.inbox;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Links {
    private static final Pattern SHARED_LINE = Pattern.compile(
            "^[\\s\\p{Z}]*(?:[0-9]+\\.[\\s\\p{Z}]+)?(https?://[^\\s\\p{Z}<>\"\\\\]+)[\\s\\p{Z}]*$",
            Pattern.CASE_INSENSITIVE);

    record Capture(List<String> urls, int skipped) {}

    static Capture parse(CharSequence text) {
        List<String> urls = new ArrayList<>();
        int skipped = 0;
        if (text == null) {
            return new Capture(urls, 0);
        }
        for (String line : text.toString().split("\\R")) {
            if (line.codePoints().allMatch(Character::isWhitespace)) {
                continue;
            }
            Matcher matcher = SHARED_LINE.matcher(line);
            if (!matcher.matches() || host(matcher.group(1)).isEmpty()
                    || matcher.group(1).codePoints().anyMatch(Character::isISOControl)) {
                skipped++;
                continue;
            }
            urls.add(matcher.group(1));
        }
        return new Capture(urls, skipped);
    }

    static String host(String url) {
        try {
            return new URL(url).getHost().toLowerCase(Locale.ROOT);
        } catch (MalformedURLException e) {
            return "";
        }
    }

    static final class Summary {
        final int total;
        final Map<String, Map<String, Integer>> byHost = new LinkedHashMap<>();
        final int unique;

        Summary(List<String> urls) {
            total = urls.size();
            for (String url : urls) {
                byHost.computeIfAbsent(host(url), unused -> new LinkedHashMap<>())
                        .merge(url, 1, Integer::sum);
            }
            unique = byHost.values().stream().mapToInt(Map::size).sum();
        }

        List<String> sortedHosts() {
            List<String> hosts = new ArrayList<>(byHost.keySet());
            hosts.sort(Comparator.<String>comparingInt(this::hostTotal).reversed()
                    .thenComparing(Comparator.naturalOrder()));
            return hosts;
        }

        int hostTotal(String host) {
            return byHost.get(host).values().stream().mapToInt(Integer::intValue).sum();
        }

        String markdown() {
            StringBuilder result = new StringBuilder("# Bandeja de pestañas\n\n");
            result.append(total).append(" enlaces recibidos · ")
                    .append(unique).append(" URL distintas · ")
                    .append(total - unique).append(" repeticiones exactas\n\n");
            for (String host : sortedHosts()) {
                result.append("## ").append(host).append(" (").append(hostTotal(host)).append(")\n\n");
                for (Map.Entry<String, Integer> entry : byHost.get(host).entrySet()) {
                    result.append("- <").append(entry.getKey()).append(">");
                    if (entry.getValue() > 1) {
                        result.append(" ×").append(entry.getValue());
                    }
                    result.append("\n");
                }
                result.append("\n");
            }
            return result.toString();
        }
    }
}
