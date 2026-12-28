package com.fractalarena.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(UpdateSignaturePlugin.class);
        super.onCreate(savedInstanceState);
    }
}
