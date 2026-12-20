package pt.amigosdasogra.tv;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, int strokeColor, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        if (strokeColor != Color.TRANSPARENT) {
            drawable.setStroke(dp(1), strokeColor);
        }
        return drawable;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private EditText field(String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(16);
        edit.setTextColor(Color.WHITE);
        edit.setHintTextColor(0xff9b9b9b);
        edit.setHint(hint);
        edit.setInputType(inputType);
        edit.setPadding(dp(16), 0, dp(16), 0);
        edit.setBackground(rounded(0xff202020, 0xff454545, 12));
        edit.setMinimumHeight(dp(54));
        edit.setSelectAllOnFocus(false);
        edit.setFocusable(true);
        edit.setFocusableInTouchMode(true);
        return edit;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setStatusBarColor(0xff090909);
        getWindow().setNavigationBarColor(0xff090909);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xff090909);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(24), dp(30), dp(24), dp(24));
        scroll.addView(page, new ScrollView.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ));

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(22), dp(26), dp(22), dp(24));
        content.setBackground(rounded(0xff151515, 0xff303030, 18));

        int maxWidth = getResources().getConfiguration().smallestScreenWidthDp >= 600
            ? dp(520) : dp(440);
        page.addView(content, new LinearLayout.LayoutParams(
            Math.min(maxWidth, getResources().getDisplayMetrics().widthPixels - dp(32)),
            ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView brand = text("AMIGOS DA SOGRA", 13, 0xffff4545, true);
        brand.setLetterSpacing(0.12f);
        content.addView(brand);

        TextView title = text("Bem-vindo", 30, Color.WHITE, true);
        LinearLayout.LayoutParams titleParams =
            new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(10);
        content.addView(title, titleParams);

        TextView subtitle = text(
            "Inicia sessão para aceder aos teus conteúdos.",
            14, 0xffbdbdbd, false
        );
        LinearLayout.LayoutParams subtitleParams =
            new LinearLayout.LayoutParams(-1, -2);
        subtitleParams.topMargin = dp(7);
        subtitleParams.bottomMargin = dp(26);
        content.addView(subtitle, subtitleParams);

        TextView userLabel = text("UTILIZADOR", 12, 0xffdddddd, true);
        content.addView(userLabel);

        EditText username = field("Introduz o teu utilizador",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME);
        LinearLayout.LayoutParams userParams =
            new LinearLayout.LayoutParams(-1, dp(54));
        userParams.topMargin = dp(8);
        userParams.bottomMargin = dp(18);
        content.addView(username, userParams);

        TextView passLabel = text("PALAVRA-PASSE", 12, 0xffdddddd, true);
        content.addView(passLabel);

        EditText password = field("Introduz a tua palavra-passe",
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams passParams =
            new LinearLayout.LayoutParams(-1, dp(54));
        passParams.topMargin = dp(8);
        passParams.bottomMargin = dp(24);
        content.addView(password, passParams);

        Button login = new Button(this);
        login.setText("ENTRAR");
        login.setTextSize(15);
        login.setTextColor(Color.WHITE);
        login.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        login.setAllCaps(false);
        login.setBackground(rounded(0xffc62828, Color.TRANSPARENT, 12));
        login.setMinHeight(dp(54));
        login.setFocusable(true);
        login.setFocusableInTouchMode(true);
        content.addView(login, new LinearLayout.LayoutParams(-1, dp(54)));

        TextView status = text(
            "A ligação segura ao painel será ativada na próxima etapa.",
            12, 0xff999999, false
        );
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams =
            new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(18);
        content.addView(status, statusParams);

        TextView footer = text(
            "AMIGOS DA SOGRA TV  •  VERSÃO DE TESTE",
            10, 0xff777777, true
        );
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams =
            new LinearLayout.LayoutParams(-1, -2);
        footerParams.topMargin = dp(24);
        page.addView(footer, footerParams);

        login.setOnClickListener(v -> {
            String user = username.getText().toString().trim();
            String pass = password.getText().toString();
            if (user.isEmpty()) {
                username.setError("Introduz o utilizador");
                username.requestFocus();
            } else if (pass.isEmpty()) {
                password.setError("Introduz a palavra-passe");
                password.requestFocus();
            } else {
                Toast.makeText(
                    this,
                    "Ecrã de teste: o painel ainda não está ligado. Nenhum dado foi enviado.",
                    Toast.LENGTH_LONG
                ).show();
            }
        });

        setContentView(scroll);
    }
}
