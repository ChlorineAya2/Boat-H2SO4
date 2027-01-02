package org.mcpel.launcher.h2so4.game;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import org.mcpel.launcher.h2so4.app.BoatColors;
import org.mcpel.launcher.h2so4.app.DialogScroll;
import org.mcpel.launcher.h2so4.home.Glyph;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.app.Language.get;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

final class TouchSettings {
    static final int MAX_HANDLE_TRANSPARENCY=90;
    private static final String HANDLE_TRANSPARENCY="handleTransparency";
    private final SharedPreferences prefs;
    final SharedPreferences lensPrefs;
    final Map<String,String> labels=new LinkedHashMap<>();
    boolean grid,fallbackGrid,swap,gestures,showSlots,hidden,guard,followStick;
    int handleTransparency;
    int guardWidth,pointerSize;
    boolean trackpad,hidePointer,magnify,lensTranslucent,lensOverlap;
    int lensZoom;
    boolean trackStick,directStick,snapEdge,snapKey,gyro,reverseX,reverseY;
    int deadZone,snapGap,menuFade,sheetFade,sensitivity;

    TouchSettings(Context context){this(context,null);}
    TouchSettings(Context context,String instance){
        ctx=context;colors=new BoatColors(ctx);
        prefs=context.getSharedPreferences("game-touch",Context.MODE_MULTI_PROCESS);
        trackpad=prefs.getBoolean("menuTrackpad",false);
        hidePointer=prefs.getBoolean("menuPointerHidden",false);
        // 按实例固定 ID 隔离，未调整过的选项沿用升级前的偏好。位置和全屏选择只存在视图中。
        lensPrefs=instance==null?prefs:context.getSharedPreferences("input-lens-"+instance,Context.MODE_PRIVATE);
        magnify=lensPrefs.getBoolean("inputLens",prefs.getBoolean("inputLens",true));
        lensTranslucent=lensPrefs.getBoolean("lensTranslucent",prefs.getBoolean("lensTranslucent",false));
        lensOverlap=lensPrefs.getBoolean("lensOverlap",false);
        lensZoom=LensBounds.zoom(lensPrefs.getInt("lensZoom",LensBounds.MAX_ZOOM));
        pointerSize=MenuPointer.size(prefs.getInt("menuPointerSize",100));
        guard=prefs.getBoolean("guard",false);
        followStick=prefs.getBoolean("followStick",true);
        trackStick=prefs.getBoolean("trackStick",true);
        directStick=prefs.getBoolean("directStick",false);
        deadZone=prefs.getInt("deadZone",27);
        snapEdge=prefs.getBoolean("snapEdge",false);snapKey=prefs.getBoolean("snapKey",false);
        snapGap=prefs.getInt("snapGap",4);
        menuFade=prefs.getInt("menuFade",0);sheetFade=prefs.getInt("sheetFade",0);
        gyro=prefs.getBoolean("gyro",false);
        int previous=prefs.getInt("gyroSens",100);
        sensitivity=gyroSensitivity(previous);
        if(previous!=sensitivity)prefs.edit().putInt("gyroSens",sensitivity).apply();
        reverseX=prefs.getBoolean("gyroX",false);reverseY=prefs.getBoolean("gyroY",false);
        guardWidth=Math.max(10,Math.min(50,prefs.getInt("guardWidth",50)));
        hidden=prefs.getBoolean("hideKeys",false);
        grid=fallbackGrid=prefs.getBoolean("grid",true);swap=prefs.getBoolean("swap",false);
        handleTransparency=clampTransparency(prefs.getInt(HANDLE_TRANSPARENCY,0));
        gestures=prefs.getBoolean("gestures",false);showSlots=prefs.getBoolean("showSlots",false);
        labels.put("attack",get("msg_attack"));labels.put("use",get("msg_use"));
        labels.put("pickItem",get("touch_pick"));labels.put("jump",get("msg_jump"));
        labels.put("sneak",get("msg_sneak"));labels.put("sprint",get("msg_sprint"));
        labels.put("inventory",get("msg_inventory"));labels.put("drop",get("touch_drop"));
        labels.put("chat",get("touch_chat"));labels.put("command",get("touch_command"));
        labels.put("debug",get("touch_debug"));labels.put("esc","Esc");
        labels.put("swapOffhand",get("touch_swap_item"));labels.put("togglePerspective",get("touch_camera"));
        labels.put(WHEEL_UP,get("touch_wheel_up"));labels.put(WHEEL_DOWN,get("touch_wheel_down"));
        labels.put("forward","▲");labels.put("left","◀");labels.put("back","▼");labels.put("right","▶");
        for(int i=0;i<9;i++)labels.put(SLOTS[i],String.valueOf(i+1));
        labels.put("center",get("touch_center"));
    }
    private final Context ctx;
    float lensWindowScale(){
        return Math.max(.75f,Math.min(2f,lensPrefs.getFloat("inputLensScale",prefs.getFloat("inputLensScale",1f))));
    }
    private SharedPreferences storage(String key){
        return key.equals("inputLens")||key.equals("lensTranslucent")||key.equals("lensOverlap")||key.equals("lensZoom")?lensPrefs:prefs;
    }
    private final BoatColors colors;
    private final Paint handle=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path gear=gearPath();
    private static Path gearPath(){
        Path shape=new Path();
        shape.setFillType(Path.FillType.EVEN_ODD);
        for(int i=0;i<8;i++){
            for(int step=0;step<4;step++){
                double a=Math.toRadians(i*45+(step==0?-14:step==1?-9:step==2?9:14));
                float r=step==0||step==3?9.2f:12;
                float x=(float)Math.cos(a)*r,y=(float)Math.sin(a)*r;
                if(i==0&&step==0)shape.moveTo(x,y);else shape.lineTo(x,y);
            }
        }
        shape.close();
        shape.addCircle(0,0,4.3f,Path.Direction.CW);
        return shape;
    }
    void drawHandle(Canvas c,float x,float y,float progress){
        if(handleTransparency>0)c.saveLayerAlpha(x-38,y-38,x+38,y+38,Math.round((100-handleTransparency)*2.55f));
        drawHandleIcon(c,x,y,progress,progress>=0?255:232);
        if(handleTransparency>0)c.restore();
    }
    // 启动提示只复用图案，不应用玩家设置的悬浮窗透明度。
    void drawLaunchIcon(Canvas c){
        drawHandleIcon(c,0,0,-1,255);
    }
    private void drawHandleIcon(Canvas c,float x,float y,float progress,int backgroundAlpha){
        boolean down=progress>=0;
        handle.setStyle(Paint.Style.FILL);
        handle.setColor(0x46000000);c.drawRoundRect(x-29,y-26,x+31,y+34,18,18,handle);
        handle.setColor(down?colors.ACC:colors.TINT);handle.setAlpha(backgroundAlpha);
        c.drawRoundRect(x-30,y-30,x+30,y+30,18,18,handle);
        handle.setColor(down?colors.ON_ACC:colors.ACC);
        c.save();c.translate(x-10,y-10);c.drawPath(gear,handle);c.restore();
        handle.setStyle(Paint.Style.STROKE);handle.setStrokeCap(Paint.Cap.ROUND);
        handle.setStrokeWidth(2.3f);
        c.drawLine(x+19,y-19,x-19,y+19,handle);
        c.save();c.translate(x+10.5f,y+13.5f);
        c.drawRoundRect(-12,-7.7f,12,7.7f,3,3,handle);
        handle.setStyle(Paint.Style.FILL);
        for(int i=0;i<8;i++){
            float kx=-7.5f+(i%4)*5,ky=-4+i/4*4;
            c.drawRoundRect(kx-1.4f,ky-1.2f,kx+1.4f,ky+1.2f,.4f,.4f,handle);
        }
        c.drawRoundRect(-6,2.8f,6,5,1,1,handle);c.restore();
        if(progress>0){
            handle.setStyle(Paint.Style.STROKE);handle.setStrokeWidth(3);
            handle.setStrokeCap(Paint.Cap.ROUND);
            c.drawArc(x-34,y-34,x+34,y+34,-90,360*progress,false,handle);
        }
    }
    private static int clampTransparency(int n){return Math.min(MAX_HANDLE_TRANSPARENCY,Math.max(0,n));}
    void saveHandleTransparency(int value){
        handleTransparency=clampTransparency(value);
        prefs.edit().putInt(HANDLE_TRANSPARENCY,handleTransparency).apply();
    }
    private int dp(int d){return Math.round(d*ctx.getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int radius){
        GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(dp(radius));return b;
    }
    private TextView text(String s,int size,int ink){
        TextView t=new TextView(ctx);t.setText(s);t.setTextColor(ink);t.setTextSize(size);
        t.setGravity(Gravity.CENTER_VERTICAL);t.setIncludeFontPadding(false);return t;
    }
    private LinearLayout column(){
        LinearLayout l=new LinearLayout(ctx);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    private void fitText(TextView view,int lines){
        view.setMaxLines(lines);
        view.setHorizontallyScrolling(false);
        int max=Math.max(2,Math.round(view.getTextSize()));
        view.setAutoSizeTextTypeUniformWithConfiguration(1,max,1,android.util.TypedValue.COMPLEX_UNIT_PX);
    }
    private TextView action(String label,Runnable task,boolean filled){
        TextView t=text(label,14,filled?colors.ON_ACC:colors.ACC);
        t.setGravity(Gravity.CENTER);t.setTypeface(Typeface.create("sans-serif-medium",0));
        t.setPadding(dp(13),0,dp(13),0);t.setMinHeight(dp(40));
        fitText(t,1);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x26000000),
            shape(filled?colors.ACC:Color.TRANSPARENT,22),shape(Color.WHITE,22)));
        t.setOnClickListener(v->task.run());return t;
    }
    private Dialog frame(LinearLayout root,Runnable back){
        Dialog d=new Dialog(ctx);
        d.setCanceledOnTouchOutside(false);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        root.setBackground(shape(colors.BG,26));root.setPadding(dp(18),dp(12),dp(18),dp(12));
        d.setContentView(root);
        Window w=d.getWindow();w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(.46f);w.getDecorView().setSystemUiVisibility(5894);
        d.setOnKeyListener((dialog,k,e)->{
            if(k!=KeyEvent.KEYCODE_BACK&&k!=KeyEvent.KEYCODE_ESCAPE)return false;
            if(e.getAction()==KeyEvent.ACTION_UP&&!e.isCanceled()){if(back==null)d.dismiss();else back.run();}
            return true;
        });
        return d;
    }
    void confirmExit(Menu host,Runnable quit){
        confirmExit(host,quit,false);
    }
    TextView forceButton(Menu host,Runnable beforeQuit){
        TextView button=action(get("force_exit"),()->confirmExit(host,()->{
            beforeQuit.run();host.done();
        },true),false);
        button.setTextColor(colors.ERROR);
        return button;
    }
    private void confirmExit(Menu host,Runnable quit,boolean force){
        if(host.isFinishing())return;
        LinearLayout root=column();Dialog d=frame(root,null);
        LinearLayout message=column();
        TextView title=text(get(force?"force_exit_question":"touch_quit"),21,colors.FG);
        title.setPadding(dp(6),dp(10),0,dp(force?12:22));message.addView(title);
        if(force){
            TextView note=text(get("force_exit_hint"),15,colors.MUTED);
            note.setPadding(dp(6),0,dp(6),dp(20));message.addView(note);
        }
        root.addView(DialogScroll.wrap(message),new LinearLayout.LayoutParams(-1,-2,1));
        LinearLayout row=new LinearLayout(ctx);row.setGravity(Gravity.END);
        row.addView(action(get("msg_cancel"),d::dismiss,false),new LinearLayout.LayoutParams(0,dp(44),1));
        row.addView(action(get(force?"force_exit":"touch_quit_yes"),()->{d.dismiss();quit.run();},true),new LinearLayout.LayoutParams(0,dp(44),1));
        root.addView(row,-1,-2);
        d.show();d.getWindow().setLayout(Math.min(dp(340),host.getWindow().getDecorView().getWidth()-dp(32)),-2);
    }
    void open(TouchPad pad){new Panel(pad).show();}
    void panelAlpha(Window window,boolean menu){
        WindowManager.LayoutParams p=window.getAttributes();
        p.alpha=1-Math.min(80,Math.max(0,menu?menuFade:sheetFade))/100f;
        window.setAttributes(p);
    }
    private final class Panel {
        final TouchPad pad;
        final LinearLayout root=column(),body=column(),footer=new LinearLayout(ctx);
        final TextView title=text("",21,colors.FG);
        final TextView units=text(get("cursor_fixed"),13,colors.MUTED);
        final ScrollView scroll=DialogScroll.wrap(body);
        final Dialog dialog;
        int page;
        Panel(TouchPad pad){
            this.pad=pad;scene=pad.playing;
            title.setTypeface(Typeface.create("sans-serif-medium",0));title.setPadding(dp(6),0,0,dp(5));
            LinearLayout heading=new LinearLayout(ctx);
            fitText(title,1);heading.addView(title,new LinearLayout.LayoutParams(0,-1,1));
            units.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
            units.setPadding(0,0,dp(6),dp(4));fitText(units,1);
            heading.addView(units,new LinearLayout.LayoutParams(0,-1,1.3f));
            root.addView(heading,-1,dp(39));
            scroll.setVerticalFadingEdgeEnabled(true);
            scroll.setFadingEdgeLength(dp(8));
            scroll.setScrollBarStyle(View.SCROLLBARS_OUTSIDE_OVERLAY);
            root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            footer.setGravity(Gravity.CENTER_VERTICAL);root.addView(footer,-1,dp(46));
            dialog=frame(root,this::back);
            panelAlpha(dialog.getWindow(),true);
            dialog.setOnDismissListener(d->{pad.layoutButtons();pad.refreshChannel();pad.invalidate();});
        }
        void back(){if(page!=0){scene=pad.playing;page(page==6?5:0);}else dialog.dismiss();}
        void show(){
            page(0);dialog.show();
            dialog.getWindow().setLayout(Math.min(dp(434),pad.getWidth()-dp(28)),Math.min(dp(414),pad.getHeight()-dp(20)));
        }
        void item(View v){
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(4);
            v.setMinimumHeight(dp(46));body.addView(v,lp);
        }
        void note(String s){
            TextView t=text(s,13,colors.MUTED);t.setPadding(dp(10),dp(6),dp(10),dp(9));body.addView(t);
        }
        void link(String icon,String key,String subtitle,int target){
            link(icon,key,subtitle,()->page(target));
        }
        View link(String icon,String key,String subtitle,Runnable open){
            LinearLayout row=new LinearLayout(ctx);row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(15),dp(8),dp(15),dp(8));
            row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x23000000),shape(colors.CARD,17),null));
            row.addView(new Glyph(ctx,icon,colors.ACC),dp(23),dp(23));
            LinearLayout copy=column();copy.setPadding(dp(14),0,0,0);copy.addView(text(get(key),16,colors.FG));
            TextView sub=text(subtitle,12,colors.MUTED);sub.setPadding(0,dp(2),dp(10),0);copy.addView(sub);
            row.addView(copy,new LinearLayout.LayoutParams(0,-2,1));row.addView(new Glyph(ctx,"next",colors.MUTED),dp(18),dp(18));
            row.setOnClickListener(v->open.run());item(row);return row;
        }
        void commandLink(){
            View entry=link("terminal","quick_title",get("quick_summary"),()->{
                if(pad.commandsVisible())new QuickCommands((android.app.Activity)ctx,pad).open(dialog::dismiss);
            });
            entry.setVisibility(pad.commandsVisible()?View.VISIBLE:View.GONE);
            entry.post(new Runnable(){
                public void run(){
                    if(!entry.isAttachedToWindow()||page!=0)return;
                    entry.setVisibility(pad.commandsVisible()?View.VISIBLE:View.GONE);
                    entry.postDelayed(this,180);
                }
            });
        }
        void toggle(String label,String key,boolean value,boolean enabled){
            Switch s=new Switch(ctx);s.setText(label);s.setChecked(value);s.setEnabled(enabled);
            s.setTextColor(colors.FG);s.setTextSize(15);s.setAlpha(enabled?1f:.5f);
            s.setSwitchPadding(dp(8));fitText(s,2);
            s.setPadding(dp(14),dp(4),dp(14),dp(4));s.setBackground(shape(colors.CARD,15));
            int[][] states={{android.R.attr.state_checked},{}};
            s.setTrackTintList(new ColorStateList(states,new int[]{colors.ACC,colors.MUTED}));
            s.setThumbTintList(new ColorStateList(states,new int[]{colors.ON_ACC,colors.BG}));
            s.setOnCheckedChangeListener((view,on)->{
                storage(key).edit().putBoolean(key,on).apply();
                switch(key){
                    case "hideKeys":hidden=on;pad.releaseAll();pad.layoutButtons();pad.invalidate();break;
                    case "menuPointerHidden":hidePointer=on;pad.invalidate();break;
                    case "inputLens":magnify=on;pad.keyboard.updateLens();break;
                    case "lensTranslucent":lensTranslucent=on;pad.keyboard.lens.invalidate();break;
                    case "lensOverlap":lensOverlap=on;pad.keyboard.updateLens();break;
                    case "guard":guard=on;page(4);break;
                    case "followStick":followStick=on;page(4);break;
                    case "trackStick":trackStick=on;break;
                    case "directStick":directStick=on;break;
                    case "snapEdge":snapEdge=on;break;
                    case "snapKey":snapKey=on;break;
                    case "gyro":gyro=on;pad.updateGyro();break;
                    case "gyroX":reverseX=on;break;
                    case "gyroY":reverseY=on;break;
                    case "swap":swap=on;break;
                    case "gestures":gestures=on;break;
                    case "showSlots":showSlots=on;break;
                }
            });
            if("hideKeys".equals(key)||"inputLens".equals(key)||"lensTranslucent".equals(key)){
                LinearLayout row=new LinearLayout(ctx);row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(15),0,0,0);row.setBackground(shape(colors.CARD,17));
                row.addView(new Glyph(ctx,"inputLens".equals(key)?"lens":"lensTranslucent".equals(key)?"contrast":"eyeOff",colors.ACC),dp(23),dp(23));
                s.setBackground(null);row.addView(s,new LinearLayout.LayoutParams(0,dp(46),1));
                row.setOnClickListener(v->s.performClick());item(row);
            }else item(s);
        }
        String pointerSizeText(){
            return pad.art.selected==null?pointerSize+"%":pad.art.selected.entry.displaySize();
        }
        void cursorSizes(CursorArt art){
            int cols=Math.min(dp(434),pad.getWidth()-dp(28))>=dp(352)?2:1;
            LinearLayout row=null;
            int i=0;
            for(CursorArt.Image image:art.images){
                if(i++%cols==0){row=new LinearLayout(ctx);body.addView(row,-1,-2);}
                boolean on=art.selected==image;
                LinearLayout tile=new LinearLayout(ctx);
                tile.setGravity(Gravity.CENTER_VERTICAL);
                tile.setPadding(dp(12),0,dp(12),0);
                tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x23000000),
                        shape(on?colors.ACC:colors.CARD,16),null));
                tile.setSelected(on);
                tile.setContentDescription(image.entry.displaySize());
                TextView pixels=text(image.entry.size(),15,on?colors.ON_ACC:colors.FG);
                pixels.setTypeface(Typeface.create("sans-serif-medium",0));fitText(pixels,1);
                tile.addView(pixels,new LinearLayout.LayoutParams(0,-1,1));
                TextView percent=text(image.entry.percent(),13,on?colors.ON_ACC:colors.ACC);
                percent.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);fitText(percent,1);
                tile.addView(percent,dp(46),-1);
                tile.setOnClickListener(v->{
                    art.choose(image);page(6,scroll.getScrollY());
                });
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(48),1);
                lp.setMargins(dp(4),dp(3),dp(4),dp(3));row.addView(tile,lp);
            }
            if(cols==2&&i%2!=0){
                LinearLayout.LayoutParams gap=new LinearLayout.LayoutParams(0,1,1);
                gap.setMargins(dp(4),0,dp(4),0);
                row.addView(new Space(ctx),gap);
            }
        }
        void appearance(){
            CursorArt art=pad.art;
            LinearLayout row=null;
            if(art.selected==null){
                body.addView(text(get("pointer_color"),15,colors.FG),-1,dp(30));
                int[] palette={Color.WHITE,0xff15171c,0xff9c83ff,0xff158bff,0xff22d9ee,0xff38df90,
                    0xffc9f84e,0xffffdf43,0xffff9832,0xffff4d52,0xfffc76c2,0xff97a6b5};
                for(int i=0;i<palette.length;i++){
                    if(i%6==0){row=new LinearLayout(ctx);body.addView(row,-1,dp(48));}
                    int color=palette[i];boolean chosen=art.arrow.color==color;
                    TextView chip=action(chosen?"✓":"",()->{art.color(color);page(6);},false);
                    chip.setTextColor(Color.luminance(color)<.36f?Color.WHITE:Color.BLACK);
                    GradientDrawable swatch=shape(color,22);swatch.setStroke(dp(1),0x40808080);
                    chip.setBackground(swatch);
                    chip.setContentDescription(String.format(Locale.ROOT,"#%06X",color&0xffffff));
                    chip.setSelected(chosen);
                    LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(40),1);
                    lp.setMargins(dp(4),dp(3),dp(4),dp(3));row.addView(chip,lp);
                }
                note(get("pointer_builtin_hint"));
            }else cursorSizes(art);
            TextView pick=action(get("cursor_import"),()->art.pick(()->{
                if(dialog.isShowing())page(6);
            }),art.selected==null);
            if(art.selected==null)item(pick);
            else{
                pick.setBackground(new RippleDrawable(ColorStateList.valueOf(0x23000000),
                        shape(colors.TINT,22),null));
                row=new LinearLayout(ctx);row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(4),dp(5),dp(4),0);
                row.addView(action(get("cursor_restore"),()->{art.restore();page(6);},false),
                        new LinearLayout.LayoutParams(0,dp(44),1));
                row.addView(new Space(ctx),dp(8),1);
                row.addView(pick,new LinearLayout.LayoutParams(0,dp(44),1));
                item(row);
            }
        }
        void pointerPage(){
            LinearLayout modes=new LinearLayout(ctx);modes.setBackground(shape(colors.CARD,23));
            for(boolean option:new boolean[]{false,true}){
                modes.addView(action(get(option?"pointer_pad":"pointer_direct"),()->{
                    trackpad=option;prefs.edit().putBoolean("menuTrackpad",option).apply();
                    pad.invalidate();page(5);
                },trackpad==option),new LinearLayout.LayoutParams(0,dp(42),1));
            }
            item(modes);
            toggle(get("pointer_hide"),"menuPointerHidden",!trackpad&&hidePointer,!trackpad);
            link("tune","pointer_style",pad.art.selected==null?get("pointer_style_hint"):"CUR · "+pointerSizeText(),6);
            if(pad.art.selected==null)slider("pointer_size","menuPointerSize",MenuPointer.MIN,MenuPointer.MAX,pointerSize,100,n->pointerSize=n);
            note(get(trackpad?"pointer_pad_hint":"pointer_direct_hint"));
        }
        void slider(String title,String preference,int min,int max,int initial,int reset,java.util.function.IntConsumer apply){
            String label=get(title);
            LinearLayout row=new LinearLayout(ctx);row.setGravity(Gravity.CENTER_VERTICAL);
            TextView value=text(label+" · "+initial+"%",14,colors.FG);
            value.setPadding(dp(12),0,0,0);fitText(value,1);
            row.addView(value,new LinearLayout.LayoutParams(0,dp(40),1));
            SeekBar slider=new SeekBar(ctx);
            slider.setMax(max-min);slider.setProgress(initial-min);
            slider.setContentDescription(label);
            slider.setThumbTintList(ColorStateList.valueOf(colors.ACC));
            slider.setProgressTintList(ColorStateList.valueOf(colors.ACC));
            row.addView(action(get("tool_reset"),()->slider.setProgress(reset-min),false),dp(76),dp(40));
            body.addView(row,-1,dp(40));
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar s,int n,boolean user){
                    apply.accept(n+min);
                    value.setText(label+" · "+(n+min)+"%");
                    pad.invalidate();
                    if(!user)prefs.edit().putInt(preference,n+min).apply();
                }
                public void onStartTrackingTouch(SeekBar s){}
                public void onStopTrackingTouch(SeekBar s){prefs.edit().putInt(preference,s.getProgress()+min).apply();}
            });
            item(slider);
        }
        void changeMovement(boolean useGrid){
            if(useGrid==grid)return;
            try{
                TouchLayouts data=pad.layouts.reread();
                if(!data.ready())throw new java.io.IOException();
                TouchLayouts.Plan p=data.game.current();
                if(!p.keys.visible(LayoutKeys.MOVE))return;
                if(p.id==TouchLayouts.DEFAULT){
                    data.game.defaultGrid=useGrid;
                }else p.keys.movement(useGrid);
                data.save();pad.applyLayouts(data);page(1);
            }catch(java.io.IOException e){Toast.makeText(ctx,get("layout_error"),Toast.LENGTH_LONG).show();}
        }
        boolean scene;
        String sceneTitle(boolean game){return get(game?"layout_game":"layout_menu");}
        // 每次新开菜单按实际场景初始化，之后由玩家单独选择编辑目标。
        void editPlan(int id){
            if(id==0&&pad.layouts.group(scene).full()){
                Toast.makeText(ctx,get("layout_limit"),Toast.LENGTH_SHORT).show();return;
            }
            dialog.dismiss();LayoutEditor.editLive(pad,id,scene);
        }
        void copyPlan(int id){
            try{
                TouchLayouts data=pad.layouts.reread();
                if(!data.ready())throw new java.io.IOException();
                TouchLayouts.Plan copy=data.copyAndSave(scene,id,get("layout_default"));
                if(copy==null){Toast.makeText(ctx,get("layout_limit"),Toast.LENGTH_SHORT).show();return;}
                pad.applyLayouts(data);
                page(3);
                scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
                Toast.makeText(ctx,get("layout_copied")+" · "+LayoutPage.name(data.group(scene),copy.id),Toast.LENGTH_SHORT).show();
            }catch(java.io.IOException e){Toast.makeText(ctx,get("layout_error"),Toast.LENGTH_LONG).show();}
        }
        void usePlan(int id){
            try{
                TouchLayouts data=pad.layouts.reread();
                if(!data.ready()||!data.group(scene).plans.containsKey(id))throw new java.io.IOException();
                data.group(scene).select(id);data.save();pad.applyLayouts(data);
                dialog.dismiss();
            }catch(java.io.IOException e){Toast.makeText(ctx,get("layout_error"),Toast.LENGTH_LONG).show();}
        }
        void plans(){
            LinearLayout scenes=new LinearLayout(ctx);scenes.setBackground(shape(colors.CARD,22));
            for(boolean game:new boolean[]{true,false})scenes.addView(action(sceneTitle(game),()->{scene=game;page(3);},scene==game),
                new LinearLayout.LayoutParams(0,dp(44),1));
            item(scenes);
            TouchLayouts.Group group=pad.layouts.group(scene);
            note(sceneTitle(scene)+"  ·  "+get("live_apply"));
            if(hidden)note(get("live_hidden"));
            TextView add=action("＋ "+get("layout_create"),()->editPlan(0),true);
            if(group.full())add.setAlpha(.55f);
            item(add);
            for(int id:group.plans.keySet()){
                boolean active=group.active==id;
                LinearLayout row=new LinearLayout(ctx);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(14),dp(4),dp(4),dp(4));
                row.setBackground(id==TouchLayouts.DEFAULT?BoatColors.defaultLayout(colors.CARD,colors.ACC,dp(18),dp(1))
                    :shape(active?colors.TINT:colors.CARD,18));
                String name=LayoutPage.name(group,id);
                TextView label=text(name,15,colors.FG);label.setMaxLines(2);
                label.setEllipsize(android.text.TextUtils.TruncateAt.END);
                LinearLayout info=column();
                info.addView(label,-1,-2);
                String note=LayoutPage.description(group,id);
                TextView summary=text(note,12,colors.MUTED);
                summary.setPadding(0,dp(3),0,0);summary.setMaxLines(2);
                summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
                info.addView(summary,-1,-2);
                if(!group.plans.get(id).description.isEmpty())info.setOnClickListener(v->
                    org.mcpel.launcher.h2so4.app.BoatDialogs.builder(ctx).setTitle(name).setMessage(note)
                        .setPositiveButton(get("msg_done"),null).show());
                row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
                int width=Math.min(dp(68),Math.max(dp(48),(pad.getWidth()-dp(190))/3));
                TextView copy=action(get("layout_copy"),()->copyPlan(id),false);
                copy.setContentDescription(get("layout_copy")+" · "+name);
                if(group.full())copy.setAlpha(.55f);
                copy.setPadding(dp(4),0,dp(4),0);row.addView(copy,width,dp(42));
                TextView edit=action(get(id==TouchLayouts.DEFAULT?"layout_locked":"live_edit"),()->editPlan(id),false);
                if(id==TouchLayouts.DEFAULT){edit.setEnabled(false);edit.setTextColor(colors.MUTED);}
                edit.setPadding(dp(4),0,dp(4),0);row.addView(edit,width,dp(42));
                TextView use=action(get(active?"layout_active":"layout_apply"),()->usePlan(id),active);
                use.setPadding(dp(5),0,dp(5),0);
                use.setEnabled(!active);row.addView(use,width+dp(8),dp(42));
                item(row);
            }
        }
        void range(String title,String key,int min,int max,int initial,String unit,java.util.function.IntConsumer apply){
            TextView value=text(get(title)+" · "+initial+unit,14,colors.FG);
            value.setPadding(dp(12),dp(8),0,0);body.addView(value);
            SeekBar bar=new SeekBar(ctx);bar.setMax(max-min);bar.setProgress(initial-min);
            bar.setContentDescription(get(title));
            bar.setThumbTintList(ColorStateList.valueOf(colors.ACC));bar.setProgressTintList(ColorStateList.valueOf(colors.ACC));
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar s,int n,boolean user){
                    value.setText(get(title)+" · "+(min+n)+unit);apply.accept(min+n);
                    storage(key).edit().putInt(key,min+n).apply();
                }
                public void onStartTrackingTouch(SeekBar s){}
                public void onStopTrackingTouch(SeekBar s){}
            });
            item(bar);
        }
        void page(int index){page(index,0);}
        void page(int index,int offset){
            page=index;body.removeAllViews();footer.removeAllViews();
            String[] names={"touch_title","touch_movement","touch_actions","live_layout","guard_title","pointer_title","pointer_style","editor_options","gyro_title","input_lens"};
            title.setText(get(names[page]));
            units.setVisibility(page==6&&pad.art.selected!=null?View.VISIBLE:View.GONE);
            if(page==0){
                toggle(get("layout_hide"),"hideKeys",hidden,true);
                link("edit",names[3],sceneTitle(pad.playing)+" · "+LayoutPage.name(pad.layouts.group(pad.playing),pad.plan().id),3);
                commandLink();
                link("tune",names[7],get("editor_summary"),7);
                link("game",names[1],get(grid?"touch_grid":"touch_stick")+" · "+get("touch_double"),1);
                link("cursor",names[5],get(trackpad?"pointer_pad":"pointer_direct")+" · "+(!trackpad&&hidePointer?get("pointer_hidden"):pointerSizeText()),5);
                link("lens",names[9],magnify?get("lens_zoom")+" · "+lensZoom+"%":get("guard_off"),9);
                link("crosshair",names[2],get("touch_gestures")+" · "+get("touch_slot"),2);
                link("shield",names[4],get(pad.gameLeft()?"guard_right":"guard_left")+" · "+(guard?guardWidth+"%":get("guard_off")),4);
                link("gyro",names[8],get("gyro_sens")+" · "+sensitivity+"%",8);
                // 三个独立的透明度在首页并排管理，沿用原有的选项名和透明度上限。
                slider("handle_transparency",HANDLE_TRANSPARENCY,0,MAX_HANDLE_TRANSPARENCY,handleTransparency,0,n->handleTransparency=n);
                slider("menu_fade","menuFade",0,80,menuFade,0,n->{menuFade=n;panelAlpha(dialog.getWindow(),true);});
                slider("sheet_fade","sheetFade",0,80,sheetFade,0,n->sheetFade=n);
                note(get("full_hint"));
            }else if(page==1){
                LinearLayout modes=new LinearLayout(ctx);modes.setBackground(shape(colors.CARD,23));
                if(pad.layouts.game.current().keys.visible(LayoutKeys.MOVE)){
                    for(boolean option:new boolean[]{true,false})
                        modes.addView(action(get(option?"touch_grid":"touch_stick"),()->changeMovement(option),
                            grid==option),new LinearLayout.LayoutParams(0,dp(42),1));
                    item(modes);
                    if(grid)toggle(get("touch_swap"),"swap",swap,true);
                    else range("stick_dead","deadZone",0,90,deadZone,"%",n->deadZone=n);
                }else note(get("move_absent"));
                note(get("touch_move_help"));
            }else if(page==2){
                toggle(get("touch_gestures"),"gestures",gestures,true);
                note(get("touch_gesture_help")+"\n"+get("touch_unavailable"));
                toggle(get("touch_slots"),"showSlots",showSlots,true);
                note(get(pad.slotsUsable()?"touch_wheel_hint":"touch_slots_small"));
            }else if(page==9){
                toggle(get("input_lens"),"inputLens",magnify,true);
                range("lens_zoom","lensZoom",LensBounds.MIN_ZOOM,LensBounds.MAX_ZOOM,lensZoom,"%",n->pad.keyboard.lens.setZoom(n));
                toggle(get("lens_overlap"),"lensOverlap",lensOverlap,true);
                note(get("lens_overlap_hint"));
                toggle(get("lens_translucent"),"lensTranslucent",lensTranslucent,true);
                note(get("input_lens_hint"));
            }else if(page==7){
                toggle(get("snap_edge"),"snapEdge",snapEdge,true);
                toggle(get("snap_keys"),"snapKey",snapKey,true);
                range("snap_gap","snapGap",0,48,snapGap," dp",n->snapGap=n);
            }else if(page==8){
                boolean ok=pad.gyroscope!=null&&pad.gyroscope.available();
                toggle(get("gyro_title"),"gyro",ok&&gyro,ok);
                if(!ok)note(get("gyro_absent"));
                else{
                    toggle(get("gyro_x"),"gyroX",reverseX,true);
                    toggle(get("gyro_y"),"gyroY",reverseY,true);
                    range("gyro_sens","gyroSens",GYRO_MIN,GYRO_MAX,sensitivity,"%",n->sensitivity=n);
                }
            }else if(page==3){
                plans();
            }else if(page==6){
                appearance();
            }else if(page==5){
                pointerPage();
            }else if(page==4){
                toggle(get("guard_enable"),"guard",guard,true);
                TextView width=text(get(pad.gameLeft()?"guard_right":"guard_left")+" · "+guardWidth+"%",14,colors.FG);
                width.setPadding(dp(12),dp(8),0,0);body.addView(width);
                SeekBar slider=new SeekBar(ctx);slider.setMax(40);slider.setProgress(guardWidth-10);slider.setEnabled(guard);
                slider.setThumbTintList(ColorStateList.valueOf(colors.ACC));
                slider.setProgressTintList(ColorStateList.valueOf(colors.ACC));
                slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                    public void onProgressChanged(SeekBar s,int n,boolean fromUser){
                        guardWidth=n+10;
                        width.setText(get(pad.gameLeft()?"guard_right":"guard_left")+" · "+guardWidth+"%");
                    }
                    public void onStartTrackingTouch(SeekBar s){}
                    public void onStopTrackingTouch(SeekBar s){prefs.edit().putInt("guardWidth",guardWidth).apply();}
                });item(slider);
                if(!grid){
                    toggle(get("guard_follow"),"followStick",followStick,guard);
                    toggle(get("stick_direct"),"directStick",directStick,guard&&followStick);
                    toggle(get("stick_track"),"trackStick",trackStick,guard&&followStick);
                    note(get("stick_detail"));
                }
                note(get(grid?"guard_grid_note":"guard_stick_note"));
            }
            View back=page!=0?action(get("msg_back"),this::back,false):forceButton((Menu)ctx,dialog::dismiss);
            footer.addView(back,new LinearLayout.LayoutParams(0,dp(42),1));
            footer.addView(new Space(ctx),new LinearLayout.LayoutParams(0,1,.8f));
            footer.addView(action(get("msg_done"),dialog::dismiss,true),new LinearLayout.LayoutParams(0,dp(42),1));
            scroll.post(()->scroll.scrollTo(0,offset));
        }
    }
}
