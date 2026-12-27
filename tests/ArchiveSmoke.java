package dev.pestanas.inbox;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;

public final class ArchiveSmoke {
    public static void main(String[] args) throws Exception {
        String first = "https://example.org/article?a=1&b=2#section";
        String second = "https://other.example/%C3%B1";
        String chromiumPayload = "1. " + first + "\n2. " + second + "\n3. " + first + "\n";
        Links.Capture capture = Links.parse(chromiumPayload);
        check(capture.urls().equals(List.of(first, second, first)), "Share order and duplicate URLs");
        check(Links.parse(first).urls().equals(List.of(first)), "Single shared URL");
        check(Links.parse("1.\u00a0" + first + "\r\n2. " + second).urls()
                .equals(List.of(first, second)), "Numbered links with Unicode spacing and CRLF");
        check(Links.parse("chrome://newtab\n javascript:alert(1)").skipped() == 2,
                "Unsupported and non-web URLs");
        check(Links.parse("HTTPS://EXAMPLE.ORG/").urls().size() == 1, "Case-insensitive protocol");
        check(Links.parse(chromiumPayload.repeat(700)).urls().size() == 2100, "Large capture");

        Archive archive = new Archive(Files.createTempDirectory("pestanas-smoke").toFile());
        check(archive.read().summary().total == 0, "Empty archive");
        String captureId = UUID.randomUUID().toString();
        archive.save(captureId, capture);
        check(archive.has(captureId), "Saved capture ID");
        archive.save(UUID.randomUUID().toString(), Links.parse(second));
        Archive.Snapshot snapshot = archive.read();
        check(snapshot.batches().size() == 2, "Two separate captures");
        check(snapshot.summary().total == 4 && snapshot.summary().unique == 2, "Archive counts");
        byte[] json = snapshot.export(false);
        JSONObject backup = new JSONObject(new String(json, StandardCharsets.UTF_8));
        check(backup.getInt("url_count") == 4, "JSON export total");
        JSONArray batches = backup.getJSONArray("captures");
        JSONArray links = batches.getJSONObject(0).getJSONArray("urls");
        check(links.length() == 3 && links.getString(2).equals(first), "JSON preserves duplicates");
        String markdown = new String(snapshot.export(true), StandardCharsets.UTF_8);
        check(markdown.contains("<" + first + "> ×2"), "Markdown groups duplicate URLs");
        check(markdown.contains("## other.example (2)"), "Markdown groups domains");
        System.out.println("Pruebas de captura, archivo y exportación correctas.");
    }

    private static void check(boolean result, String description) {
        if (!result) {
            throw new AssertionError(description);
        }
    }
}
