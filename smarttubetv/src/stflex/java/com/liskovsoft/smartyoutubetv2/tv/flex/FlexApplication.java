package com.liskovsoft.smartyoutubetv2.tv.flex;

import com.liskovsoft.smartyoutubetv2.tv.ui.main.MainApplication;

public class FlexApplication extends MainApplication {
    @Override
    public void onCreate() {
        super.onCreate();
        FlexColors.install(this);
    }
}
