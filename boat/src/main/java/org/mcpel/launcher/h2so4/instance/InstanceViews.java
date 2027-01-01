package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.app.DialogScroll;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.loader.ActivePack;

import android.app.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
public final class InstanceViews {
    final Instances owner;final Home ui;
    InstanceViews(Instances o){owner=o;ui=o.ui;}
    private final Map<String,Integer> badges=new HashMap<>();
    public int badge(String name){
        return badges.computeIfAbsent(name,key->ui.getResources().getIdentifier("badge_"+key,"drawable",ui.getPackageName()));
    }
    public static String badgeName(VersionSpec spec,List<Loaders.Choice> parts){
        return parts.isEmpty()?gameIcon(spec==null?"":spec.type):parts.get(0).k.icon();
    }
    public ImageView icon(LinearLayout row,String name,int size){
        ImageView img=new ImageView(ui);
        img.setImageResource(badge(name));img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(img,ui.u(size),ui.u(size));ui.gap(row,13,0);return img;
    }
    public static String gameIcon(String type){return type.equals("snapshot")?"craft_table":"grass";}
    void game(LinearLayout list,GameStore.Entry e,Runnable click){
        LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,14,10,12,10);
        icon(row,gameIcon(e.type),36);
        LinearLayout body=ui.box(row,false,-1,-2);ui.weight(body);
        ui.text(body,e.id,17,25,ui.FG,true);
        boolean current=owner.changing!=null&&owner.changing.base.equals(e.id);
        ui.text(body,(e.extra?Language.get("extra14")+" · ":"")+(e.era().isEmpty()?"":e.era()+" · ")+e.date+(current?Language.get("msg_current_version"):""),13,21,ui.MUTED,false);
        row.setBackground(ui.ripple(current?ui.TINT:0,20));ui.glyph(row,"next",ui.MUTED,20);ui.press(row,e.id,click);
    }
    public class Tags extends ViewGroup {
        final boolean inCard;
        Tags(){this(false);}
        public Tags(boolean onCard){super(ui);inCard=onCard;}
        protected LayoutParams generateDefaultLayoutParams(){return new LayoutParams(-2,-2);}
        int place(int width,boolean layout){
            int x=0,y=0,h=0;
            for(int i=0;i<getChildCount();i++){
                View v=getChildAt(i);
                if(!layout)v.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.AT_MOST),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
                int w=v.getMeasuredWidth();
                if(x>0&&x+w>width){x=0;y+=h+ui.u(5);h=0;}
                if(layout)v.layout(x,y,x+w,y+v.getMeasuredHeight());
                h=Math.max(h,v.getMeasuredHeight());x+=w+ui.u(5);
            }return y+h;
        }
        protected void onMeasure(int w,int h){int width=MeasureSpec.getSize(w);setMeasuredDimension(width,place(width,false));}
        protected void onLayout(boolean c,int l,int t,int r,int b){place(r-l,true);}
        public void tag(String name,boolean primary){
            TextView label=new TextView(ui);label.setText(name);label.setTextSize(12);
            label.setMaxLines(2);label.setEllipsize(TextUtils.TruncateAt.END);label.setTooltipText(name);
            label.setTextColor(primary?ui.ACC:ui.FG);label.setBackground(ui.bg(primary?ui.TINT:inCard?ui.BG:ui.CARD,9));
            ui.pad(label,8,3,8,3);addView(label);
        }
        void setTagText(int index,String name){
            if(index==getChildCount()){tag(name,index==0);return;}
            TextView label=(TextView)getChildAt(index);
            if(!TextUtils.equals(label.getText(),name)){label.setText(name);label.setTooltipText(name);}
        }
    }
    private final class Identity {
        final ImageView image;
        final TextView title;
        final Tags tags=new Tags();
        Identity(LinearLayout row,boolean detail){
            image=new ImageView(ui);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            int size=ui.u(detail?43:35);row.addView(image,size,size);ui.gap(row,13,0);
            LinearLayout body=ui.box(row,false,-1,-2);ui.weight(body);
            title=ui.text(body,"",detail?21:17,detail?31:25,ui.FG,true);
            if(!detail){title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);}
            ui.gap(body,0,5);body.addView(tags,-1,-2);
        }
        void bind(Profiles.Profile p,VersionSpec spec,List<Loaders.Choice> parts){
            image.setImageResource(badge(badgeName(spec,parts)));
            title.setText(p.folder);
            int i=0;
            tags.setTagText(i++,p.base);
            if(spec==null)tags.setTagText(i++,Language.get("msg_repair_needed"));
            else if(parts.isEmpty())tags.setTagText(i++,Language.get("msg_vanilla_199"));
            for(Loaders.Choice c:parts)tags.setTagText(i++,c.label());
            if(tags.getChildCount()>i)tags.removeViews(i,tags.getChildCount()-i);
        }
    }
    public View destination(String key,boolean current,View recycled){
        LinearLayout row=(LinearLayout)recycled;
        if(row==null){
            row=ui.box(null,true,-1,-2);ui.pad(row,22,10,18,10);
            row.setTag(new Identity(row,false));
            TextView badge=ui.text(row,Language.get("layout_same_instance"),12,30,ui.ACC,true);
            badge.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
            ui.pad(badge,10,0,10,0);badge.setBackground(ui.bg(ui.TINT,15));
        }
        row.getChildAt(row.getChildCount()-1).setVisibility(current?View.VISIBLE:View.GONE);
        Profiles.Profile p=owner.profile(key);
        ((Identity)row.getTag()).bind(p,owner.configs.get(key),p.parts);
        return row;
    }
    private Thread labels;
    public void stopLabels(){
        if(labels!=null){labels.interrupt();labels=null;}
    }
    public void populate(boolean select){populate(select,select?owner::select:owner::detail);}
    public void populate(boolean select,java.util.function.Consumer<String> onChoose){
        ListView list=ui.instanceList;
        String player=ui.playerId(),selected=ui.selected;
        List<Profiles.Profile> entries=new ArrayList<>();
        List<Profiles.Profile> managed=new ArrayList<>();
        Map<String,List<Loaders.Choice>> filtered=new HashMap<>();
        for(String key:owner.order()){
            Profiles.Profile p=owner.profile(key);
            entries.add(p);
            if(ActivePack.hasManagedMods(p))managed.add(p);
        }
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return entries.size();}
            public Profiles.Profile getItem(int i){return entries.get(i);}
            public long getItemId(int i){return i;}
            // A separate type for the selected row keeps its checkmark and ripple
            // out of the normal pool, including when returning from a deletion.
            public int getViewTypeCount(){return 2;}
            public int getItemViewType(int i){return getItem(i).key.equals(selected)?1:0;}
            public View getView(int i,View recycled,ViewGroup parent){
                Profiles.Profile p=getItem(i);
                boolean active=getItemViewType(i)==1;
                LinearLayout row=(LinearLayout)recycled;
                if(row==null){
                    row=ui.box(null,true,-1,-2);ui.pad(row,13,12,12,16);
                    row.setTag(new Identity(row,false));
                    if(active)ui.glyph(row,"check",ui.ACC,22);
                    if(!select)ui.glyph(row,"next",ui.MUTED,20);
                    row.setBackground(ui.ripple(active?ui.CARD:0,20));
                }
                List<Loaders.Choice> parts=filtered.getOrDefault(p.key,p.parts);
                ((Identity)row.getTag()).bind(p,owner.configs.get(p.key),parts);
                ui.press(row,p.folder+Language.get("msg_separator_165")+Loaders.label(p.base,parts)
                    +(active?Language.get("msg_selected"):""),()->{
                    if(ui.instanceList!=list)return;
                    onChoose.accept(p.key);
                });
                return row;
            }
        };
        list.setAdapter(adapter);
        if(managed.isEmpty())return;
        // Only managed add-ons can have removal records on disk. Resolve them
        // once per sheet, without touching a recycled View from the worker.
        labels=new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            Map<String,List<Loaders.Choice>> changes=new HashMap<>();
            for(Profiles.Profile p:managed){
                if(Thread.currentThread().isInterrupted())return;
                try{
                    List<Loaders.Choice> parts=ActivePack.visibleParts(owner.store.root,p,player);
                    if(parts!=p.parts)changes.put(p.key,parts);
                }catch(Exception ignored){/* Keep the installed profile as fallback. */}
            }
            if(!changes.isEmpty())ui.runOnUiThread(()->{
                if(ui.instanceList!=list||ui.isDestroyed())return;
                filtered.putAll(changes);adapter.notifyDataSetChanged();
            });
        },"InstanceLabels");
        labels.start();
    }
    public void header(LinearLayout list,String key){
        LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,6,10,4,16);
        Profiles.Profile p=owner.profile(key);
        new Identity(row,true).bind(p,owner.configs.get(key),owner.visibleParts(p));
    }
    public EditText edit(LinearLayout body,String hint){
        EditText field=new EditText(ui);field.setSingleLine();field.setTextSize(15);
        field.setHint(hint);field.setHintTextColor(ui.MUTED);field.setTextColor(ui.FG);
        field.setBackground(ui.bg(ui.CARD,18));ui.pad(field,16,10,16,10);
        field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        body.addView(field,-1,ui.u(52));return field;
    }
    void rename(LinearLayout list,String key){
        LinearLayout body=ui.box(null,false,-1,-2);ui.pad(body,20,16,20,4);
        EditText field=edit(body,Language.get("msg_enter_a_folder_name"));field.setText(owner.folder(key));field.selectAll();
        TextView msg=ui.text(body,Language.get("msg_worlds_and_settings_move_with_this_folder"),13,40,ui.MUTED,false);
        AlertDialog d=owner.show(owner.dialog(Language.get("msg_rename_folder")).setView(DialogScroll.wrap(body)).setNegativeButton(Language.get("msg_cancel"),null).setPositiveButton(Language.get("msg_save"),null));
        d.getButton(-1).setOnClickListener(v->{
            try{owner.profiles.rename(owner.profile(key),field.getText().toString());
                owner.dismiss();ui.refresh();owner.renderDetail(list,key);}
            catch(Exception ex){msg.setText(ex.getMessage());msg.setTextColor(ui.ERROR);}
        });
    }
}
