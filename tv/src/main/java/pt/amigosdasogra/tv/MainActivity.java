package pt.amigosdasogra.tv;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.security.SecureRandom;
import java.util.Locale;

public class MainActivity extends Activity {

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) d.setStroke(dp(1), stroke);
        return d;
    }

    private String getOrCreateVirtualMac() {
        SharedPreferences prefs = getSharedPreferences("device_identity", MODE_PRIVATE);
        String mac = prefs.getString("virtual_mac", null);
        if (mac != null) return mac;

        byte[] bytes = new byte[6];
        new SecureRandom().nextBytes(bytes);
        bytes[0] = (byte) ((bytes[0] & 0xFC) | 0x02); // locally administered, unicast
        mac = String.format(Locale.US, "%02X:%02X:%02X:%02X:%02X:%02X",
            bytes[0] & 0xff, bytes[1] & 0xff, bytes[2] & 0xff,
            bytes[3] & 0xff, bytes[4] & 0xff, bytes[5] & 0xff);
        prefs.edit().putString("virtual_mac", mac).apply();
        return mac;
    }

    private TextView makeText(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xff090909);
        getWindow().setNavigationBarColor(0xff090909);

        String mac = getOrCreateVirtualMac();
        boolean deviceKeyReady = false;
        try {
            String publicKey = DeviceIdentity.getOrCreatePublicKeyBase64();
            deviceKeyReady = DeviceIdentity.selfTest();
            getSharedPreferences("device_identity", MODE_PRIVATE).edit()
                .putString("device_public_key", publicKey).apply();
        } catch (Exception e) {
            Toast.makeText(this, "Não foi possível preparar a chave segura deste dispositivo.", Toast.LENGTH_LONG).show();
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xff090909);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setPadding(dp(24), dp(28), dp(24), dp(28));
        scroll.addView(page, new ScrollView.LayoutParams(-1, -1));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(24), dp(28), dp(24), dp(26));
        panel.setBackground(rounded(0xff151515, 0xff303030, 18));
        int maxWidth = getResources().getConfiguration().smallestScreenWidthDp >= 600
            ? dp(520) : dp(440);
        int available = getResources().getDisplayMetrics().widthPixels - dp(32);
        page.addView(panel, new LinearLayout.LayoutParams(Math.min(maxWidth, available), -2));

        TextView brand = makeText("AMIGOS DA SOGRA", 13, 0xffff4545, true);
        brand.setLetterSpacing(0.12f);
        panel.addView(brand);

        TextView title = makeText("Amigos da Sogra TV", 27, Color.WHITE, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(-1, -2);
        titleLp.topMargin = dp(12);
        panel.addView(title, titleLp);

        TextView intro = makeText("O MAC virtual fica guardado neste dispositivo e pode ser consultado sempre que precisares.", 15, 0xffbdbdbd, false);
        LinearLayout.LayoutParams introLp = new LinearLayout.LayoutParams(-1, -2);
        introLp.topMargin = dp(8);
        introLp.bottomMargin = dp(24);
        panel.addView(intro, introLp);

        TextView label = makeText("MAC VIRTUAL DO DISPOSITIVO", 12, 0xffdddddd, true);
        panel.addView(label);

        TextView macView = makeText(mac, 21, Color.WHITE, true);
        macView.setGravity(Gravity.CENTER);
        macView.setLetterSpacing(0.08f);
        macView.setPadding(dp(10), dp(18), dp(10), dp(18));
        macView.setBackground(rounded(0xff202020, 0xff454545, 12));
        LinearLayout.LayoutParams macLp = new LinearLayout.LayoutParams(-1, -2);
        macLp.topMargin = dp(9);
        macLp.bottomMargin = dp(24);
        panel.addView(macView, macLp);

        Button copyMac = new Button(this);
        copyMac.setText("COPIAR MAC");
        copyMac.setTextSize(14);
        copyMac.setTextColor(0xffffdddd);
        copyMac.setAllCaps(false);
        copyMac.setMinHeight(dp(48));
        copyMac.setBackground(rounded(0xff292020, 0xff754040, 12));
        copyMac.setFocusable(true);
        copyMac.setFocusableInTouchMode(true);
        LinearLayout.LayoutParams copyLp = new LinearLayout.LayoutParams(-1, dp(48));
        copyLp.bottomMargin = dp(16);
        panel.addView(copyMac, copyLp);
        copyMac.setOnClickListener(v -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("MAC virtual", mac));
            Toast.makeText(this, "MAC copiado.", Toast.LENGTH_SHORT).show();
        });

        Button setMac = new Button(this);
        setMac.setText("USAR MAC REGISTADO NO PAINEL");
        setMac.setTextSize(13);
        setMac.setTextColor(0xffdddddd);
        setMac.setAllCaps(false);
        setMac.setMinHeight(dp(48));
        setMac.setBackground(rounded(0xff202020, 0xff454545, 12));
        setMac.setFocusable(true);
        LinearLayout.LayoutParams setMacLp = new LinearLayout.LayoutParams(-1, dp(48));
        setMacLp.bottomMargin = dp(16);
        panel.addView(setMac, setMacLp);
        setMac.setOnClickListener(v -> {
            EditText entry = new EditText(this);
            entry.setSingleLine(true);
            entry.setText(getOrCreateVirtualMac());
            entry.setHint("02:AA:BB:CC:DD:EE");
            entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
            new AlertDialog.Builder(this)
                .setTitle("MAC autorizado no painel")
                .setMessage("Introduz o MAC que registaste no painel. O MAC fica guardado neste dispositivo.")
                .setView(entry)
                .setNegativeButton("CANCELAR", null)
                .setPositiveButton("GUARDAR", (dialog, which) -> {
                    String selected = entry.getText().toString().trim().toUpperCase(Locale.US);
                    if (!selected.matches("^(?:[0-9A-F]{2}:){5}[0-9A-F]{2}$")
                        || (Integer.parseInt(selected.substring(0, 2), 16) & 3) != 2) {
                        Toast.makeText(this, "MAC inválido. Usa um MAC virtual local e unicast.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    getSharedPreferences("device_identity", MODE_PRIVATE).edit()
                        .putString("virtual_mac", selected)
                        .remove("access_token")
                        .remove("token_saved_at")
                        .apply();
                    Toast.makeText(this, "MAC guardado. A atualizar a aplicação...", Toast.LENGTH_SHORT).show();
                    recreate();
                })
                .show();
        });

        Button login = new Button(this);
        login.setText("LOGIN");
        login.setTextSize(16);
        login.setTextColor(Color.WHITE);
        login.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        login.setAllCaps(false);
        login.setMinHeight(dp(56));
        login.setBackground(rounded(0xffc62828, Color.TRANSPARENT, 12));
        login.setFocusable(true);
        login.setFocusableInTouchMode(true);
        panel.addView(login, new LinearLayout.LayoutParams(-1, dp(56)));

        Button deviceInfo = new Button(this);
        deviceInfo.setText("IDENTIFICAÇÃO DO DISPOSITIVO");
        deviceInfo.setTextSize(13);
        deviceInfo.setTextColor(0xffdddddd);
        deviceInfo.setAllCaps(false);
        deviceInfo.setMinHeight(dp(48));
        deviceInfo.setBackground(rounded(0xff202020, 0xff454545, 12));
        deviceInfo.setFocusable(true);
        LinearLayout.LayoutParams infoLp = new LinearLayout.LayoutParams(-1, dp(48));
        infoLp.topMargin = dp(12);
        panel.addView(deviceInfo, infoLp);
        deviceInfo.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                .setTitle("Identificação do dispositivo")
                .setMessage("MAC virtual permanente\\n\\n" + mac + "\\n\\nEste identificador fica guardado neste dispositivo.")
                .setPositiveButton("COPIAR MAC", (dialog, which) -> {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    clipboard.setPrimaryClip(ClipData.newPlainText("MAC virtual", mac));
                    Toast.makeText(this, "MAC copiado.", Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("COPIAR CHAVE PÚBLICA", (dialog, which) -> {
                    String key = getSharedPreferences("device_identity", MODE_PRIVATE)
                        .getString("device_public_key", "");
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    clipboard.setPrimaryClip(ClipData.newPlainText("Chave pública", key));
                    Toast.makeText(this, "Chave pública copiada para registo no painel.", Toast.LENGTH_LONG).show();
                })
                .setNegativeButton("FECHAR", null)
                .show();
        });

        TextView status = makeText(
            deviceKeyReady ? "Identidade segura preparada. O LOGIN ficará disponível quando o painel for ligado." : "A identidade segura não passou no teste. Este dispositivo não pode autenticar.",
            13, 0xffa9a9a9, false
        );
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(-1, -2);
        statusLp.topMargin = dp(18);
        panel.addView(status, statusLp);

        TextView footer = makeText("IDENTIFICAÇÃO AUTOMÁTICA  •  VERSÃO DE TESTE",
            10, 0xff777777, true);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(-1, -2);
        footerLp.topMargin = dp(22);
        page.addView(footer, footerLp);

        final boolean secureIdentityAvailable = deviceKeyReady;
        login.setEnabled(secureIdentityAvailable);
        login.setAlpha(secureIdentityAvailable ? 1.0f : 0.45f);
        final String devicePublicKey = getSharedPreferences("device_identity", MODE_PRIVATE)
            .getString("device_public_key", "");
        login.setOnClickListener(v -> {
            login.setEnabled(false);
            login.setText("A LIGAR...");
            status.setText("A contactar o painel de autorização...");
            new Thread(() -> {
                try {
                    TvApiClient.LoginResult result = TvApiClient.login(mac, devicePublicKey);
                    getSharedPreferences("device_identity", MODE_PRIVATE).edit()
                        .putString("access_token", result.accessToken)
                        .putLong("token_saved_at", System.currentTimeMillis())
                        .apply();
                    runOnUiThread(() -> {
                        login.setText("LOGIN AUTORIZADO");
                        status.setText("Dispositivo autenticado. A sessão foi iniciada.");
                        Toast.makeText(this, "Autorização aceite.", Toast.LENGTH_LONG).show();
                        login.setEnabled(true);
                    });
                } catch (TvApiClient.ApiException e) {
                    runOnUiThread(() -> {
                        login.setText("LOGIN");
                        status.setText(e.getMessage());
                        Toast.makeText(this, "Painel: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        login.setEnabled(true);
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        login.setText("LOGIN");
                        status.setText("Não foi possível contactar o painel. Verifica a ligação.");
                        Toast.makeText(this, "Sem ligação ao painel ou serviço indisponível.", Toast.LENGTH_LONG).show();
                        login.setEnabled(true);
                    });
                }
            }, "tv-device-login").start();
        });

        setContentView(scroll);
    }
}
