package org.mcpel.launcher.h2so4;
import android.app.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
final class InstanceViews {
    final Instances owner;final Home ui;
    InstanceViews(Instances o){owner=o;ui=o.ui;}
    ImageView icon(LinearLayout row,String name,int size){
        ImageView img=new ImageView(ui);int id=ui.getResources().getIdentifier("badge_"+name,"drawable",ui.getPackageName());
        img.setImageResource(id);img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(img,ui.u(size),ui.u(size));ui.gap(row,13,0);return img;
    }
    static String gameIcon(String type){return type.equals("snapshot")?"craft_table":"grass";}
    void game(LinearLayout list,GameStore.Entry e,Runnable click){
        LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,14,10,12,10);
        icon(row,gameIcon(e.type),36);
        LinearLayout body=ui.box(row,false,-1,-2);ui.weight(body);
        ui.text(body,e.id,17,25,ui.FG,true);
        boolean current=owner.changing!=null&&owner.changing.base.equals(e.id);
        ui.text(body,(e.extra?Language.get("extra14")+" · ":"")+(e.era().isEmpty()?"":e.era()+" · ")+e.date+(current?Language.get("msg_current_version"):""),13,21,ui.MUTED,false);
        row.setBackground(ui.ripple(current?ui.TINT:0,20));ui.glyph(row,"next",ui.MUTED,20);ui.press(row,e.id,click);
    }
    class Tags extends ViewGroup {
        Tags(){super(ui);}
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
        void tag(String name,boolean primary){
            TextView label=new TextView(ui);label.setText(name);label.setTextSize(12);
            label.setTextColor(primary?ui.ACC:ui.FG);label.setBackground(ui.bg(primary?ui.TINT:ui.CARD,9));
            ui.pad(label,8,3,8,3);addView(label);
        }
    }
    void identity(LinearLayout row,String key,boolean detail){
        Profiles.Profile p=owner.profile(key);VersionSpec spec=owner.configs.get(key);
        List<Loaders.Choice> parts=owner.visibleParts(p);
        icon(row,parts.isEmpty()?gameIcon(spec==null?"":spec.type):parts.get(0).k.icon(),detail?43:35);
        LinearLayout body=ui.box(row,false,-1,-2);ui.weight(body);
        TextView title=ui.text(body,p.folder,detail?21:17,detail?31:25,ui.FG,true);
        if(!detail){title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);}
        ui.gap(body,0,5);
        Tags tags=new Tags();body.addView(tags,-1,-2);tags.tag(p.base,true);
        if(spec==null)tags.tag(Language.get("msg_repair_needed"),false);
        else if(parts.isEmpty())tags.tag(Language.get("msg_vanilla_199"),false);
        for(Loaders.Choice c:parts)tags.tag(c.label(),false);
    }
    void row(LinearLayout list,String key,boolean select){
        boolean active=key.equals(ui.selected);
        LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,13,12,12,12);identity(row,key,false);
        if(active)ui.glyph(row,"check",ui.ACC,22);
        if(!select)ui.glyph(row,"next",ui.MUTED,20);
        row.setBackground(ui.ripple(active?ui.CARD:0,20));
        ui.press(row,owner.folder(key)+Language.get("msg_separator_165")+owner.description(key)+(active?Language.get("msg_selected"):""),()->{
            if(select)owner.select(key);else owner.detail(key);
        });
        ui.gap(list,0,4);
    }
    void header(LinearLayout list,String key){
        LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,6,10,4,16);identity(row,key,true);
    }
    EditText edit(LinearLayout body,String hint){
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
        AlertDialog d=owner.show(owner.dialog(Language.get("msg_rename_folder")).setView(body).setNegativeButton(Language.get("msg_cancel"),null).setPositiveButton(Language.get("msg_save"),null));
        d.getButton(-1).setOnClickListener(v->{
            try{owner.profiles.rename(owner.profile(key),field.getText().toString());
                owner.dismiss();ui.refresh();owner.renderDetail(list,key);}
            catch(Exception ex){msg.setText(ex.getMessage());msg.setTextColor(ui.ERROR);}
        });
    }
}
