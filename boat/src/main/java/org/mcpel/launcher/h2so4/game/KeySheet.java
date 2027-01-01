package org.mcpel.launcher.h2so4.game;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;
import org.mcpel.launcher.h2so4.app.BoatColors;
import org.mcpel.launcher.h2so4.app.DialogScroll;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** Only user-defined controls may change their physical input, caption and trigger. */
final class KeySheet {
    private final android.app.Activity host;
    private final TouchPad pad;
    private final BoatColors colors;
    private final Dialog dialog;
    private final LinearLayout root;
    private final float density;
    private final List<Runnable> resetters=new ArrayList<>();
    private final List<TextView> swatches=new ArrayList<>();
    private int size,opacity,round,rgb;
    private EditText xInput,yInput;
    private String startX,startY;
    private float edge;
    private EditText nameInput;
    private List<Integer> bindings;
    private CustomKey.Mode trigger;
    private Switch camera;
    private final List<TextView> modes=new ArrayList<>();
    private int dp(int d){return Math.round(d*density);}
    private final int[] palette={LayoutKeys.INK,0x000000,0xffffff,0x8c9caf,0x7061de,0x246ce0,
        0x008b99,0x008550,0xe4ae21,0xf28026,0xe14342,0xd44988};
    private KeySheet(android.app.Activity host,TouchPad pad){
        this.host=host;this.pad=pad;colors=new BoatColors(host);
        density=host.getResources().getDisplayMetrics().density;
        dialog=new Dialog(host);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        root=box(false);root.setBackground(shape(colors.BG,26));root.setPadding(dp(16),dp(8),dp(16),dp(8));
        dialog.setContentView(root);
        Window w=dialog.getWindow();w.setBackgroundDrawable(new ColorDrawable(0));w.setDimAmount(.35f);
        w.getDecorView().setSystemUiVisibility(5894);
    }
    private LinearLayout box(boolean row){
        LinearLayout l=new LinearLayout(host);l.setOrientation(row?0:1);
        if(row)l.setGravity(Gravity.CENTER_VERTICAL);return l;
    }
    private GradientDrawable shape(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private TextView text(String label,int sp,int color){
        TextView v=new TextView(host);v.setText(label);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);
        v.setMaxLines(1);v.setHorizontallyScrolling(false);v.setTypeface(Typeface.create("sans-serif-medium",0));
        v.setAutoSizeTextTypeUniformWithConfiguration(6,sp,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        return v;
    }
    private TextView action(String label,int color,int bg,Runnable task){
        TextView v=text(label,14,color);v.setGravity(Gravity.CENTER);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x23000000),shape(bg,22),shape(-1,22)));
        v.setOnClickListener(view->task.run());return v;
    }
    private void fill(LinearLayout row,View v,int height){
        row.addView(v,new LinearLayout.LayoutParams(0,dp(height),1));
    }
    private LinearLayout header(String title){
        LinearLayout heading=box(true);root.addView(heading,-1,dp(44));
        fill(heading,text(title,18,colors.FG),44);
        return heading;
    }
    private LinearLayout scroll(){
        LinearLayout body=box(false);
        ScrollView scroll=DialogScroll.wrap(body);
        root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));return body;
    }
    private void show(int w,int h){
        dialog.show();dialog.getWindow().setLayout(Math.min(dp(w),pad.getWidth()-dp(32)),Math.min(dp(h),pad.getHeight()-dp(20)));
    }
    private String name(String action){
        if(action.startsWith("hotbar."))return get("touch_slot")+" "+pad.caption(action);
        return pad.settings.labels.getOrDefault(action,pad.caption(action));
    }
    static void choose(android.app.Activity host,TouchPad pad,Runnable create,Consumer<String> select){
        KeySheet s=new KeySheet(host,pad);
        LinearLayout head=s.header(get("layout_add"));
        head.addView(s.action(get("key_custom"),s.colors.ON_ACC,s.colors.ACC,()->{
            s.dialog.dismiss();create.run();
        }),s.dp(124),s.dp(40));
        head.addView(s.action(get("msg_cancel"),s.colors.ACC,0,s.dialog::dismiss),s.dp(76),s.dp(40));
        LinearLayout list=s.scroll(),row=null;
        int count=0;
        List<String> entries=LayoutKeys.palette(pad.playing);
        int move=entries.indexOf(LayoutKeys.MOVE);
        if(move>=0){entries.set(move,LayoutKeys.GRID);entries.add(move+1,LayoutKeys.STICK);}
        for(String id:entries){
            if(count++%4==0){row=s.box(true);list.addView(row,-1,s.dp(52));}
            boolean grid=LayoutKeys.GRID.equals(id),movement=grid||LayoutKeys.STICK.equals(id);
            String label=movement?get(grid?"touch_grid":"touch_stick"):s.name(id);
            TextView v=s.action(label,s.colors.FG,s.colors.CARD,()->{s.dialog.dismiss();select.accept(id);});
            if(movement&&pad.hasMove&&grid==pad.settings.grid){
                v.setText("✓ "+label);v.setAlpha(.58f);
                v.setOnClickListener(view->Toast.makeText(host,get("move_exists"),Toast.LENGTH_SHORT).show());
            }else if(movement&&pad.hasMove){
                v.setText(get("move_replace")+" "+label);
            }
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,s.dp(44),1);
            lp.setMargins(s.dp(3),0,s.dp(3),0);row.addView(v,lp);
        }
        while(count++%4!=0)s.fill(row,new Space(host),44);
        s.show(460,62+52*((count-1)/4));
    }
    private void slider(LinearLayout body,String label,int min,int max,int initial,int reset,java.util.function.IntConsumer change){
        LinearLayout row=box(true);body.addView(row,-1,dp(44));
        row.addView(text(label,14,colors.FG),dp(88),dp(44));
        SeekBar slider=new SeekBar(host);slider.setMax(max-min);slider.setProgress(initial-min);
        slider.setProgressTintList(ColorStateList.valueOf(colors.ACC));slider.setThumbTintList(ColorStateList.valueOf(colors.ACC));
        slider.setContentDescription(label);fill(row,slider,44);
        TextView value=text(initial+"%",13,colors.MUTED);value.setGravity(Gravity.CENTER);row.addView(value,dp(50),dp(44));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int n,boolean user){
                value.setText((min+n)+"%");change.accept(min+n);
            }
        });
        resetters.add(()->slider.setProgress(reset-min));
    }
    private void updateColors(){
        for(int i=0;i<palette.length;i++){
            int color=palette[i];
            TextView v=swatches.get(i);
            GradientDrawable bg=shape(0xff000000|color,30);
            bg.setStroke(dp(rgb==color?2:1),rgb==color?colors.ACC:0x40787878);
            v.setBackground(bg);v.setText(rgb==color?"✓":"");
            v.setSelected(rgb==color);
        }
    }
    private void colors(LinearLayout body,Runnable preview){
        LinearLayout row=box(true);body.addView(row,-1,dp(46));
        row.addView(text(get("key_color"),14,colors.FG),dp(57),dp(44));
        HorizontalScrollView scroll=new HorizontalScrollView(host);fill(row,scroll,46);
        LinearLayout choices=box(true);scroll.addView(choices,-2,-1);
        for(int color:palette){
            TextView v=text("",16,color==0xffffff||color==0xe4ae21?Color.BLACK:Color.WHITE);
            v.setGravity(Gravity.CENTER);v.setContentDescription(String.format(Locale.ROOT,"#%06X",color));
            v.setOnClickListener(view->{rgb=color;updateColors();preview.run();});
            swatches.add(v);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(32),dp(32));
            lp.setMargins(dp(2),0,dp(2),0);choices.addView(v,lp);
        }
        updateColors();
    }
    private EditText coordinate(LinearLayout row,String axis,boolean last){
        TextView title=text(axis,14,colors.FG);title.setGravity(Gravity.CENTER);
        row.addView(title,dp(28),dp(42));
        EditText value=new EditText(host);
        value.setContentDescription(axis+" (%)");
        value.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        value.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,٫"));
        value.setRawInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        value.setSingleLine();value.setSelectAllOnFocus(true);
        value.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|
            android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN|
            (last?android.view.inputmethod.EditorInfo.IME_ACTION_DONE:android.view.inputmethod.EditorInfo.IME_ACTION_NEXT));
        value.setTextColor(colors.FG);value.setTextSize(15);value.setGravity(Gravity.CENTER);
        value.setBackground(shape(colors.CARD,13));value.setPadding(dp(4),0,dp(4),0);
        fill(row,value,40);
        TextView unit=text("%",14,colors.MUTED);unit.setGravity(Gravity.CENTER);
        row.addView(unit,dp(27),dp(42));
        return value;
    }
    private void syncPosition(String id,boolean reset){
        float x=pad.moveX,y=pad.moveY;edge=pad.moveEdge;
        for(ControlLayout.Button b:pad.buttons)if(id.equals(b.id)){x=b.x;y=b.y;edge=b.edge;break;}
        String sx=TouchLayouts.Plan.percent(x,pad.width),sy=TouchLayouts.Plan.percent(y,600);
        if(reset||startX.contentEquals(xInput.getText()))xInput.setText(sx);
        if(reset||startY.contentEquals(yInput.getText()))yInput.setText(sy);
        startX=sx;startY=sy;
    }
    private float validate(EditText value,float dimension){
        float n=TouchLayouts.Plan.parsePercent(value.getText().toString());
        float min=100*edge/dimension;
        if(n>=min-.00051f&&n<=100-min+.00051f)return n;
        value.requestFocus();value.selectAll();
        String range=TouchLayouts.Plan.percent(edge,dimension)+"–"+TouchLayouts.Plan.percent(dimension-edge,dimension)+"%";
        Toast.makeText(host,get("key_coord_error")+" "+range,Toast.LENGTH_SHORT).show();
        return Float.NaN;
    }
    private boolean commitPosition(String id){
        if(startX.contentEquals(xInput.getText())&&startY.contentEquals(yInput.getText()))return true;
        float x=validate(xInput,pad.width);if(Float.isNaN(x))return false;
        float y=validate(yInput,600);if(Float.isNaN(y))return false;
        pad.editing.center(id,x,y,pad.left());return true;
    }
    static void edit(android.app.Activity host,TouchPad pad,String id,String action,Runnable refresh,Consumer<Dialog> delete){
        new KeySheet(host,pad).properties(id,action,refresh,delete,false);
    }
    static void create(android.app.Activity host,TouchPad pad,String id,Runnable refresh){
        new KeySheet(host,pad).properties(id,id,refresh,null,true);
    }
    private void mode(CustomKey.Mode choice){
        trigger=choice;
        for(int i=0;i<modes.size();i++){
            boolean active=i==choice.ordinal();TextView v=modes.get(i);
            v.setTextColor(active?colors.ON_ACC:colors.ACC);
            v.setBackground(shape(active?colors.ACC:colors.CARD,20));v.setSelected(active);
        }
    }
    private void customFields(LinearLayout body,CustomKey custom){
        bindings=custom.codes;
        LinearLayout names=box(true);body.addView(names,-1,dp(48));
        names.addView(text(get("key_name"),14,colors.FG),dp(88),-1);
        nameInput=new EditText(host);nameInput.setSingleLine();nameInput.setSelectAllOnFocus(true);
        nameInput.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|
                android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI|android.view.inputmethod.EditorInfo.IME_FLAG_NO_FULLSCREEN);
        nameInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        nameInput.setTextColor(colors.FG);nameInput.setBackground(shape(colors.CARD,13));
        nameInput.setTextSize(15);nameInput.setPadding(dp(12),0,dp(12),0);
        nameInput.setFilters(new android.text.InputFilter[]{(src,start,end,dest,a,b)->{
            if(start==end)return null;
            String value=dest.subSequence(0,a).toString()+src.subSequence(start,end)+dest.subSequence(b,dest.length());
            if(value.equals(TouchControls.shortLabel(value)))return null;
            return dest.subSequence(a,b);
        }});
        nameInput.setText(custom.name);fill(names,nameInput,40);
        TextView count=text(get("key_length"),12,colors.MUTED);count.setGravity(Gravity.CENTER);
        names.addView(count,dp(80),-1);
        LinearLayout codes=box(true);body.addView(codes,-1,dp(48));
        codes.addView(text(get("key_codes"),14,colors.FG),dp(88),-1);
        TextView choice=text(KeyPicker.summary(bindings),14,colors.ACC);
        choice.setGravity(Gravity.CENTER);choice.setPadding(dp(8),0,dp(8),0);choice.setBackground(shape(colors.TINT,16));
        choice.setOnClickListener(v->{
            ((android.view.inputmethod.InputMethodManager)host.getSystemService(android.content.Context.INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(v.getWindowToken(),0);
            new KeyPicker(host,pad,bindings,newCodes->{bindings=newCodes;choice.setText(KeyPicker.summary(bindings));});
        });
        fill(codes,choice,40);
        LinearLayout row=box(true);body.addView(row,-1,dp(50));
        row.addView(text(get("key_trigger"),14,colors.FG),dp(88),-1);
        String[] titles={"key_hold","key_tap","key_double"};
        for(CustomKey.Mode option:CustomKey.Mode.values()){
            TextView chip=action(get(titles[option.ordinal()]),colors.ACC,colors.CARD,()->mode(option));
            modes.add(chip);fill(row,chip,40);
        }
        mode(custom.mode);
        TextView hint=text(get("key_conflict"),13,colors.MUTED);body.addView(hint,-1,dp(30));
    }
    private void properties(String id,String action,Runnable refresh,Consumer<Dialog> delete,boolean fresh){
        LayoutKeys.Style old=pad.keys().get(id,action),base=LayoutKeys.defaults(action);
        CustomKey custom=pad.keys().custom.get(id);
        float[] savedPosition=pad.editing.position(id);
        size=old.size;opacity=old.opacity;round=old.round;rgb=old.rgb;
        boolean movement=LayoutKeys.MOVE.equals(id)&&pad.settings.grid;
        LinearLayout top=header(custom==null?name(action):get("key_custom"));
        top.addView(action(get("key_reset_position"),colors.ACC,0,()->{
            // 自定义键重置到屏幕中心。默认键清除手动坐标后恢复自动排布，包括背包和丢弃键。
            if(custom!=null)pad.editing.center(id,50,50,pad.left());
            else pad.editing.position(id,null);
            pad.layoutButtons();syncPosition(id,true);pad.invalidate();
        }),dp(105),dp(38));
        top.addView(action(get("key_reset"),colors.ACC,colors.TINT,()->{
            for(Runnable r:resetters)r.run();
            rgb=base.rgb;if(!movement)updateColors();
            pad.keys().style(id,movement?new LayoutKeys.Style(100,old.opacity,old.round,old.rgb):null);
            if(camera!=null)camera.setChecked(TouchControls.follows(action));
            if(custom!=null)mode(CustomKey.Mode.HOLD);
            pad.layoutButtons();syncPosition(id,false);pad.invalidate();
        }),dp(112),dp(38));
        boolean[] accepted={false};
        Runnable preview=()->{
            pad.keys().style(id,new LayoutKeys.Style(size,opacity,round,rgb));
            pad.layoutButtons();syncPosition(id,false);pad.invalidate();
        };
        LinearLayout body=scroll();
        top.setFocusableInTouchMode(true);top.requestFocus();
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if(custom!=null)customFields(body,custom);
        if(pad.keys().canFollow(id,action)){
            camera=new Switch(host);camera.setText(get("touch_follow_page"));
            camera.setTextSize(14);camera.setTextColor(colors.FG);camera.setChecked(pad.keys().follow(id,action));
            int[][] states={{android.R.attr.state_checked},{}};
            camera.setThumbTintList(new ColorStateList(states,new int[]{colors.ON_ACC,colors.MUTED}));
            camera.setTrackTintList(new ColorStateList(states,new int[]{colors.ACC,colors.TINT}));
            camera.setPadding(0,0,dp(6),0);
            body.addView(camera,-1,dp(46));
        }
        LinearLayout position=box(true);body.addView(position,-1,dp(46));
        position.addView(text(get("key_center"),14,colors.FG),dp(88),dp(42));
        xInput=coordinate(position,"X",false);yInput=coordinate(position,"Y",true);
        if("inventory".equals(id)||"drop".equals(id)){
            TextView hint=text(get("hotbar_pin_hint"),13,colors.MUTED);
            hint.setMaxLines(2);body.addView(hint,-1,dp(40));
        }
        syncPosition(id,true);
        slider(body,get("key_size"),40,200,size,100,x->{size=x;preview.run();});
        if(!movement){
            slider(body,get("key_transparency"),0,100,100-opacity,0,x->{opacity=100-x;preview.run();});
            slider(body,get("key_round"),0,100,round,base.round,x->{round=x;preview.run();});
            colors(body,preview);
        }else body.addView(text(get("key_whole"),12,colors.MUTED),-1,dp(32));
        LinearLayout footer=box(true);root.addView(footer,-1,dp(48));
        if(!fresh)footer.addView(action(get("delete14"),colors.ERROR,0,()->delete.accept(dialog)),dp(88),dp(42));
        fill(footer,new Space(host),42);
        footer.addView(action(get("msg_cancel"),colors.ACC,0,dialog::dismiss),dp(94),dp(42));
        footer.addView(action(get("msg_done"),colors.ON_ACC,colors.ACC,()->{
            String label=custom==null?null:nameInput.getText().toString().trim();
            if(custom!=null&&!CustomKey.valid(label)){nameInput.setError(get("key_name_error"));nameInput.requestFocus();return;}
            if(!commitPosition(id))return;
            if(custom!=null)pad.keys().custom.put(id,new CustomKey(label,bindings,trigger));
            if(camera!=null)pad.keys().follow(id,action,camera.isChecked());
            accepted[0]=true;refresh.run();dialog.dismiss();
        }),dp(94),dp(42));
        dialog.setOnDismissListener(d->{
            if(!accepted[0]&&pad.keys().visible(id)&&(!id.startsWith("+")||pad.keys().added.containsKey(id))){
                if(fresh)pad.editing.remove(id);
                else{
                    pad.editing.position(id,savedPosition);
                    pad.keys().style(id,old==base?null:old);
                }
                pad.layoutButtons();pad.invalidate();
            }
        });
        show(536,movement?238:custom!=null?510:camera==null?340:390);
    }
}
