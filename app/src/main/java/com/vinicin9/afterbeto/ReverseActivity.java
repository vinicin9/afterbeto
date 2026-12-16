
package com.afterbeto.tools;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.VideoView;
import android.widget.Toast;

public class ReverseActivity extends Activity {

    private static final int REQUEST_VIDEO = 4201;

    private final int GOLD = 0xFFE6C14F;
    private final int BG = 0xFF08090B;
    private final int CARD = 0xFF121318;

    private VideoView video;
    private TextView fpsText;
    private TextView videoStatus;

    private Uri videoUri;

    // FPS exclusivo do Reverse.
    // Não modifica a composição do editor.
    private int reverseFps = 30;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);
        root.setBackgroundColor(BG);

        TextView back = text("‹ AFTER BETO TOOLS", 14, GOLD, true);
        root.addView(back);

        back.setOnClickListener(v -> finish());

        root.addView(text("Reverse", 32, Color.WHITE, true));

        root.addView(text(
                "Inverta seus vídeos quadro a quadro.",
                14, Color.LTGRAY, false));

        video = new VideoView(this);
        video.setBackgroundColor(Color.BLACK);

        root.addView(video, new LinearLayout.LayoutParams(
                -1, 500));

        videoStatus = text(
                "Nenhum vídeo selecionado",
                13, Color.LTGRAY, false);

        root.addView(videoStatus);

        Button choose = button("ESCOLHER VÍDEO");
        root.addView(choose);

        choose.setOnClickListener(v -> chooseVideo());

        // Configuração exclusiva da ferramenta Reverse.
        root.addView(text(
                "FPS DE EXPORTAÇÃO DO REVERSE",
                13, GOLD, true));

        LinearLayout fpsRow = new LinearLayout(this);
        fpsRow.setOrientation(LinearLayout.HORIZONTAL);

        addFpsButton(fpsRow, 24);
        addFpsButton(fpsRow, 30);
        addFpsButton(fpsRow, 60);

        root.addView(fpsRow);

        fpsText = text(
                "FPS do Reverse: 30",
                13, Color.WHITE, true);

        root.addView(fpsText);

        root.addView(text(
                "Esta configuração afeta somente o vídeo "
                + "exportado pelo Reverse. A composição "
                + "principal permanece inalterada.",
                12, Color.LTGRAY, false));

        Button export = button("EXPORTAR VÍDEO INVERTIDO");

        root.addView(export);

        export.setOnClickListener(v -> {
            if (videoUri == null) {
                Toast.makeText(this,
                        "Escolha um vídeo primeiro",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            // O motor de exportação deve receber
            // videoUri e reverseFps.
            Toast.makeText(this,
                    "Reverse: " + reverseFps + " FPS",
                    Toast.LENGTH_SHORT).show();
        });

        setContentView(root);
    }

    private void addFpsButton(
            LinearLayout row, int value) {

        Button b = button(value + " FPS");

        LinearLayout.LayoutParams p =
                new LinearLayout.LayoutParams(
                        0, 52, 1);

        p.setMargins(4, 8, 4, 8);

        row.addView(b, p);

        b.setOnClickListener(v -> {
            reverseFps = value;

            fpsText.setText(
                    "FPS do Reverse: " + reverseFps);
        });
    }

    private void chooseVideo() {
        Intent intent = new Intent(
                Intent.ACTION_OPEN_DOCUMENT);

        intent.addCategory(
                Intent.CATEGORY_OPENABLE);

        intent.setType("video/*");

        startActivityForResult(
                intent, REQUEST_VIDEO);
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(
                requestCode, resultCode, data);

        if (requestCode == REQUEST_VIDEO
                && resultCode == RESULT_OK
                && data != null
                && data.getData() != null) {

            videoUri = data.getData();

            video.setVideoURI(videoUri);
            videoStatus.setText("Vídeo selecionado");

            video.start();
        }
    }

    private TextView text(
            String value,
            int size,
            int color,
            boolean bold) {

        TextView t = new TextView(this);

        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);

        if (bold) {
            t.setTypeface(null, Typeface.BOLD);
        }

        return t;
    }

    private Button button(String value) {
        Button b = new Button(this);

        b.setText(value);
        b.setTextColor(Color.WHITE);
        b.setTextSize(12);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(16);

        b.setBackground(bg);

        return b;
    }
}
