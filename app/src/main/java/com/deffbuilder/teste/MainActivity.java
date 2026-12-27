package com.deffbuilder.teste;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.content.Intent;
import android.net.Uri;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
public class MainActivity extends AppCompatActivity {
  private WebView webView;
  @Override protected void onCreate(Bundle state) {
    super.onCreate(state);
    webView = new WebView(this);
    webView.getSettings().setJavaScriptEnabled(true);
    webView.getSettings().setDomStorageEnabled(true);
    webView.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        Uri uri = request.getUrl();
        if ("file".equals(uri.getScheme()) && uri.toString().startsWith("file:///android_asset/")) return false;
        if ("https".equals(uri.getScheme()) || "http".equals(uri.getScheme())) {
          startActivity(new Intent(Intent.ACTION_VIEW, uri)); return true;
        }
        return true;
      }
    });
    setContentView(webView);
    if (state == null) webView.loadUrl("file:///android_asset/index.html");
    else webView.restoreState(state);
    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override public void handleOnBackPressed() {
        if (webView.canGoBack()) webView.goBack(); else finish();
      }
    });
  }
  @Override protected void onSaveInstanceState(Bundle out) { webView.saveState(out); super.onSaveInstanceState(out); }
  @Override protected void onDestroy() { if (webView != null) webView.destroy(); super.onDestroy(); }
}