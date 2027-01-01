package org.mcpel.launcher.h2so4.game;

import android.graphics.*;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;
import java.util.*;
import org.mcpel.launcher.h2so4.app.BoatColors;
import static org.mcpel.launcher.h2so4.app.Language.get;
import static org.mcpel.launcher.h2so4.game.Keyboard104.*;

/** Non-focusable overlay. TouchPad owns all pointers, including simultaneous game gestures. */
final class FullKeyboard {
    private final TouchPad pad;
    private final BoatColors colors;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final Frame frame=new Frame();
    private final Map<Integer,Integer> fingers=new HashMap<>();
    // Shared across instances. Frame geometry lives only in this game session.
    private static final String TRANSPARENCY="fullKeyboardTransparency";
    private final SharedPreferences prefs;
    private int drag=-1,slider=-1,transparency;
    private boolean propertiesOpen;
    private float startX,startY;
    private boolean requested,focused;
    private Toast hint;
    FullKeyboard(TouchPad pad){
        this.pad=pad;colors=new BoatColors(pad.getContext());
        prefs=pad.getContext().getSharedPreferences("game-touch",Context.MODE_PRIVATE);
        int saved=prefs.getInt(TRANSPARENCY,0);
        transparency=clampTransparency(saved);
        if(saved!=transparency)prefs.edit().putInt(TRANSPARENCY,transparency).apply();
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
    }
    void fit(float width){frame.fit(width,600);}
    // 保留玩家打开全键盘的意愿。文本框聚焦期间暂时让位给系统输入法，失焦后再按原状态显示。
    boolean visible(){return requested&&!focused;}
    void focus(boolean value){
        if(focused==value)return;
        focused=value;
        if(value)release();
        pad.invalidate();
    }
    void toggle(){
        if(focused||pad.keyboard.textFocused()){useIme();return;}
        requested=!requested;
        if(!requested){propertiesOpen=false;release();}
        pad.invalidate();
    }
    private void useIme(){
        if(hint!=null)hint.cancel();
        hint=Toast.makeText(pad.getContext(),get("full_use_ime"),Toast.LENGTH_SHORT);
        hint.show();pad.keyboard.reopen();
    }
    private void finishSlider(){
        if(slider==-1)return;
        slider=-1;
        prefs.edit().putInt(TRANSPARENCY,transparency).apply();
    }
    void release(){
        finishSlider();
        for(int key:fingers.values())if(key>=0)pad.keyState(key,false);
        fingers.clear();drag=-1;
        pad.invalidate();
    }
    boolean down(int id,float x,float y){
        if(!visible()||frame.unit<=0)return false;
        float u=(x-frame.x)/frame.unit,v=(y-frame.y)/frame.unit;
        boolean corner=(u<.59f||u>W-.59f)&&(v<.94f||v>H-1.02f);
        float extra=corner?.28f:0;
        if(u< -extra||v< -extra||u>W+extra||v>H+extra)return false;
        // Close the polling gap when a game field gains focus between two frames.
        if(pad.keyboard.textFocused()){useIme();return true;}
        if(drag>=0||slider>=0)return true;
        if(properties(u,v)){propertiesOpen=!propertiesOpen;pad.invalidate();return true;}
        if(propertiesOpen&&!corner&&v<Y){
            if(u>=SLIDER_FROM-.42f&&u<=SLIDER_TO+.42f){
                slider=id;transparency=transparency(u);pad.invalidate();return true;
            }
            if(u>=19&&u<22.3f){
                transparency=0;prefs.edit().putInt(TRANSPARENCY,0).apply();pad.invalidate();return true;
            }
        }
        if(!corner&&v<Y&&u>W-1.8f){toggle();return true;}
        if(corner||v<Y){
            if(fingers.isEmpty()){
                drag=id;startX=x;startY=y;
                frame.begin(corner?(u<W/2?-1:1):0,v<H/2?-1:1);
            }
            return true;
        }
        int code=hit(u,v);
        if(code>=0){
            fingers.put(id,code);pad.keyState(code,true);pad.invalidate();
        }
        return true;
    }
    void move(int id,float x,float y){
        if(id==slider){transparency=transparency((x-frame.x)/frame.unit);pad.invalidate();return;}
        if(id!=drag)return;
        frame.drag(x-startX,y-startY);pad.invalidate();
    }
    void up(int id){
        if(id==slider)finishSlider();
        if(id==drag)drag=-1;
        Integer code=fingers.remove(id);
        if(code!=null){pad.keyState(code,false);pad.invalidate();}
    }
    private void box(Canvas c,float x,float y,float w,float h,float radius,int color){
        paint.setColor(color);c.drawRoundRect(x,y,x+w,y+h,radius,radius,paint);
    }
    private void label(Canvas c,String s,float x,float y,float w,float size,int color){
        paint.setColor(color);paint.setTextSize(size);
        float width=paint.measureText(s);
        if(width>w)paint.setTextSize(size*w/width);
        c.drawText(s,x,y-(paint.ascent()+paint.descent())/2,paint);
    }
    void draw(Canvas c){
        if(!visible()||frame.unit<=0)return;
        float t=frame.unit;
        c.save();c.translate(frame.x,frame.y);
        // Fade the composited keyboard once so key backgrounds cannot stack opacity.
        if(transparency>0)c.saveLayerAlpha(0,0,W*t,(H+.1f)*t,Math.round(255*(100-transparency)/100f));
        box(c,0,.09f*t,W*t,H*t,.47f*t,0x49000000);
        box(c,0,0,W*t,H*t,.47f*t,colors.BG);
        paint.setTextAlign(Paint.Align.CENTER);
        for(Key key:KEYS)drawKey(c,key,t);
        if(transparency>0)c.restore();
        // Keep adjustment controls legible at high transparency.
        if(propertiesOpen||transparency>45)box(c,0,0,W*t,Y*t,.43f*t,colors.BG);
        if(propertiesOpen){
            label(c,get("key_transparency")+" "+transparency+"%",2.35f*t,.52f*t,3.1f*t,.37f*t,colors.ACC);
            float thumb=SLIDER_FROM+(SLIDER_TO-SLIDER_FROM)*transparency/MAX_TRANSPARENCY;
            box(c,SLIDER_FROM*t,.46f*t,(SLIDER_TO-SLIDER_FROM)*t,.12f*t,.06f*t,colors.TINT);
            box(c,SLIDER_FROM*t,.46f*t,(thumb-SLIDER_FROM)*t,.12f*t,.06f*t,colors.ACC);
            c.drawCircle(thumb*t,.52f*t,.21f*t,paint);
            label(c,get("full_shared"),16.4f*t,.52f*t,4.7f*t,.35f*t,colors.MUTED);
            box(c,19.15f*t,.13f*t,2.93f*t,.78f*t,.39f*t,colors.TINT);
            label(c,get("tool_reset"),20.615f*t,.52f*t,2.48f*t,.36f*t,colors.ACC);
        }else label(c,get("full_title"),3.35f*t,.53f*t,4.9f*t,.38f*t,colors.ACC);
        box(c,(W/2-1.5f)*t,.45f*t,3*t,.13f*t,.07f*t,colors.MUTED);
        label(c,"×",(W-1.18f)*t,.51f*t,.68f*t,.7f*t,colors.ACC);
        box(c,(X+19.045f)*t,(Y+.045f)*t,3.91f*t,.91f*t,.45f*t,propertiesOpen?colors.ACC:colors.TINT);
        label(c,get(propertiesOpen?"msg_done":"full_properties"),(X+21)*t,(Y+.5f)*t,3.45f*t,.39f*t,
            propertiesOpen?colors.ON_ACC:colors.ACC);
        for(int i=0;i<4;i++){
            c.save();
            if(i%2!=0){c.translate(W*t,0);c.scale(-1,1);}
            if(i>=2){c.translate(0,H*t);c.scale(1,-1);}
            box(c,.22f*t,.22f*t,.53f*t,.095f*t,.05f*t,colors.ACC);
            box(c,.22f*t,.22f*t,.095f*t,.53f*t,.05f*t,colors.ACC);
            c.restore();
        }
        c.restore();
    }
    private void drawKey(Canvas c,Key key,float t){
            boolean pressed=fingers.containsValue(key.code);
            boolean accent=key.code==256||key.code==257||key.code==335||key.code>=340||key.code>=262&&key.code<=265;
            box(c,(key.x+.045f)*t,(key.y+.045f)*t,(key.w-.09f)*t,(key.h-.09f)*t,.19f*t,
                pressed?colors.ACC:accent?colors.TINT:colors.CARD);
            label(c,key.label,(key.x+key.w/2)*t,(key.y+key.h/2)*t,(key.w-.2f)*t,
                (key.label.length()==1?.45f:.35f)*t,pressed?colors.ON_ACC:colors.FG);
    }
}
