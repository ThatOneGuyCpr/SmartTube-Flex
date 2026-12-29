package com.liskovsoft.smartyoutubetv2.tv.flex;

import android.os.Bundle;

import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

/** Stands in for SmartTube's SignInActivity. */
public class FlexSignInActivity extends LeanbackActivity {
    @Override
    public void onCreate(Bundle state) {
        super.onCreate(null); // a new code every time
        getSupportFragmentManager().beginTransaction()
                .replace(android.R.id.content, new FlexSignInFragment()).commit();
    }

    @Override
    public void finish() {
        super.finish();
        finishReally();
    }
}
