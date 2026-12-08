package gr.loopchat.app;

import android.os.Build;
import android.webkit.CookieManager;
import android.webkit.WebSettings;
import android.webkit.WebView;

/** Existing production browser settings, shared by future service-owned host. */
final class BrowserConfiguration {
 static void configure(WebView web){
  WebSettings w=web.getSettings();
  w.setJavaScriptEnabled(true);w.setDomStorageEnabled(true);w.setAllowFileAccess(false);w.setAllowContentAccess(false);
  w.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);w.setJavaScriptCanOpenWindowsAutomatically(false);w.setSupportMultipleWindows(false);
  CookieManager.getInstance().setAcceptCookie(true);
  if(Build.VERSION.SDK_INT>=26)web.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT,false);
 }
}
