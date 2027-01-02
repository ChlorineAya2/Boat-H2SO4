package org.mcpel.launcher.h2so4.content;

import android.app.AlertDialog;
import android.view.Gravity;
import android.widget.*;
import java.util.*;
import java.util.function.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** 多选包含尚未滚动加载的项目。选择和确认都引用同一批列表对象，不按可见行号删除。 */
final class BatchDelete {
    static <T> void button(ContentPage p,List<T> items,Function<T,String> label,Consumer<List<T>> remove){
        if(items.isEmpty())return;
        LinearLayout row=p.ui.box(p.body,true,-1,48);
        row.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        LinearLayout button=p.ui.box(row,true,-2,46);
        p.ui.pad(button,12,0,12,0);
        button.setBackground(p.ui.ripple(0,22));
        p.ui.glyph(button,"multi",p.ui.ACC,20);p.ui.gap(button,6,0);
        p.ui.text(button,get("batch14"),14,36,p.ui.ACC,true).setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        p.ui.press(button,get("batch14"),()->choose(p,items,label,remove));
    }
    private static <T> void choose(ContentPage p,List<T> items,Function<T,String> label,Consumer<List<T>> remove){
        String[] names=new String[items.size()];
        for(int i=0;i<names.length;i++)names[i]=label.apply(items.get(i));
        String title=get("batch14");
        AlertDialog dialog=p.db.show(p.db.dialog(title)
            .setMultiChoiceItems(names,null,(d,i,checked)->update((AlertDialog)d,title))
            .setNeutralButton(get("all14"),null).setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("delete14"),null));
        ListView list=dialog.getListView();
        update(dialog,title);
        dialog.getButton(-3).setOnClickListener(v->{
            boolean all=list.getCheckedItemCount()!=items.size();
            for(int i=0;i<items.size();i++)list.setItemChecked(i,all);
            update(dialog,title);
        });
        dialog.getButton(-1).setTextColor(p.ui.ERROR);
        dialog.getButton(-1).setOnClickListener(v->{
            List<T> chosen=new ArrayList<>();
            List<String> labels=new ArrayList<>();
            for(int i=0;i<items.size();i++)if(list.isItemChecked(i)){
                chosen.add(items.get(i));labels.add(names[i]);
            }
            if(chosen.isEmpty())return;
            String scope=p.worlds!=null?get(p.worlds.history?"world_history":"world_list"):get(p.section.title);
            if(p.data)scope+=" · "+p.world;
            String msg=p.profile.folder+" · "+scope+"\n\n"+get("batch_warning")+(p.data?"\n"+get("data_hint"):"")+"\n\n"+String.join("\n",labels);
            p.db.show(p.db.dialog(title+" ("+chosen.size()+")").setMessage(msg)
                .setNegativeButton(get("msg_cancel"),null)
                .setPositiveButton(get("delete14"),(d,i)->remove.accept(chosen)));
        });
    }
    private static void update(AlertDialog dialog,String title){
        int count=dialog.getListView().getCheckedItemCount();
        dialog.setTitle(title+" ("+count+"/"+dialog.getListView().getCount()+")");
        Button delete=dialog.getButton(-1);
        delete.setEnabled(count>0);
        delete.setAlpha(count>0?1f:.4f);
    }
}
