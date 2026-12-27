package dev.pestanas.inbox;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentResolver;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class MainActivity extends Activity {
    private static final int SAVE_JSON = 1;
    private static final int SAVE_MARKDOWN = 2;
    private static final int PAPER = 0xfff4f6ee;
    private static final int INK = 0xff152922;
    private static final int MUTED = 0xff466059;
    private static final int GREEN = 0xff146356;
    private static final int MINT = 0xffdeeee0;
    private static final int WHITE = 0xfffdfef9;

    private Archive archive;
    private Links.Capture incoming;
    private String captureId;
    private String message;
    private LinearLayout content;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        archive = new Archive(getNoBackupFilesDir());
        if (state != null) {
            captureId = state.getString("capture_id");
            message = state.getString("message");
        }
        readIntent(getIntent());
        render();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        incoming = null;
        captureId = null;
        message = null;
        readIntent(intent);
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putString("capture_id", captureId);
        state.putString("message", message);
        super.onSaveInstanceState(state);
    }

    private void readIntent(Intent intent) {
        if (!Intent.ACTION_SEND.equals(intent.getAction())) {
            return;
        }
        if (captureId == null) {
            captureId = UUID.randomUUID().toString();
        }
        if (archive.has(captureId)) {
            return;
        }
        try {
            incoming = Links.parse(intent.getCharSequenceExtra(Intent.EXTRA_TEXT));
        } catch (RuntimeException e) {
            message = "No se pudo leer lo que compartió Chrome. Prueba con un lote más pequeño.";
        }
    }

    private void render() {
        ScrollView screen = new ScrollView(this);
        screen.setFillViewport(true);
        screen.setBackgroundColor(PAPER);
        screen.setClipToPadding(false);
        screen.setOnApplyWindowInsetsListener((view, insets) -> {
            view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(24), dp(28), dp(24), dp(28));
        screen.addView(content);
        setContentView(screen);
        screen.requestApplyInsets();
        label(content, "Bandeja de pestañas", 30, INK, true);

        if (message != null) {
            message(message);
        }
        if (incoming != null) {
            showCapture();
        } else {
            showInbox();
        }
    }

    private void showCapture() {
        Links.Summary summary = new Links.Summary(incoming.urls());
        LinearLayout card = card();
        if (summary.total == 0) {
            label(card, "No llegaron enlaces web", 22, INK, true);
            label(card, "Vuelve a Chrome y comprueba qué pestañas seleccionaste.", 16, MUTED, false);
            button("Volver a Chrome", false, this::finish);
            return;
        }

        showSummary(card, summary, "en esta captura");
        label(content, "Compara este total con la selección en Chrome antes de cerrar pestañas.",
                16, MUTED, false);
        if (incoming.skipped() > 0) {
            label(content, "Líneas sin un enlace web válido: " + incoming.skipped(),
                    15, MUTED, false);
        }
        button("Guardar " + linkCount(summary.total), true, this::saveCapture);
        button("Volver a Chrome", false, this::finish);
        showDomains(summary);
    }

    private void saveCapture() {
        int count = incoming.urls().size();
        try {
            archive.save(captureId, incoming);
            incoming = null;
            message = "Se guardaron " + linkCount(count) + " y se leyó la copia local.";
        } catch (IOException | JSONException e) {
            message = "No se pudo comprobar el guardado. Conserva abiertas las pestañas y reintenta.";
        }
        render();
    }

    private void showInbox() {
        try {
            Archive.Snapshot snapshot = archive.read();
            LinearLayout card = card();
            if (snapshot.summary().total == 0) {
                label(card, "La bandeja está vacía", 22, INK, true);
                label(card, "En Chrome, abre la vista de pestañas y elige Seleccionar pestañas, "
                        + "Seleccionar todo y Compartir pestañas.", 16, MUTED, false);
                return;
            }
            int batches = snapshot.batches().size();
            showSummary(card, snapshot.summary(),
                    "en " + batches + (batches == 1 ? " captura" : " capturas"));
            button("Guardar respaldo JSON", true, () -> pickDestination(false));
            button("Guardar lista Markdown", false, () -> pickDestination(true));
            label(content, "Con el respaldo comprobado, vuelve a Chrome para cerrar las pestañas.",
                    16, MUTED, false);
            showDomains(snapshot.summary());
        } catch (IOException | JSONException e) {
            message("No se pudo leer el archivo local completo. Vuelve a abrir la app para reintentar.");
        }
    }

    private void showSummary(LinearLayout card, Links.Summary summary, String context) {
        label(card, linkCount(summary.total), 26, INK, true);
        label(card, context, 15, MUTED, false);
        label(card, summary.unique + " URL distintas · " + (summary.total - summary.unique)
                + " repeticiones exactas", 15, MUTED, false);
    }

    private void showDomains(Links.Summary summary) {
        List<String> hosts = summary.sortedHosts();
        int shown = Math.min(8, hosts.size());
        label(content, "Dominios con más enlaces", 19, INK, true);
        StringBuilder rows = new StringBuilder();
        for (String host : hosts.subList(0, shown)) {
            if (rows.length() > 0) {
                rows.append("\n");
            }
            rows.append(host).append(" · ").append(summary.hostTotal(host));
        }
        label(content, rows.toString(), 16, MUTED, false);
        if (hosts.size() > shown) {
            int remaining = hosts.size() - shown;
            label(content, remaining + (remaining == 1 ? " dominio más en la exportación"
                    : " dominios más en la exportación"), 15, MUTED, false);
        }
    }

    private void pickDestination(boolean markdown) {
        Intent picker = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(markdown ? "text/markdown" : "application/json")
                .putExtra(Intent.EXTRA_TITLE,
                        "pestanas-" + LocalDate.now() + (markdown ? ".md" : ".json"));
        try {
            startActivityForResult(picker, markdown ? SAVE_MARKDOWN : SAVE_JSON);
        } catch (ActivityNotFoundException e) {
            message = "Android no encontró un selector de archivos.";
            render();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if ((request != SAVE_JSON && request != SAVE_MARKDOWN) || result != RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }

        Uri destination = data.getData();
        ContentResolver resolver = getContentResolver();
        boolean markdown = request == SAVE_MARKDOWN;
        new Thread(() -> {
            String status = writeExport(resolver, destination, markdown);
            new Handler(Looper.getMainLooper()).post(() -> {
                if (isDestroyed()) {
                    Toast.makeText(getApplicationContext(), status, Toast.LENGTH_LONG).show();
                } else {
                    message = status;
                    render();
                }
            });
        }, "exportar-pestanas").start();
    }

    private String writeExport(ContentResolver resolver, Uri destination, boolean markdown) {
        byte[] bytes;
        try {
            bytes = archive.read().export(markdown);
            try (OutputStream output = resolver.openOutputStream(destination, "wt")) {
                if (output == null) {
                    throw new IOException("El destino no está disponible");
                }
                output.write(bytes);
            }
        } catch (IOException | JSONException | SecurityException e) {
            return "No se completó la exportación. Tus capturas siguen en la bandeja.";
        }
        try (InputStream stream = resolver.openInputStream(destination)) {
            if (stream != null && matches(new BufferedInputStream(stream), bytes)) {
                return "Archivo guardado y verificado. Cierra en Chrome solo las pestañas respaldadas.";
            }
            return "La copia no coincide con el archivo local. Elige otro destino.";
        } catch (IOException | SecurityException e) {
            return "El destino aceptó el archivo. Ábrelo para comprobar el respaldo.";
        }
    }

    private static boolean matches(InputStream stream, byte[] bytes) throws IOException {
        for (byte value : bytes) {
            if (stream.read() != (value & 0xff)) {
                return false;
            }
        }
        return stream.read() == -1;
    }

    private void message(String text) {
        TextView status = label(content, text, 16, GREEN, true);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(8), dp(16), dp(6));
        card.setBackground(background(MINT));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(16);
        content.addView(card, params);
        return card;
    }

    private TextView label(LinearLayout parent, String text, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) {
            view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        }
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        params.bottomMargin = dp(8);
        parent.addView(view, params);
        return view;
    }

    private void button(String text, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setAllCaps(false);
        button.setText(text);
        button.setTextSize(16);
        button.setTextColor(primary ? WHITE : GREEN);
        button.setBackgroundTintList(ColorStateList.valueOf(primary ? GREEN : WHITE));
        button.setMinHeight(dp(52));
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(8);
        content.addView(button, params);
    }

    private GradientDrawable background(int color) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(18));
        return shape;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static String linkCount(int count) {
        return count + (count == 1 ? " enlace" : " enlaces");
    }
}
