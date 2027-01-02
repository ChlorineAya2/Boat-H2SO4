package org.mcpel.launcher.h2so4.game;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;
import org.mcpel.launcher.h2so4.app.BoatColors;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** Editor-only selection UI. Shares physical positions, never the live keyboard's input. */
final class KeyPicker {
    private final android.app.Activity host;
    private final Dialog dialog;
    private final BoatColors colors;
    private final List<Integer> selected;
    private final LinearLayout chips;
    private final TextView title,detail,done;
    private final TextView keyboardTab,mouseTab;
    private final Board board;
    private final LinearLayout mouse;
    private final Map<Integer,TextView> faces=new LinkedHashMap<>();
    private int dp(int n){return Math.round(n*host.getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int r){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(r));return g;
    }
    private TextView label(String s,int size){
        TextView v=new TextView(host);v.setText(s);v.setGravity(Gravity.CENTER);
        v.setTypeface(android.graphics.Typeface.create("sans-serif-medium",0));
        v.setMaxLines(1);v.setHorizontallyScrolling(false);v.setIncludeFontPadding(false);v.setTextColor(colors.FG);
        v.setAutoSizeTextTypeUniformWithConfiguration(5,size,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        return v;
    }
    private void tint(TextView v,int bg,int fg,int r){
        v.setTextColor(fg);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26000000),shape(bg,r),shape(-1,r)));
    }
    static String shortName(int code){
        switch(code){
            case 0:return "Pri";
            case 1:return "Sec";
            case 2:return "Mid";
            case CustomKey.SCROLL_UP:return get("touch_wheel_up");
            case CustomKey.SCROLL_DOWN:return get("touch_wheel_down");
            default:return CustomKey.mouse(code)?"M"+(code+1):CustomKey.ALLOWED.get(code).label;
        }
    }
    static String full(int code){
        if(code==0)return get("key_mouse_pri");
        if(code==1)return get("key_mouse_sec");
        if(code==2)return get("key_mouse_mid");
        if(CustomKey.mouse(code))return String.format(Locale.ROOT,get("key_mouse_number"),code+1);
        if(code==CustomKey.SCROLL_UP)return get("key_scroll_up");
        if(code==CustomKey.SCROLL_DOWN)return get("key_scroll_down");
        if(code>=320&&code<=335)return get("key_numpad")+" "+CustomKey.ALLOWED.get(code).label;
        if(code>=340&&code<=347){
            String[] mod={"Shift","Control","Alt","Windows"};
            return get(code>=344?"key_right":"key_left")+" "+mod[code%4];
        }
        switch(code){
            case 32:return "Space";
            case 96:return "Grave accent  ` / ~";
            case 259:return "Backspace";
            case 260:return "Insert";
            case 261:return "Delete";
            case 262:return "Right Arrow";
            case 263:return "Left Arrow";
            case 264:return "Down Arrow";
            case 265:return "Up Arrow";
            case 266:return "Page Up";
            case 267:return "Page Down";
            case 280:return "Caps Lock";
            case 281:return "Scroll Lock";
            case 282:return "Num Lock";
            case 283:return "Print Screen";
            case 284:return "Pause / Break";
            case 348:return "Context Menu";
            default:return CustomKey.ALLOWED.get(code).label;
        }
    }
    static String summary(List<Integer> codes){
        List<String> names=new ArrayList<>();
        for(int code:codes)names.add(full(code));
        return String.join(" + ",names);
    }
    KeyPicker(android.app.Activity host,TouchPad pad,List<Integer> old,Consumer<List<Integer>> commit){
        this.host=host;colors=new BoatColors(host);selected=new ArrayList<>(old);
        dialog=new Dialog(host);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(false);
        LinearLayout root=new LinearLayout(host);root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(shape(colors.BG,22));root.setPadding(dp(10),dp(5),dp(10),dp(7));
        LinearLayout header=new LinearLayout(host);header.setGravity(Gravity.CENTER_VERTICAL);
        title=label("",16);title.setGravity(Gravity.CENTER_VERTICAL);title.setPadding(dp(8),0,dp(8),0);
        header.addView(title,new LinearLayout.LayoutParams(0,-1,1));
        keyboardTab=label(get("key_keyboard_tab"),14);mouseTab=label(get("key_mouse_tab"),14);
        header.addView(keyboardTab,dp(86),dp(38));header.addView(mouseTab,dp(78),dp(38));
        TextView cancel=label(get("msg_cancel"),14);cancel.setTextColor(colors.ACC);
        cancel.setOnClickListener(v->dialog.dismiss());header.addView(cancel,dp(74),-1);
        done=label(get("msg_done"),14);tint(done,colors.ACC,colors.ON_ACC,22);
        done.setOnClickListener(v->{dialog.dismiss();commit.accept(new ArrayList<>(selected));});
        header.addView(done,dp(82),dp(38));root.addView(header,-1,dp(44));
        chips=new LinearLayout(host);chips.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        HorizontalScrollView strip=new HorizontalScrollView(host);
        strip.setScrollbarFadingEnabled(false);strip.setFillViewport(true);
        strip.addView(chips,-2,-1);root.addView(strip,-1,dp(42));
        detail=label("",14);detail.setTextColor(colors.ACC);
        detail.setGravity(Gravity.CENTER_VERTICAL);detail.setPadding(dp(8),0,dp(8),0);
        root.addView(detail,-1,dp(30));
        board=new Board();
        root.addView(board,new LinearLayout.LayoutParams(-1,0,1));
        for(Keyboard104.Key key:CustomKey.ALLOWED.values()){
            TextView face=label(key.label,key.label.length()>1?13:16);
            face.setContentDescription(full(key.code));face.setPadding(dp(1),0,dp(1),0);
            face.setOnClickListener(v->toggle(key.code));faces.put(key.code,face);board.addView(face);
        }
        // 两页共用选中列表，支持键鼠混合组合；不向运行时的 104 键全键盘添加鼠标控件。
        mouse=new LinearLayout(host);mouse.setOrientation(LinearLayout.VERTICAL);mouse.setGravity(Gravity.CENTER);
        root.addView(mouse,new LinearLayout.LayoutParams(-1,0,1));
        int[][] rows={{0,2,1},{3,4,5,6,7},{CustomKey.SCROLL_UP,CustomKey.SCROLL_DOWN}};
        for(int[] codes:rows){
            LinearLayout line=new LinearLayout(host);
            mouse.addView(line,new LinearLayout.LayoutParams(-1,0,1));
            for(int code:codes){
                TextView face=label(full(code),16);face.setPadding(dp(4),0,dp(4),0);
                face.setOnClickListener(v->toggle(code));faces.put(code,face);
                LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(0,-1,1);
                cell.setMargins(dp(4),dp(4),dp(4),dp(4));line.addView(face,cell);
            }
        }
        keyboardTab.setOnClickListener(v->tab(false));mouseTab.setOnClickListener(v->tab(true));
        tab(!old.isEmpty()&&!CustomKey.ALLOWED.containsKey(old.get(0)));
        render(selected.isEmpty()?-1:selected.get(selected.size()-1));
        dialog.setContentView(root);
        Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(0));
        pad.settings.panelAlpha(w,false);
        w.getDecorView().setSystemUiVisibility(5894);w.setDimAmount(.5f);
        dialog.show();
        // The fullscreen editor spans the camera cutout, whereas a dialog uses the safe area.
        WindowInsets insets=pad.getRootWindowInsets();
        DisplayCutout cutout=insets==null?null:insets.getDisplayCutout();
        int safe=pad.getWidth()-(cutout==null?0:cutout.getSafeInsetLeft()+cutout.getSafeInsetRight());
        w.setLayout(Math.min(dp(1000),safe-dp(24)),Math.min(dp(415),pad.getHeight()-dp(16)));
    }
    private void tab(boolean showMouse){
        board.setVisibility(showMouse?View.GONE:View.VISIBLE);mouse.setVisibility(showMouse?View.VISIBLE:View.GONE);
        keyboardTab.setSelected(!showMouse);mouseTab.setSelected(showMouse);
        tint(keyboardTab,showMouse?0:colors.TINT,colors.ACC,20);
        tint(mouseTab,showMouse?colors.TINT:0,colors.ACC,20);
    }
    private void toggle(int code){
        if(!selected.remove(Integer.valueOf(code))){
            if(selected.size()>=CustomKey.LIMIT){Toast.makeText(host,get("key_limit_hint"),Toast.LENGTH_SHORT).show();return;}
            selected.add(code);
        }
        render(code);
    }
    private void render(int code){
        title.setText(get("key_picker")+"   "+selected.size()+" / "+CustomKey.LIMIT);
        if(selected.isEmpty())done.setText(get("key_no_codes"));else done.setText(get("msg_done"));
        detail.setText(code<0?get("key_limit_hint"):get("key_actual")+"  "+full(code));
        chips.removeAllViews();
        if(selected.isEmpty())chips.addView(label(get("key_select_hint"),13),-1,-1);
        for(int k:selected){
            TextView chip=label(full(k)+"  ×",14);tint(chip,colors.ACC,colors.ON_ACC,16);
            chip.setPadding(dp(6),0,dp(6),0);chip.setOnClickListener(v->toggle(k));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(93),dp(34));
            lp.setMargins(dp(3),0,dp(3),0);chips.addView(chip,lp);
        }
        if(!selected.isEmpty())chips.post(()->{
            if(chips.getParent() instanceof HorizontalScrollView)
                ((HorizontalScrollView)chips.getParent()).fullScroll(View.FOCUS_RIGHT);
        });
        for(Map.Entry<Integer,TextView> entry:faces.entrySet()){
            int k=entry.getKey();boolean on=selected.contains(k);
            boolean accent=k>=340&&k<=348||k==257||k==335||k>=262&&k<=265;
            TextView face=entry.getValue();face.setSelected(on);
            tint(face,on?colors.ACC:accent?colors.TINT:colors.CARD,on?colors.ON_ACC:colors.FG,6);
        }
    }
    private final class Board extends ViewGroup {
        Board(){super(KeyPicker.this.host);}
        private void place(int width,int height,boolean measure){
            float unit=Math.min(width/23f,height/6.25f);
            float x0=(width-unit*23)/2,y0=(height-unit*6.25f)/2;
            int gap=Math.max(1,Math.round(unit*.045f));
            for(Keyboard104.Key key:CustomKey.ALLOWED.values()){
                View v=faces.get(key.code);
                int x=Math.round(x0+(key.x-Keyboard104.X)*unit)+gap;
                int y=Math.round(y0+(key.y-Keyboard104.Y)*unit)+gap;
                int w=Math.max(1,Math.round(key.w*unit)-gap*2),h=Math.max(1,Math.round(key.h*unit)-gap*2);
                if(measure)v.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
                else v.layout(x,y,x+w,y+h);
            }
        }
        protected void onMeasure(int w,int h){
            int width=MeasureSpec.getSize(w),height=MeasureSpec.getSize(h);
            setMeasuredDimension(width,height);place(width,height,true);
        }
        protected void onLayout(boolean changed,int l,int t,int r,int b){place(r-l,b-t,false);}
    }
}
