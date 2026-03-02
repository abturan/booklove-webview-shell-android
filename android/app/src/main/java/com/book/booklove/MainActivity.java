package com.book.booklove;

import android.content.pm.ApplicationInfo;
import android.net.http.SslError;
import android.os.Bundle;
import android.util.Log;
import android.webkit.SslErrorHandler;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import com.capacitorjs.plugins.app.AppPlugin;
import com.capacitorjs.plugins.pushnotifications.PushNotificationsPlugin;
import com.getcapacitor.Bridge;
import com.getcapacitor.BridgeActivity;
import com.getcapacitor.BridgeWebViewClient;

public class MainActivity extends BridgeActivity {
    private static final String TAG = "BookLoveWebView";

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(BookLoveIAPPlugin.class);
        registerPlugin(BookLoveMetaAdsPlugin.class);
        registerPlugin(AppPlugin.class);
        registerPlugin(PushNotificationsPlugin.class);
        super.onCreate(savedInstanceState);
        if ((getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true);
        }

        Bridge bridge = getBridge();
        if (bridge != null) {
            Log.i(TAG, "Server URL: " + bridge.getServerUrl());
            Log.i(TAG, "App URL: " + bridge.getAppUrl());
            bridge.setWebViewClient(new BridgeWebViewClient(bridge) {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    // Capacitor's default behavior relies on allowNavigation. If we apply it to
                    // subframes/iframes, embedded third-party content may incorrectly open in the
                    // external browser. Only apply navigation override rules for the main frame.
                    if (request != null && !request.isForMainFrame()) {
                        return false;
                    }
                    return super.shouldOverrideUrlLoading(view, request);
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                    super.onReceivedError(view, request, error);
                    if (request.isForMainFrame()) {
                        Log.e(
                            TAG,
                            "WebView error " + error.getErrorCode() + " " + error.getDescription() + " url=" + request.getUrl()
                        );
                    }
                }

                @Override
                public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
                    Log.e(TAG, "WebView SSL error: " + error.toString());
                    super.onReceivedSslError(view, handler, error);
                }
            });
        }
    }
}
