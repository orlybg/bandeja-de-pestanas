package dev.pestanas.inbox;

import android.util.AtomicFile;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

final class Archive {
    private final File directory;

    Archive(File noBackupDirectory) {
        directory = new File(noBackupDirectory, "capturas");
    }

    boolean has(String id) {
        return fileFor(id).exists();
    }

    void save(String id, Links.Capture capture) throws IOException, JSONException {
        if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory()) {
            throw new IOException("No se pudo crear el archivo local");
        }
        JSONObject batch = new JSONObject()
                .put("captured_at", Instant.now().toString())
                .put("unrecognized_lines", capture.skipped())
                .put("urls", new JSONArray(capture.urls()));
        byte[] bytes = batch.toString().getBytes(StandardCharsets.UTF_8);
        AtomicFile file = new AtomicFile(fileFor(id));
        FileOutputStream output = file.startWrite();
        try {
            output.write(bytes);
        } catch (IOException e) {
            file.failWrite(output);
            throw e;
        }
        file.finishWrite(output);
        if (!Arrays.equals(bytes, file.readFully())) {
            throw new IOException("La comprobación de la captura falló");
        }
    }

    Snapshot read() throws IOException, JSONException {
        List<JSONObject> batches = new ArrayList<>();
        if (directory.exists()) {
            File[] files = directory.listFiles((dir, name) -> name.endsWith(".json"));
            if (files == null) {
                throw new IOException("No se pudo leer el archivo local");
            }
            for (File file : files) {
                byte[] payload = new AtomicFile(file).readFully();
                batches.add(new JSONObject(new String(payload, StandardCharsets.UTF_8)));
            }
        }
        batches.sort(Comparator.comparing(batch -> batch.optString("captured_at")));
        List<String> urls = new ArrayList<>();
        for (JSONObject batch : batches) {
            JSONArray entries = batch.getJSONArray("urls");
            for (int i = 0; i < entries.length(); i++) {
                urls.add(entries.getString(i));
            }
        }
        return new Snapshot(batches, new Links.Summary(urls));
    }

    private File fileFor(String id) {
        return new File(directory, id + ".json");
    }

    record Snapshot(List<JSONObject> batches, Links.Summary summary) {
        byte[] export(boolean markdown) throws JSONException {
            if (markdown) {
                return summary.markdown().getBytes(StandardCharsets.UTF_8);
            }
            JSONObject payload = new JSONObject()
                    .put("format_version", 1)
                    .put("exported_at", Instant.now().toString())
                    .put("url_count", summary.total)
                    .put("distinct_url_count", summary.unique)
                    .put("captures", new JSONArray(batches));
            return (payload.toString(2) + "\n").getBytes(StandardCharsets.UTF_8);
        }
    }
}
