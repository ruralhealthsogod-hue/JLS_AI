package com.jlsai.assistant;

import android.os.Bundle;
import android.webkit.WebSettings;

import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // The app is loaded from Capacitor's local HTTPS origin and connects
        // to Ollama over HTTP on the user's trusted private LAN.
        // Compatibility mode allows this local-network API request in WebView.
        if (bridge != null && bridge.getWebView() != null) {
            bridge.getWebView().getSettings().setMixedContentMode(
                WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            );
        }
    }
}
