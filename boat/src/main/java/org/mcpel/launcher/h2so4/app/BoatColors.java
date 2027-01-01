package org.mcpel.launcher.h2so4.app;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.content.res.Configuration;

/** Dynamic launcher colours shared by Home and the game overlay. */
public final class BoatColors {
    public final boolean dark;
    public int FG,MUTED,BG,ACC,ON_ACC,TINT,CARD,ERROR,sky;
    public BoatColors(android.content.Context c){
        dark=(c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        sky=dark?0xff142539:0xffd0f0fb;
        FG=dark?0xffe2ebe5:0xff17241f;MUTED=dark?0xffb6c9c0:0xff51635d;
        BG=dark?0xff111c19:0xfff7fbf7;CARD=dark?0xff22332e:0xffe8f1ec;
        ACC=dark?0xff72dbba:0xff006c52;ON_ACC=dark?0xff003828:0xffffffff;
        TINT=dark?0xff124f40:0xffb9f1dc;ERROR=dark?0xffffb4ab:0xffad2720;
        if(Build.VERSION.SDK_INT>=31){
            ACC=c.getColor(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_600);
            ON_ACC=dark?c.getColor(android.R.color.system_accent1_800):Color.WHITE;
            TINT=c.getColor(dark?android.R.color.system_accent1_700:android.R.color.system_accent1_100);
            FG=c.getColor(dark?android.R.color.system_neutral1_100:android.R.color.system_neutral1_900);
            MUTED=c.getColor(dark?android.R.color.system_neutral2_200:android.R.color.system_neutral2_700);
            BG=c.getColor(dark?android.R.color.system_neutral1_900:android.R.color.system_neutral1_10);
            CARD=c.getColor(dark?android.R.color.system_neutral2_800:android.R.color.system_neutral2_100);
        }
        // Keep the system hue, with quieter surfaces than the accent used for actions.
        BG=soften(BG,.48f);CARD=soften(CARD,.30f);TINT=soften(TINT,.48f);
        ACC=soften(ACC,.78f);ON_ACC=soften(ON_ACC,.78f);
        FG=soften(FG,.70f);MUTED=soften(MUTED,.6f);
    }
    // 默认模板始终保留淡色底和细描边，是否正在使用由独立的状态按钮表示。
    public static GradientDrawable defaultLayout(int card,int accent,int radius,int stroke){
        GradientDrawable background=new GradientDrawable();
        background.setCornerRadius(radius);
        background.setStroke(Math.max(1,stroke),(accent&0xffffff)|0x55000000);
        background.setColor(soften(Color.rgb((Color.red(card)*7+Color.red(accent))/8,
                (Color.green(card)*7+Color.green(accent))/8,
                (Color.blue(card)*7+Color.blue(accent))/8),.78f));
        return background;
    }
    private static int soften(int color,float chroma){
        int r=Color.red(color),g=Color.green(color),b=Color.blue(color);
        float gray=.2126f*r+.7152f*g+.0722f*b;
        return Color.rgb(Math.round(gray+(r-gray)*chroma),Math.round(gray+(g-gray)*chroma),
            Math.round(gray+(b-gray)*chroma));
    }
}
