
package com.vinicin9.afterbeto;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import android.graphics.Color;
import android.view.Gravity;

public class PinterestLibraryActivity extends Activity {

    private WebView webView;
    private EditText searchInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.rgb(15, 13, 25));

        LinearLayout header = new LinearLayout(this);
        header.setPadding(10, 10, 10, 10);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(Color.rgb(30, 25, 43));

        Button back = new Button(this);
        back.setText("‹");
        back.setOnClickListener(v -> finish());
        header.addView(back);

        searchInput = new EditText(this);
        searchInput.setSingleLine(true);
        searchInput.setTextColor(Color.WHITE);
        searchInput.setHintTextColor(Color.LTGRAY);
        searchInput.setHint("Pesquisar no Pinterest...");
        searchInput.setTextSize(14);
        searchInput.setBackgroundColor(Color.rgb(48, 43, 62));

        header.addView(searchInput,
                new LinearLayout.LayoutParams(0, 52, 1));

        Button search = new Button(this);
        search.setText("Buscar");
        search.setOnClickListener(v -> searchPins());
        header.addView(search);

        root.addView(header);

        webView = new WebView(this);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(true);

        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance()
                .setAcceptThirdPartyCookies(webView, true);

        webView.setWebChromeClient(new WebChromeClient());

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(
                    String url,
                    String userAgent,
                    String contentDisposition,
                    String mimeType,
                    long contentLength) {

                downloadMedia(url, userAgent, mimeType);
            }
        });

        root.addView(webView,
                new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);

        searchInput.setText("anime edits");
        searchPins();
    }

    private void searchPins() {
        String query = searchInput.getText().toString().trim();

        if (query.isEmpty()) {
            Toast.makeText(this,
                    "Digite o que deseja pesquisar.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        String url = "https://www.pinterest.com/search/pins/?q="
                + Uri.encode(query);

        webView.loadUrl(url);
    }

    private void downloadMedia(
            String url,
            String userAgent,
            String mimeType) {

        if (url == null || !url.startsWith("https://")) {
            Toast.makeText(this,
                    "Endereço de download inválido.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (mimeType == null ||
                !(mimeType.startsWith("image/") ||
                  mimeType.startsWith("video/"))) {

            Toast.makeText(this,
                    "Este conteúdo não disponibiliza download direto.",
                    Toast.LENGTH_LONG).show();
            return;
        }

        try {
            DownloadManager manager =
                    (DownloadManager) getSystemService(
                            Context.DOWNLOAD_SERVICE);

            DownloadManager.Request request =
                    new DownloadManager.Request(Uri.parse(url));

            request.setTitle("After Beto - Biblioteca");
            request.setDescription("Baixando mídia...");
            request.setNotificationVisibility(
                    DownloadManager.Request
                            .VISIBILITY_VISIBLE_NOTIFY_COMPLETED);

            request.setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                    "AfterBeto_" + System.currentTimeMillis()
                    + (mimeType.startsWith("video/") ? ".mp4" : ".jpg"));

            request.setAllowedOverMetered(true);
            request.setAllowedOverRoaming(false);

            String cookie = CookieManager.getInstance()
                    .getCookie(url);

            if (cookie != null) {
                request.addRequestHeader("Cookie", cookie);
            }

            if (userAgent != null) {
                request.addRequestHeader("User-Agent", userAgent);
            }

            manager.enqueue(request);

            Toast.makeText(this,
                    "Download iniciado. Confira a pasta Downloads.",
                    Toast.LENGTH_LONG).show();

        } catch (Exception e) {
            Toast.makeText(this,
                    "Não foi possível baixar esta mídia.",
                    Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
