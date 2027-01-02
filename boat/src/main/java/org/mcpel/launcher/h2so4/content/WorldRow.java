package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.home.*;
import android.graphics.Bitmap;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.*;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.function.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

// 存档管理和两个数据包入口共用。名称用于展示，真正安装始终用选中的文件夹。
final class WorldRow {
    static LinearLayout info(Home ui,LinearLayout row,WorldStore.Entry e,ExecutorService worker,BooleanSupplier active){
        FrameLayout art=new FrameLayout(ui);row.addView(art,ui.u(46),ui.u(46));
        art.setBackground(ui.bg(ui.TINT,10));art.setClipToOutline(true);
        art.addView(new Glyph(ui,e.backup?"layers":"world",ui.ACC),new FrameLayout.LayoutParams(ui.u(28),ui.u(28),Gravity.CENTER));
        if(e.data!=null)worker.execute(()->{
            if(Thread.currentThread().isInterrupted())return;
            try{
                Bitmap image=ContentPage.decode(e.icon());
                if(image!=null)ui.runOnUiThread(()->{
                    if(!active.getAsBoolean())return;
                    ImageView icon=new ImageView(ui);icon.setImageBitmap(image);
                    icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    art.removeAllViews();art.addView(icon,-1,-1);
                });
            }catch(IOException|RuntimeException|OutOfMemoryError ignored){/* 缺图或图片损坏时保留占位图标。 */}
        });
        ui.gap(row,12,0);
        LinearLayout labels=ui.box(row,false,-1,-2);ui.weight(labels);
        label(ui.text(labels,e.title(),16,24,ui.FG,true));
        label(ui.text(labels,e.file.getName(),12,19,ui.MUTED,false));
        return labels;
    }
    private static void label(TextView v){
        v.setSingleLine();v.setEllipsize(TextUtils.TruncateAt.MIDDLE);
    }
    static void choices(Home ui,LinearLayout list,List<WorldStore.Entry> entries,int start,
                        ExecutorService worker,BooleanSupplier active,Consumer<String> select){
        int end=Math.min(entries.size(),start+32);
        for(int i=start;i<end;i++){
            if(i>0)ui.instances.divide(list);
            WorldStore.Entry e=entries.get(i);
            LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,12,12,12,12);
            info(ui,row,e,worker,active);
            ui.gap(row,6,0);ui.glyph(row,"next",ui.MUTED,20);
            row.setBackground(ui.ripple(0,20));
            // 提示设在整行，避免文字单独接管触摸而使点标题无法选择。
            row.setTooltipText(e.title()+" · "+e.file.getName());
            ui.press(row,e.title()+" · "+e.file.getName(),()->{if(active.getAsBoolean())select.accept(e.file.getName());});
        }
        if(end<entries.size()){
            TextView more=ui.text(list,get("msg_load_more"),15,52,ui.ACC,true);
            more.setGravity(Gravity.CENTER);more.setBackground(ui.ripple(0,22));
            ui.press(more,get("msg_load_more"),()->{
                if(!active.getAsBoolean())return;
                list.removeView(more);choices(ui,list,entries,end,worker,active,select);
            });
        }
    }
}
