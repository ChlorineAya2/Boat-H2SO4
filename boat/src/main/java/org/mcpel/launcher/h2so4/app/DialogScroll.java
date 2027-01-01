package org.mcpel.launcher.h2so4.app;

import android.view.View;
import android.widget.ScrollView;

/** Keep actions outside the scrollable body and show overflow on short screens. */
public final class DialogScroll {
    private DialogScroll(){}
    public static ScrollView wrap(View body){
        ScrollView scroll=new ScrollView(body.getContext());
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setScrollbarFadingEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        scroll.addView(body,-1,-2);
        return scroll;
    }
}
