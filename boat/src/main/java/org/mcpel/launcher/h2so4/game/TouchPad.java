package org.mcpel.launcher.h2so4.game;

import org.mcpel.launcher.h2so4.app.Language;

import android.content.Context;
import android.graphics.*;
import android.util.Log;
import android.view.*;
import java.util.*;
import static org.lwjgl.glfw.CallbackBridge.*;

public final class TouchPad extends View {
    // All coordinates below are in a canvas with height 600, independent of screen density.
    static final int STICK=-1,LOOK=-2,CLICK=-3;
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Map<Integer,Finger> touches=new HashMap<>();
    final Set<Integer> held=new HashSet<>();
    boolean playing;
    float width,scale,dx,dy,mouseX,mouseY;
    int menuSeq;
    final Runnable finishJump=()->press(32,false);
    static final class Finger {
        int role;
        float x,y;
        boolean up,down;
        final long began=android.os.SystemClock.uptimeMillis();
        Finger(int role,float x,float y){this.role=role;this.x=x;this.y=y;}
    }
    static final class Button {
        int key;
        String label;
        float x,y,r;
        Button(int key,String label,float x,float y,float r){
            this.key=key;this.label=label;this.x=x;this.y=y;this.r=r;
        }
        float center(float w){return x<0?w+x:x;}
    }
    final Button[] buttons={
        new Button(256,"Ⅱ",55,50,32),new Button(292,"F3",219,50,29),new Button(69,Language.get("msg_inventory"),137,50,32),
        new Button(341,Language.get("msg_sprint"),131,256,35),new Button(340,Language.get("msg_sneak"),273,494,36),
        new Button(0,Language.get("msg_attack"),-210,394,48),new Button(1,Language.get("msg_use"),-95,319,43),
        new Button(32,Language.get("msg_jump"),-99,467,55)
    };
    final int inputWidth,inputHeight;
    TouchPad(Context c,int w,int h){
        super(c);inputWidth=w;inputHeight=h;
        paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        paint.setTextAlign(Paint.Align.CENTER);
    }
    protected void onSizeChanged(int w,int h,int ow,int oh){
        scale=h/600f;width=w/scale;
        Log.i("BoatGame","Touch viewport "+w+"x"+h);
    }
    void setGrab(boolean grab){
        if(playing==grab)return;
        releaseAll();
        playing=grab;
        mouseX=inputWidth/2f;mouseY=inputHeight/2f;
        if(grab)nativeSendCursorPos(mouseX,mouseY);
        Log.i("BoatGame","Mouse grabbed "+grab);
        invalidate();
    }
    void ring(Canvas c,float x,float y,float r,boolean active){
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active?0xbc187363:0x830e1922);
        c.drawCircle(x,y,r,paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(active?2.3f:1.3f);
        paint.setColor(active?0xffafffea:0xafffffff);
        c.drawCircle(x,y,r,paint);
        paint.setStyle(Paint.Style.FILL);
    }
    protected void onDraw(Canvas c){
        if(!playing)return;
        c.save();c.scale(scale,scale);
        ring(c,138,425,104,false);
        paint.setColor(0xafffffff);paint.setStrokeWidth(4);paint.setStrokeCap(Paint.Cap.ROUND);
        for(int i=0;i<4;i++){
            c.drawLine(129,348,138,339,paint);c.drawLine(138,339,147,348,paint);
            c.rotate(90,138,425);
        }
        ring(c,138+dx,425+dy,40,dx!=0||dy!=0);
        for(Button b:buttons){
            float x=b.center(width);
            ring(c,x,b.y,b.r,held.contains(b.key));
            paint.setColor(Color.WHITE);paint.setTextSize(b.r>40?23:19);
            c.drawText(b.label,x,b.y-(paint.ascent()+paint.descent())/2,paint);
        }
        c.restore();
    }
    int androidKey(int key){
        if(key>=65&&key<=90)return KeyEvent.KEYCODE_A+key-65;
        if(key>=48&&key<=57)return KeyEvent.KEYCODE_0+key-48;
        switch(key){
            case 32:return KeyEvent.KEYCODE_SPACE;
            case 256:return KeyEvent.KEYCODE_ESCAPE;
            case 292:return KeyEvent.KEYCODE_F3;
            case 340:return KeyEvent.KEYCODE_SHIFT_LEFT;
            case 341:return KeyEvent.KEYCODE_CTRL_LEFT;
            default:return KeyEvent.KEYCODE_UNKNOWN;
        }
    }
    void press(int key,boolean down){
        if(!(down?held.add(key):held.remove(key)))return;
        boolean sdl=com.tungsten.fcl.game.sdl.SdlBridge.enabled;
        if(key<2)nativeSendMouseButton(key,down?1:0,0);
        if(key<2 && sdl){
            // SDL compares the current button mask with the previous event, including on release.
            int mask=(held.contains(0)?MotionEvent.BUTTON_PRIMARY:0)|(held.contains(1)?MotionEvent.BUTTON_SECONDARY:0);
            org.libsdl.app.SDLActivity.onNativeMouse(mask,
                    down?MotionEvent.ACTION_DOWN:MotionEvent.ACTION_UP,playing?inputWidth/2f:mouseX,playing?inputHeight/2f:mouseY,false);
        }
        if(key>=2){
            nativeSendKey(key,0,down?1:0,(held.contains(340)?1:0)|(held.contains(341)?2:0));
            int code=androidKey(key);
            if(sdl&&code!=KeyEvent.KEYCODE_UNKNOWN){
                if(down)org.libsdl.app.SDLActivity.onNativeKeyDown(code);
                else org.libsdl.app.SDLActivity.onNativeKeyUp(code);
            }
        }
        invalidate();
    }
    void pulse(int key){
        press(key,true);
        postDelayed(()->press(key,false),70);
    }
    void escape(){pulse(256);}
    void releaseAll(){
        removeCallbacks(finishJump);
        menuSeq++;
        for(int key:new ArrayList<>(held))press(key,false);
        touches.clear();
        dx=dy=0;invalidate();
    }
    void stick(float x,float y){
        float a=x-138,b=y-425;
        float radius=(float)Math.hypot(a,b);
        float k=60/Math.max(60,radius);
        dx=a*k;dy=b*k;
        float threshold=Math.max(16,radius*.38f);
        press(87,b < -threshold);press(83,b > threshold);
        press(65,a < -threshold);press(68,a > threshold);
        invalidate();
    }
    int hit(float x,float y){
        if(!playing)return CLICK;
        for(Button b:buttons)if(Math.hypot(x-b.center(width),y-b.y)<b.r+8)return b.key;
        if(Math.hypot(x-138,y-425)<130)return STICK;
        if(y>=551&&Math.abs(x-width/2)<187)
            return 49+Math.min(8,(int)((x-width/2+187)*9/374));
        return LOOK;
    }
    void menuPos(float x,float y){
        mouseX=x*inputWidth/width;mouseY=y*inputHeight/600f;
        if(com.tungsten.fcl.game.sdl.SdlBridge.enabled)
            org.libsdl.app.SDLActivity.onNativeMouse(0,MotionEvent.ACTION_MOVE,mouseX,mouseY,false);
        else nativeSendCursorPos(mouseX,mouseY);
    }
    void down(int id,float x,float y){
        int role=hit(x,y);
        for(Finger other:touches.values())if(other.role==role)return;
        Finger f=new Finger(role,x,y);
        touches.put(id,f);
        if(role==STICK)stick(x,y);
        else if(role==CLICK){
            // GLFW pumps cursor updates separately from buttons. Let hover settle first.
            int seq=++menuSeq;
            press(0,false);
            menuPos(x,y);
            postDelayed(()->{
                if(seq!=menuSeq||playing)return;
                press(0,true);f.down=true;
                if(f.up)postDelayed(()->{if(seq==menuSeq)press(0,false);},60);
            },65);
        }else if(role>=0){
            if(role==32)removeCallbacks(finishJump);
            press(role,true);
        }
    }
    void move(Finger f,float x,float y){
        if(f.role==STICK)stick(x,y);
        else if(f.role==LOOK){
            float rx=(x-f.x)*1.75f,ry=(y-f.y)*1.75f;
            mouseX+=rx;mouseY+=ry;
            if(com.tungsten.fcl.game.sdl.SdlBridge.enabled)
                org.libsdl.app.SDLActivity.onNativeMouse(0,MotionEvent.ACTION_MOVE,rx,ry,true);
            nativeSendCursorPos(mouseX,mouseY);
        }else if(f.role==CLICK)menuPos(x,y);
        f.x=x;f.y=y;
    }
    void up(int id){
        Finger f=touches.remove(id);
        if(f==null)return;
        if(f.role==STICK)stick(138,425);
        else if(f.role==CLICK){f.up=true;if(f.down)press(0,false);}
        else if(f.role==32){
            // Even a very short tap should span at least one 50 ms game tick.
            long remaining=f.began+95-android.os.SystemClock.uptimeMillis();
            if(remaining>0)postDelayed(finishJump,remaining);
            else press(32,false);
        }else if(f.role>=0)press(f.role,false);
    }
    public boolean onTouchEvent(MotionEvent e){
        int i=e.getActionIndex();
        if(scale<=0)return false;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: case MotionEvent.ACTION_POINTER_DOWN:
                down(e.getPointerId(i),e.getX(i)/scale,e.getY(i)/scale);break;
            case MotionEvent.ACTION_MOVE:
                for(int n=0;n<e.getPointerCount();n++){
                    Finger f=touches.get(e.getPointerId(n));
                    if(f!=null)move(f,e.getX(n)/scale,e.getY(n)/scale);
                }break;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_POINTER_UP:up(e.getPointerId(i));break;
            case MotionEvent.ACTION_CANCEL:releaseAll();break;
        }
        return true;
    }
}
