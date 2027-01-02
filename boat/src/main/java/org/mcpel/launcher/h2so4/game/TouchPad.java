package org.mcpel.launcher.h2so4.game;

import android.content.Context;
import org.mcpel.launcher.h2so4.game.ControlLayout.Button;
import android.graphics.*;
import android.os.SystemClock;
import android.util.Log;
import android.view.*;
import android.widget.Toast;
import java.io.*;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.util.*;
import com.tungsten.fcl.game.sdl.SdlBridge;
import org.libsdl.app.SDLActivity;
import static org.lwjgl.glfw.CallbackBridge.*;
import static org.mcpel.launcher.h2so4.app.Language.get;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

public class TouchPad extends View {
    private android.widget.TextView mouseLabel;
    private boolean coordinatesPending;
    void mouseLabel(android.widget.TextView label){mouseLabel=label;coordinatesChanged();}
    private void coordinatesChanged(){
        if(mouseLabel==null||coordinatesPending)return;
        coordinatesPending=true;
        postOnAnimation(()->{
            coordinatesPending=false;
            mouseLabel.setText(pointer.coordinates(playing,inputWidth,inputHeight));
        });
    }
    TouchLayouts layouts;
    final TouchLayouts.Plan editing;
    float moveX,moveY,handleX,handleY;
    TouchLayouts.Plan plan(){return editing!=null?editing:layouts.group(playing).current();}
    void applyLayouts(TouchLayouts saved){
        if(!saved.key.equals(layouts.key)||!saved.ready())throw new IllegalArgumentException("Invalid layout");
        releaseAll();layouts=saved;layoutButtons();refreshChannel();invalidate();
    }
    boolean hidden(){return editing==null&&settings.hidden;}
    LayoutKeys keys(){return plan().keys;}
    float moveScale=1,moveEdge;
    boolean hasMove,floating;
    final FloatingStick stick=new FloatingStick();
    Boolean previewLeft;
    boolean left(){return previewLeft!=null?previewLeft:keys().hand.left(hotbar.leftHand);}
    float mirror(float x){return TouchLayouts.Plan.flip(x,width,left());}
    float cx(){return floating?stick.x*moveScale:moveX;}
    float cy(){return floating?stick.y*moveScale:moveY;}
    boolean gameLeft(){return layouts.game.current().keys.hand.left(hotbar.leftHand);}
    boolean guarded(float x){return settings.guard&&hasMove&&protectedX(x,width,left(),settings.guardWidth);}
    boolean inMove(float x,float y){
        return hasMove&&(settings.grid?cell(x,y)>=0:Math.hypot((x-moveX)/moveScale,(y-moveY)/moveScale)<130);
    }
    static final String MOVE="move",LOOK="look",CLICK="click",SETTINGS="settings";
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final Map<Integer,Finger> touches=new HashMap<>();
    final Map<Integer,Integer> held=new HashMap<>();
    final CustomKey.State customState=new CustomKey.State(this::customInput,this::later,()->this.playing);
    ControlLayout geometry;
    List<Button> buttons=Collections.emptyList();
    private final Map<String,KeyCaption> buttonLabels=new HashMap<>();
    final int inputWidth,inputHeight;
    final File options;
    final TouchSettings settings;
    final DoubleTap sneakTaps=new DoubleTap(),forwardTaps=new DoubleTap();
    final EntityTap entityTap=new EntityTap();
    final Finger latch=new Finger("sneak",0,0);
    final Finger sprintLatch=new Finger("sprint",0,0);
    boolean sneaking,sprinting,offhand;
    Boolean lastUsable;
    Toast sizeHint;
    int status,screenTick=-1;
    long screenTime;
    android.os.FileObserver watcher;
    Hotbar hotbar=new Hotbar();
    Map<String,Integer> bindings=DEFAULTS;
    boolean playing;
    float width,scale,dx,dy;
    final Cursor cursor;
    final MenuPointer pointer=new MenuPointer();
    final CursorArt art;
    int epoch;
    Finger pendingClick;
    GameKeyboard keyboard;
    final GyroLook gyroscope;
    final FullKeyboard full;
    volatile MappedByteBuffer channel;
    int heartbeat=-1,guiTick=-1;
    long lastSignal;
    final Runnable monitor=new Runnable(){
        public void run(){
            if(channel==null||!isAttachedToWindow())return;
            int stateTick=channel.get(9)&255;
            if(screenTick!=stateTick){
                screenTick=stateTick;screenTime=SystemClock.uptimeMillis();status=channel.get(8)&255;
                boolean item=(status&2)!=0;
                if(item!=offhand){offhand=item;layoutButtons();invalidate();}
            }
            int seq=channel.get(3)&255;
            if(seq!=guiTick){
                guiTick=seq;
                // 游戏实际采用的 GUI 缩放可能与 options.txt 不同，尤其是自动缩放。收到新值后同步刷新绘制和点击范围。
                float live=channel.getFloat(4);
                if(live>=1&&live<=64&&live!=hotbar.applied){
                    hotbar.layout(inputWidth,inputHeight,live);
                    layoutButtons();scheduleHint();invalidate();
                }
            }
            int tick=channel.get(2)&255;
            if(tick!=heartbeat){heartbeat=tick;lastSignal=SystemClock.uptimeMillis();}
            keyboard.observe(channel,!playing&&SystemClock.uptimeMillis()-screenTime<700);
            postDelayed(this,playing?120:60);
        }
    };
    boolean titleScreen(){
        return !playing&&(status&1)!=0&&SystemClock.uptimeMillis()-screenTime<500;
    }
    boolean commandsVisible(){
        return editing==null&&channel!=null&&CommandBook.visible(status,SystemClock.uptimeMillis()-screenTime,
            playing,cursor.grabbed,keyboard!=null&&keyboard.liveField()!=0);
    }
    final Runnable hint=()->{
        if(!playing||hidden()||getWidth()==0)return;
        boolean usable=slotsUsable();
        if(lastUsable==null?!usable:lastUsable!=usable){
            if(sizeHint!=null)sizeHint.cancel();
            sizeHint=Toast.makeText(getContext(),get(usable?"touch_size_ok":"touch_size_small"),Toast.LENGTH_SHORT);
            sizeHint.show();
        }
        lastUsable=usable;
    };
    void scheduleHint(){removeCallbacks(hint);postDelayed(hint,280);}

    static final class Finger {
        final String role;
        String buttonId;
        final float startX,startY;
        final long began=SystemClock.uptimeMillis();
        final Set<String> actions=new HashSet<>();
        float x,y;
        boolean up,drag,holding,pendingDrag,sent;
        long pressedAt;
        MenuPointer.Gesture mouse;
        int target;
        final Motion motion=new Motion();
        boolean sneakTap;
        float offsetX,offsetY;
        Finger(String role,float x,float y){buttonId=this.role=role;startX=this.x=x;startY=this.y=y;}
    }
    final Paint letters=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    String caption(String action){
        CustomKey user=keys().custom.get(action);
        if(user!=null)return user.name;
        if("inventory".equals(action))return get("touch_bag");
        if("sprint".equals(action))return get("touch_run");
        if(action.equals("lmb"))return "Pri";
        if(action.equals("rmb"))return "Sec";
        if(MOVE.equals(action))return get(settings.grid?"touch_grid":"touch_stick");
        return settings.labels.get(action);
    }
    Button buttonAt(float x,float y){
        Button best=null;float distance=Float.MAX_VALUE;
        for(int i=buttons.size()-1;i>=0;i--){
            Button b=buttons.get(i);
            if(!b.contains(x,y))continue;
            float d=(x-b.x)*(x-b.x)+(y-b.y)*(y-b.y);
            if(d<distance){best=b;distance=d;}
        }
        return best;
    }
    TouchPad(Context c,int w,int h,File options,boolean queued,TouchLayouts layouts,TouchLayouts.Plan editing,boolean playing){
        super(c);inputWidth=w;inputHeight=h;this.options=options;
        this.layouts=layouts;this.editing=editing;this.playing=playing;
        settings=new TouchSettings(c,layouts.key);
        gyroscope=editing==null?new GyroLook(this):null;
        customState.extra=this::extra;
        full=editing==null?new FullKeyboard(this):null;
        art=editing==null?new CursorArt(this):null;
        cursor=new Cursor(w,h,queued);
        letters.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        letters.setTextSize(LABEL_EM);letters.setColor(Color.WHITE);
        layoutButtons();
    }
    boolean connect(File file){
        try(RandomAccessFile out=new RandomAccessFile(file,"rw")){
            out.setLength(40);out.write(new byte[40]);
            channel=out.getChannel().map(FileChannel.MapMode.READ_WRITE,0,40);
            post(this::refreshChannel);return true;
        }catch(IOException|RuntimeException e){Log.w("BoatGame","Touch target unavailable",e);return false;}
    }
    void refreshChannel(){
        removeCallbacks(monitor);
        if(channel==null)return;
        guiTick=channel.get(3)&255;
        channel.put(0,(byte)(playing?(settings.gestures?3:2):4));
        heartbeat=channel.get(2)&255;lastSignal=0;monitor.run();
    }
    int target(){
        // 游戏暂停或版本不支持识别时，过期的准星结果不能用于下一次攻击或交互。
        if(channel==null||lastSignal==0||SystemClock.uptimeMillis()-lastSignal>550)return UNKNOWN;
        return channel.get(1);
    }
    String centerAction(){return settings.swap?"jump":"sneak";}
    boolean slotsUsable(){
        return hotbar.usable(getWidth(),getHeight(),getResources().getDisplayMetrics().density);
    }
    void layoutButtons(){
        if(buttonLabels.size()>200)buttonLabels.clear();
        TouchLayouts.Plan movement=playing?plan():layouts.game.current();
        settings.grid=layouts.game.grid(movement,settings.fallbackGrid);
        if(width<=0){geometry=null;buttons=Collections.emptyList();return;}
        geometry=new ControlLayout(plan(),layouts.handle,width,hotbar,playing,left(),settings.grid,
            settings.swap,settings.showSlots&&slotsUsable(),offhand);
        hasMove=geometry.hasMove;moveScale=geometry.moveScale;moveEdge=geometry.moveEdge;
        moveX=geometry.moveX;moveY=geometry.moveY;handleX=geometry.handleX;handleY=geometry.handleY;
        buttons=geometry.buttons;
        for(Button b:buttons)if(!square(b.action)){
            String text=caption(b.action);
            if(text==null)text="";
            boolean custom=keys().custom.containsKey(b.id);
            KeyCaption cached=buttonLabels.get(b.id);
            if(cached==null||!cached.matches(text,b.w,b.h,b.base,b.style,custom))
                buttonLabels.put(b.id,new KeyCaption(letters,text,b.w,b.h,b.base,b.style,custom));
        }
        updateGestureZones();
    }
    protected void onSizeChanged(int w,int h,int ow,int oh){
        releaseAll();
        // 触控层按手机视图高度统一换算成 600 个逻辑单位。绘制和命中检测共用这个比例，游戏分辨率只影响游戏坐标换算。
        scale=h/600f;width=scale>0?ControlLayout.width(w,h):0;
        if(full!=null)full.fit(width);
        pointer.resize(width);
        coordinatesChanged();
        layoutButtons();
        if(playing&&editing==null)scheduleHint();
    }
    // Edge exclusions follow the same positions as visible controls.
    void updateGestureZones(){
        if(android.os.Build.VERSION.SDK_INT<29||scale<=0)return;
        ArrayList<Rect> zones=new ArrayList<>();
        if(handleX<75||handleX>width-75)zones.add(zone(handleX,handleY,33));
        if(hidden()){setSystemGestureExclusionRects(zones);return;}
        if(hasMove)zones.add(new Rect(Math.round((moveX-moveEdge)*scale),Math.round((moveY-moveEdge)*scale),
            Math.round((moveX+moveEdge)*scale),Math.round((moveY+moveEdge)*scale)));
        for(Button b:buttons)if(b.x-b.w<70||b.x+b.w>width-70)zones.add(new Rect(
            Math.round((b.x-b.w)*scale),Math.round((b.y-b.h)*scale),Math.round((b.x+b.w)*scale),Math.round((b.y+b.h)*scale)));
        setSystemGestureExclusionRects(zones);
    }
    Rect zone(float x,float y,float radius){
        return new Rect(Math.round((x-radius)*scale),Math.round((y-radius)*scale),
            Math.round((x+radius)*scale),Math.round((y+radius)*scale));
    }
    final Runnable reload=this::readOptions;
    protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(editing!=null){readOptions();return;}
        watcher=new android.os.FileObserver(options.getParent(),android.os.FileObserver.CLOSE_WRITE|android.os.FileObserver.MOVED_TO){
            public void onEvent(int event,String path){
                if(options.getName().equals(path)){removeCallbacks(reload);postDelayed(reload,100);}
            }
        };
        watcher.startWatching();readOptions();refreshChannel();
    }
    protected void onDetachedFromWindow(){
        if(gyroscope!=null)gyroscope.enable(false);
        if(watcher!=null)watcher.stopWatching();
        removeCallbacks(reload);removeCallbacks(monitor);removeCallbacks(hint);
        releaseAll();super.onDetachedFromWindow();
    }
    void readOptions(){
        Hotbar next=new Hotbar();
        Map<String,Integer> current;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(options),StandardCharsets.UTF_8))){
            current=TouchControls.read(in,next);
        }catch(FileNotFoundException e){current=DEFAULTS;}
        catch(IOException e){Log.w("BoatGame","Cannot read input bindings",e);return;}
        // 先用旧映射释放按住的键，然后再切换到新映射，避免游戏改键后旧键一直处于按下状态。
        if(!bindings.equals(current)||next.leftHand!=hotbar.leftHand||next.toggleCrouch!=hotbar.toggleCrouch||next.toggleSprint!=hotbar.toggleSprint)releaseAll();
        bindings=current;hotbar=next;hotbar.layout(inputWidth,inputHeight);
        layoutButtons();if(editing==null)scheduleHint();invalidate();
    }
    void setGrab(boolean grab){
        if(playing==grab)return;
        // 鼠标被游戏捕获时进入角色操作模式。切换时清除上一场景的按压和指针状态，防止菜单点击变成视角移动。
        releaseAll();playing=grab;status=0;screenTime=0;updateGyro();
        readOptions();
        cursor.sync();
        if(grab)keyboard.reset();else pointer.center();
        coordinatesChanged();
        layoutButtons();refreshChannel();invalidate();
    }
    void color(boolean active){
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active?0xbc187363:0x830e1922);
    }
    void outline(boolean active){
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(active?2.3f:1.3f);
        paint.setColor(active?0xffafffea:0xafffffff);
    }
    void ring(Canvas c,float x,float y,float r,boolean active){
        color(active);c.drawCircle(x,y,r,paint);
        outline(active);c.drawCircle(x,y,r,paint);
    }
    boolean active(String action){
        if(customState.active(action))return true;
        if(action.equals("sneak")&&sneaking)return true;
        if(action.equals("sprint")&&sprinting)return true;
        for(Finger f:touches.values())if(f.actions.contains(action))return true;
        return false;
    }
    void keyCap(Canvas c,float x,float y,float r,boolean on){
        float corner=r*.34f;
        color(on);c.drawRoundRect(x-r,y-r,x+r,y+r,corner,corner,paint);
        outline(on);c.drawRoundRect(x-r,y-r,x+r,y+r,corner,corner,paint);
    }
    // Draw the symbols as geometry so Android emoji fonts cannot change their shape.
    final Path triangle=new Path();
    void direction(Canvas c,int cell,float x,float y){
        int dx=cell%3-1,dy=cell/3-1;
        float r=13;
        triangle.rewind();
        if(dx!=0&&dy!=0){
            triangle.moveTo(x+dx*r,y+dy*r);
            triangle.lineTo(x-dx*r,y+dy*r);triangle.lineTo(x+dx*r,y-dy*r);
        }else{
            triangle.moveTo(x+dx*r,y+dy*r);
            triangle.lineTo(x-dx*r*.78f+dy*r,y-dy*r*.78f+dx*r);
            triangle.lineTo(x-dx*r*.78f-dy*r,y-dy*r*.78f-dx*r);
        }
        triangle.close();paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);
        c.drawPath(triangle,paint);
    }
    void actionSymbol(Canvas c,String action,float x,float y,float radius){
        float r=radius*.34f;
        paint.setColor(Color.WHITE);paint.setStrokeWidth(Math.max(3,r*.21f));
        paint.setStyle(action.equals("jump")?Paint.Style.FILL:Paint.Style.STROKE);
        if(action.equals("attack")){
            c.drawLine(x-r,y-r,x+r,y+r,paint);
            c.drawLine(x-r,y+r,x+r,y-r,paint);
        }else if(action.equals("use"))c.drawCircle(x,y,r,paint);
        else c.drawRect(x-r,y-r,x+r,y+r,paint);
    }
    void drawGrid(Canvas c){
        int pressed=-1;
        for(Finger f:touches.values())if(f.role.equals(MOVE)){pressed=cell(f.x,f.y);break;}
        for(int i=0;i<9;i++){
            if(!gridVisible(i,pressed))continue;
            float x=(i%3-1)*STEP,y=(i/3-1)*STEP;
            keyCap(c,x,y,KEY_RADIUS,pressed==i||i==4&&!settings.swap&&sneaking);
            if(i==4)actionSymbol(c,centerAction(),x,y,KEY_RADIUS);else direction(c,i,x,y);
        }
    }
    void drawButton(Canvas c,Button b){
        float x=b.x,y=b.y,r=b.r,corner=r*b.style.round/100f;
        boolean on=active(b.action);
        int alpha=b.style.opacity;
        if(editing!=null)alpha=Math.max(24,alpha);
        if(alpha==0)return;
        if(alpha<100)c.saveLayerAlpha(x-b.w-4,y-b.h-4,x+b.w+4,y+b.h+4,Math.round(alpha*2.55f));
        color(on);
        if(!on)paint.setColor(0x83000000|b.style.rgb);
        c.drawRoundRect(x-b.w,y-b.h,x+b.w,y+b.h,corner,corner,paint);
        outline(on);c.drawRoundRect(x-b.w,y-b.h,x+b.w,y+b.h,corner,corner,paint);
        if(square(b.action))actionSymbol(c,b.action,x,y,r);
        else buttonLabels.get(b.id).draw(c,letters,x,y);
        if(alpha<100)c.restore();
    }
    protected void onDraw(Canvas c){
        c.save();c.scale(scale,scale);
        if(!hidden()){
            if(hasMove){
                c.save();c.translate(cx(),cy());c.scale(moveScale,moveScale);
                if(settings.grid)drawGrid(c);
                else{
                    LayoutKeys.Style style=keys().get(MOVE,MOVE);
                    int alpha=editing==null?style.opacity:Math.max(24,style.opacity);
                    if(alpha<100)c.saveLayerAlpha(-110,-110,110,110,Math.round(alpha*2.55f));
                    float corner=104*style.round/100f;
                    color(false);paint.setColor(0x83000000|style.rgb);
                    c.drawRoundRect(-104,-104,104,104,corner,corner,paint);
                    outline(false);c.drawRoundRect(-104,-104,104,104,corner,corner,paint);
                    for(int i=0;i<4;i++){direction(c,1,0,-75);c.rotate(90);}
                    ring(c,dx,dy,40,dx!=0||dy!=0);
                    if(alpha<100)c.restore();
                }
                c.restore();
            }
            for(Button b:buttons)drawButton(c,b);
        }
        float progress=-1;
        for(Finger f:touches.values())if(SETTINGS.equals(f.role)&&!f.drag){
            progress=f.holding?1:Math.min(1,(SystemClock.uptimeMillis()-f.began)/(float)Math.max(1,ViewConfiguration.getLongPressTimeout()));
            if(progress<1)postInvalidateOnAnimation();
            break;
        }
        settings.drawHandle(c,handleX,handleY,progress);
        if(editing==null&&MenuPointer.visible(playing,cursor.grabbed,settings.trackpad,settings.hidePointer))
            art.draw(c,pointer,settings.pointerSize);
        if(full!=null)full.draw(c);
        c.restore();
    }
    static int androidKey(int key){
        if(key>=65&&key<=90)return KeyEvent.KEYCODE_A+key-65;
        if(key>=48&&key<=57)return KeyEvent.KEYCODE_0+key-48;
        if(key>=290&&key<=301)return KeyEvent.KEYCODE_F1+key-290;
        if(key>=320&&key<=329)return KeyEvent.KEYCODE_NUMPAD_0+key-320;
        switch(key){
            case 32:return KeyEvent.KEYCODE_SPACE;
            case 39:return KeyEvent.KEYCODE_APOSTROPHE;
            case 44:return KeyEvent.KEYCODE_COMMA;
            case 45:return KeyEvent.KEYCODE_MINUS;
            case 46:return KeyEvent.KEYCODE_PERIOD;
            case 47:return KeyEvent.KEYCODE_SLASH;
            case 59:return KeyEvent.KEYCODE_SEMICOLON;
            case 61:return KeyEvent.KEYCODE_EQUALS;
            case 91:return KeyEvent.KEYCODE_LEFT_BRACKET;
            case 92:return KeyEvent.KEYCODE_BACKSLASH;
            case 93:return KeyEvent.KEYCODE_RIGHT_BRACKET;
            case 96:return KeyEvent.KEYCODE_GRAVE;
            case 256:return KeyEvent.KEYCODE_ESCAPE;
            case 257:return KeyEvent.KEYCODE_ENTER;
            case 258:return KeyEvent.KEYCODE_TAB;
            case 259:return KeyEvent.KEYCODE_DEL;
            case 260:return KeyEvent.KEYCODE_INSERT;
            case 261:return KeyEvent.KEYCODE_FORWARD_DEL;
            case 262:return KeyEvent.KEYCODE_DPAD_RIGHT;
            case 263:return KeyEvent.KEYCODE_DPAD_LEFT;
            case 264:return KeyEvent.KEYCODE_DPAD_DOWN;
            case 265:return KeyEvent.KEYCODE_DPAD_UP;
            case 266:return KeyEvent.KEYCODE_PAGE_UP;
            case 267:return KeyEvent.KEYCODE_PAGE_DOWN;
            case 268:return KeyEvent.KEYCODE_MOVE_HOME;
            case 269:return KeyEvent.KEYCODE_MOVE_END;
            case 280:return KeyEvent.KEYCODE_CAPS_LOCK;
            case 281:return KeyEvent.KEYCODE_SCROLL_LOCK;
            case 282:return KeyEvent.KEYCODE_NUM_LOCK;
            case 283:return KeyEvent.KEYCODE_SYSRQ;
            case 284:return KeyEvent.KEYCODE_BREAK;
            case 330:return KeyEvent.KEYCODE_NUMPAD_DOT;
            case 331:return KeyEvent.KEYCODE_NUMPAD_DIVIDE;
            case 332:return KeyEvent.KEYCODE_NUMPAD_MULTIPLY;
            case 333:return KeyEvent.KEYCODE_NUMPAD_SUBTRACT;
            case 334:return KeyEvent.KEYCODE_NUMPAD_ADD;
            case 335:return KeyEvent.KEYCODE_NUMPAD_ENTER;
            case 336:return KeyEvent.KEYCODE_NUMPAD_EQUALS;
            case 340:return KeyEvent.KEYCODE_SHIFT_LEFT;
            case 341:return KeyEvent.KEYCODE_CTRL_LEFT;
            case 342:return KeyEvent.KEYCODE_ALT_LEFT;
            case 343:return KeyEvent.KEYCODE_META_LEFT;
            case 344:return KeyEvent.KEYCODE_SHIFT_RIGHT;
            case 345:return KeyEvent.KEYCODE_CTRL_RIGHT;
            case 346:return KeyEvent.KEYCODE_ALT_RIGHT;
            case 347:return KeyEvent.KEYCODE_META_RIGHT;
            case 348:return KeyEvent.KEYCODE_MENU;
            default:return KeyEvent.KEYCODE_UNKNOWN;
        }
    }
    int mouseMask(){
        int mask=0;
        for(int i=0;i<5;i++)if(held.containsKey(i))mask|=1<<i;
        return mask;
    }
    void send(int key,boolean down){
        if(key==256&&down&&!playing&&channel!=null){
            channel.put(38,channel.get(37));channel.put(39,(byte)(channel.get(39)+1));
        }
        int mods=0;
        for(int i=0;i<4;i++)if(held.containsKey(340+i)||held.containsKey(344+i))mods|=1<<i;
        if(key<8){
            nativeSendMouseButton(key,down?1:0,mods);
            if(SdlBridge.enabled&&key<5){
                boolean relative=cursor.grabbed;
                SDLActivity.onNativeMouse(mouseMask(),down?MotionEvent.ACTION_DOWN:MotionEvent.ACTION_UP,
                    relative?0:cursor.x,relative?0:cursor.y,relative);
            }
        }else{
            nativeSendKey(key,0,down?1:0,mods);
            int code=androidKey(key);
            if(SdlBridge.enabled&&code!=KeyEvent.KEYCODE_UNKNOWN){
                if(down)SDLActivity.onNativeKeyDown(code);else SDLActivity.onNativeKeyUp(code);
            }
        }
    }
    // A shared binding (or simultaneous menu tap and LMB) stays down until its last owner lets go.
    void press(Finger f,String action,boolean down){
        if(!(down?f.actions.add(action):f.actions.remove(action)))return;
        invalidate();
        keyState(bindings.getOrDefault(action,-1),down);
    }
    void keyState(int key,boolean down){
        if(key<0||(!down&&!held.containsKey(key)))return;
        // 多个手指或组合键可能共用同一个键码。只有第一个按下和最后一个松开需要通知游戏。
        int count=held.getOrDefault(key,0)+(down?1:-1);
        if(count<=0)held.remove(key);else held.put(key,count);
        if(count==(down?1:0))send(key,down);
    }
    void later(long ms,Runnable work){
        int seq=epoch;
        postDelayed(()->{if(seq==epoch)work.run();},ms);
    }
    void pulse(String action){
        Finger f=new Finger(action,0,0);
        press(f,action,true);later(75,()->press(f,action,false));
    }
    void escape(){pulse("esc");}
    void releaseAll(){
        // 递增序号让旧的延时任务失效，防止切换界面后补发长按、滚轮或松键事件。
        epoch++;pendingClick=null;entityTap.clear();
        customState.release();
        if(full!=null)full.release();
        sneakTaps.clear();forwardTaps.clear();latch.actions.clear();sneaking=false;
        sprintLatch.actions.clear();sprinting=false;
        for(int key:new ArrayList<>(held.keySet())){held.remove(key);send(key,false);}
        touches.clear();floating=false;dx=dy=0;invalidate();
    }
    int cell(float x,float y){
        return gridCell((x-moveX)/moveScale,(y-moveY)/moveScale);
    }
    void movement(Finger f,float x,float y){
        // 方向与死区一律在等比缩放后的摇杆自身坐标中计算。
        if(floating&&settings.trackStick)stick.follow(x/moveScale,y/moveScale,60);
        float a=(x-cx())/moveScale,b=(y-cy())/moveScale;
        if(!settings.grid){
            float k=60/Math.max(60,(float)Math.hypot(a,b));
            dx=a*k;dy=b*k;
        }
        boolean center=settings.grid&&cell(x,y)==4;
        int mask=f.motion.update(directions(a,b,settings.grid,settings.deadZone*.6f),center,settings.swap);
        // A double-tap belongs to this finger. The explicit sprint toggle is independent.
        if(f.motion.cancelledSprint)press(f,"sprint",false);
        for(int i=0;i<4;i++)press(f,DIRECTIONS[i],(mask&(1<<i))!=0);
        if(settings.grid&&settings.swap)press(f,"jump",center);
        if(!center)f.sneakTap=false;
        invalidate();
    }
    String hit(float x,float y){
        if(Math.max(Math.abs(x-handleX),Math.abs(y-handleY))<33)return SETTINGS;
        if(hidden())return playing?LOOK:CLICK;
        Button b=buttonAt(x,y);
        if(b!=null)return b.action;
        if(!playing)return CLICK;
        if(inMove(x,y))return MOVE;
        int slot=hotbar.slot(x/width,y/600f);
        // A tap on a tiny item must not become a look gesture, attack or placement.
        if(slot>=0){
            String id=SLOTS[slot];
            return slotsUsable()&&keys().visible(id)&&!plan().moved(id)?id:null;
        }
        if(guarded(x))return !settings.grid&&settings.followStick?MOVE:null;
        return LOOK;
    }
    private void sendPosition(){
        sendPosition(pointer.x/width,pointer.gameY()/600f);
    }
    private void sendPosition(float u,float v){
        if(playing||!cursor.menu(u*inputWidth,v*inputHeight))return;
        coordinatesChanged();
        if(SdlBridge.enabled)SDLActivity.onNativeMouse(mouseMask(),MotionEvent.ACTION_MOVE,cursor.x,cursor.y,false);
        else nativeSendCursorPos(cursor.x,cursor.y);
    }
    // 放大镜映射的是游戏画面原坐标，不经过触控板相对位移，也不能再叠加输入法造成的上移。
    void lensClick(float u,float v,int field){
        if(playing||cursor.grabbed||keyboard.liveField()!=field||held.containsKey(0)||held.containsKey(1))return;
        if(pendingClick!=null)endMouse(pendingClick);
        pointer.move(u*width,v*600-pointer.lift(),false);
        sendPosition(u,v);invalidate();
        Finger f=new Finger(CLICK,pointer.x,pointer.y);
        f.up=true;pendingClick=f;f.mouse=MenuPointer.lensTap(f.x,f.y);
        later(65,()->{
            if(f!=pendingClick)return;
            if(keyboard.liveField()==field)menuPress(f);else endMouse(f);
        });
    }
    void menuViewport(float lift,float covered){
        if(scale<=0)return;
        pointer.viewport(lift/scale,covered/scale);coordinatesChanged();invalidate();
    }
    private void intentionalClick(){
        // Trackpad hover must not count as a deliberate tap in the world picker.
        if(channel!=null)channel.put(36,(byte)(channel.get(36)+1));
        keyboard.tap(cursor.x/inputWidth,cursor.y/inputHeight);
    }
    private void endMouse(Finger f){
        press(f,"lmb",false);press(f,"rmb",false);
        if(pendingClick==f)pendingClick=null;
    }
    private void menuPress(Finger f){
        if(pendingClick!=f||cursor.grabbed||playing||f.sent)return;
        MenuPointer.Action action=f.mouse.current();
        if(action==MenuPointer.Action.RIGHT&&held.containsKey(0)){f.mouse.external();return;}
        if(action!=MenuPointer.Action.LEFT&&action!=MenuPointer.Action.RIGHT)return;
        f.sent=true;
        if(action==MenuPointer.Action.LEFT)intentionalClick();
        press(f,action==MenuPointer.Action.LEFT?"lmb":"rmb",true);
        f.pressedAt=SystemClock.uptimeMillis();
        if(f.up&&!f.pendingDrag)later(55,()->{if(pendingClick==f)endMouse(f);});
    }
    private void startMouse(Finger f){
        if(pendingClick!=null){
            // Finish a fast previous tap before changing its target.
            menuPress(pendingClick);endMouse(pendingClick);
        }
        pendingClick=f;
        f.mouse=new MenuPointer.Gesture(settings.trackpad,held.containsKey(0)||held.containsKey(1),f.x,f.y);
        if(!settings.trackpad)pointer.move(f.x,f.y,false);
        sendPosition();invalidate();
        later(MenuPointer.LONG_MS,()->{
            if(f.up||pendingClick!=f||cursor.grabbed)return;
            if(f.mouse.decide(MenuPointer.LONG_MS,false,held.containsKey(0))==MenuPointer.Action.RIGHT){
                menuPress(f);performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            }
        });
    }
    private void moveMouse(Finger f,float x,float y){
        if(pendingClick!=f||cursor.grabbed)return;
        MenuPointer.Action before=f.mouse.current();
        if(!f.mouse.motion(pointer,x,y))return;
        // Direct dragging starts at the original hit point. Relative motion
        // never presses a button unless the player explicitly holds one.
        if(before==MenuPointer.Action.WAIT&&f.mouse.current()==MenuPointer.Action.LEFT){
            f.pendingDrag=true;
            menuPress(f);
            later(55,()->{
                if(pendingClick!=f||cursor.grabbed)return;
                f.pendingDrag=false;sendPosition();
                if(f.up)later(32,()->{if(pendingClick==f)endMouse(f);});
            });
        }
        if(!f.pendingDrag)sendPosition();
        invalidate();
    }
    private void finishMouse(Finger f,float x,float y){
        if(pendingClick!=f)return;
        moveMouse(f,x,y);
        if(f.pendingDrag)return;
        long now=SystemClock.uptimeMillis();
        if(f.sent){
            long delay=55-(now-f.pressedAt);
            if(delay<=0)endMouse(f);
            else later(delay,()->{if(pendingClick==f)endMouse(f);});
            return;
        }
        MenuPointer.Action action=f.mouse.decide(now-f.began,true,held.containsKey(0));
        if(action==MenuPointer.Action.MOVE||action==MenuPointer.Action.EXTERNAL){pendingClick=null;return;}
        // SDL needs time to consume an absolute position before a click grabs the mouse.
        long wait=65-(now-f.began);
        if(wait>0)later(wait,()->menuPress(f));else menuPress(f);
    }
    void down(int id,float x,float y){
        if(full.down(id,x,y))return;
        String role=hit(x,y);
        if(role==null)return;
        for(Finger other:touches.values())if(other.role.equals(role))return;
        Finger f=new Finger(role,x,y);touches.put(id,f);
        Button source=buttonAt(x,y);
        if(source!=null&&role.equals(source.action))f.buttonId=source.id;
        CustomKey custom=keys().custom.get(role);
        if(custom!=null){
            customState.down(role,custom);invalidate();return;
        }
        switch(role){
            case WHEEL_UP:case WHEEL_DOWN:
                f.actions.add(role);invalidate();scroll(f,420);break;
            case SETTINGS:
                f.offsetX=x-handleX;f.offsetY=y-handleY;f.actions.add(role);invalidate();
                later(ViewConfiguration.getLongPressTimeout(),()->{
                    if(f.up||f.drag||touches.get(id)!=f)return;
                    f.holding=true;performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    full.toggle();
                });break;
            case "sprint":
                if(bindings.getOrDefault("sprint",-1)<0)break;
                sprinting=!sprinting;
                if(hotbar.toggleSprint)pulse("sprint");
                else press(sprintLatch,"sprint",sprinting);
                invalidate();break;
            case "sneak":f.sneakTap=true;break;
            case "esc":((Menu)getContext()).back(true);break;
            case "chat":case "command":
                if(playing)pulse(role);
                break;
            case MOVE:
                floating=!settings.grid&&settings.followStick&&guarded(x);
                if(floating)stick.land(x/moveScale,y/moveScale,moveX/moveScale,moveY/moveScale,60,settings.directStick);
                f.sneakTap=settings.grid&&!settings.swap&&cell(x,y)==4;
                movement(f,x,y);
                if(settings.grid&&(f.motion.mask&1)!=0){
                    if(forwardTaps.tap(f.began)&&!hotbar.toggleSprint)press(f,"sprint",true);
                }else forwardTaps.clear();
                break;
            case CLICK:startMouse(f);break;
            case "lmb":case "rmb":
                prepareMouse(role.equals("lmb")?0:1);
                press(f,role,true);break;
            case LOOK:
                if(settings.gestures){
                    f.target=target();
                    later(HOLD_MS,()->{
                        if(!f.up&&!f.drag)performGesture(f,true);
                    });
                }
                break;
            default:press(f,role,true);
        }
    }
    private void prepareMouse(int button){
        if(playing)return;
        // 自定义鼠标键与默认 Pri、Sec 共用指针位置和长按互斥规则。
        if(button<=1&&pendingClick!=null){
            if(pendingClick.up){menuPress(pendingClick);endMouse(pendingClick);}
            else{
                if(button==0)press(pendingClick,"rmb",false);
                pendingClick.mouse.external();
            }
        }
        sendPosition();
        if(button==0)intentionalClick();
    }
    private void customInput(int code,boolean down){
        int direction=CustomKey.wheel(code);
        if(direction!=0){
            if(down){if(!playing)sendPosition();wheelStep(direction);}
            return;
        }
        if(down&&CustomKey.mouse(code))prepareMouse(code);
        keyState(code,down);
    }
    // 文本仅进入已有焦点的游戏输入框。命令走独立的聊天打开与焦点确认流程。
    private void extra(CustomKey key){
        if(keyboard==null||editing!=null)return;
        if(!key.text.isEmpty()&&!keyboard.insertFocused(key.text))
            Toast.makeText(getContext(),get("key_focus_needed"),Toast.LENGTH_SHORT).show();
        if(key.ime){
            if(playing&&key.codes.isEmpty()&&key.commands.isEmpty())pulse("chat");
            keyboard.manual();
        }
        if(!key.commands.isEmpty())post(()->{
            if(isAttachedToWindow()&&isShown()&&hasWindowFocus())
                new QuickCommands((Menu)getContext(),this).triggerAll(key.commands);
        });
    }
    private void wheelStep(int direction){
        if(SdlBridge.enabled)SDLActivity.onNativeMouse(0,MotionEvent.ACTION_SCROLL,0,direction,false);
        else nativeSendScroll(0,direction);
    }
    void scroll(Finger finger,long delay){
        if(finger.up)return;
        wheelStep(wheelDirection(finger.role));
        later(delay,()->scroll(finger,145));
    }
    void performGesture(Finger f,boolean hold){
        f.holding=hold;
        String action=gesture(f.target,hold);
        // 快速点按时目标可能还未刷新，忽略本次手势，说明放在准星开关下。
        if(action==null)return;
        if(hold)press(f,action,true);
        else if(f.target==ENTITY){
            if(channel!=null&&target()==ENTITY&&entityTap.begin(channel.get(2),SystemClock.uptimeMillis()))
                later(8,this::confirmEntityTap);
        }else pulse(action);
    }
    private void confirmEntityTap(){
        if(!playing||!cursor.grabbed||!settings.gestures||channel==null){entityTap.clear();return;}
        if(entityTap.confirm(channel.get(2),target(),SystemClock.uptimeMillis())){
            // 只发送一次完整点击。通用 pulse 会保持 75 ms，足以让下一游戏刻继续挖掘。
            // 使用当前攻击绑定和原有引用计数，不松开其他手指正在按住的键。
            int key=bindings.getOrDefault("attack",-1);
            keyState(key,true);
            keyState(key,false);
        }else if(entityTap.waiting)later(8,this::confirmEntityTap);
    }
    boolean followsFinger(Finger f){
        if(f.role.equals(LOOK))return true;
        return playing&&keys().follow(f.buttonId,f.role);
    }
    void move(Finger f,float x,float y){
        if(Math.hypot(x-f.startX,y-f.startY)>10)f.drag=true;
        if(f.role.equals(SETTINGS)){
            if(f.holding)return;
            if(f.drag){layouts.moveHandle(x-f.offsetX,y-f.offsetY,width);layoutButtons();invalidate();}
            return;
        }
        if(followsFinger(f)&&(!playing||hidden()||!guarded(x)&&!guarded(f.x)
                &&!(settings.guard&&f.role.equals(MOVE)))){
            float rx=(x-f.x)*1.75f,ry=(y-f.y)*1.75f;
            lookBy(rx,ry);
        }
        if(f.role.equals(MOVE))movement(f,x,y);
        if(f.role.equals(CLICK))moveMouse(f,x,y);
        f.x=x;f.y=y;
    }
    public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);updateGyro();
    }
    void updateGyro(){
        if(gyroscope!=null)gyroscope.enable(settings.gyro&&playing&&isAttachedToWindow()&&hasWindowFocus()&&isShown());
    }
    void lookBy(float rx,float ry){
        if(cursor.look(rx,ry)){
            if(SdlBridge.enabled)SDLActivity.onNativeMouse(mouseMask(),MotionEvent.ACTION_MOVE,rx,ry,true);
            else nativeSendCursorPos(cursor.x,cursor.y);
        }
    }
    void up(int id,float x,float y){
        full.up(id);
        Finger f=touches.remove(id);
        if(f==null)return;
        f.up=true;
        if(f.role.equals(SETTINGS)){
            if(f.holding){invalidate();return;}
            if(f.drag){
                try{layouts.saveHandle();}
                catch(IOException e){Toast.makeText(getContext(),get("layout_error"),Toast.LENGTH_SHORT).show();}
            }
            else{releaseAll();settings.open(this);}
            invalidate();return;
        }
        if(wheelDirection(f.role)!=0){invalidate();return;}
        if(f.role.equals(CLICK)){finishMouse(f,x,y);return;}
        long elapsed=SystemClock.uptimeMillis()-f.began;
        CustomKey custom=keys().custom.get(f.role);
        if(custom!=null){
            customState.up(f.role,custom,SystemClock.uptimeMillis(),!f.drag&&Math.hypot(x-f.startX,y-f.startY)<=10);
            invalidate();return;
        }
        if(f.sneakTap&&!f.drag&&elapsed<=300&&Math.hypot(x-f.startX,y-f.startY)<=10
                &&sneakTaps.tap(SystemClock.uptimeMillis())){
            sneaking=!sneaking;
            if(hotbar.toggleCrouch)pulse("sneak");
            else press(latch,"sneak",sneaking);
            invalidate();
        }
        if(f.role.equals(LOOK)&&settings.gestures&&!f.drag&&!f.holding&&Math.hypot(x-f.startX,y-f.startY)<=10){
            if(elapsed>=HOLD_MS){
                String action=gesture(f.target,true);
                if(action!=null)pulse(action);
            }else performGesture(f,false);
        }
        if(f.role.equals(MOVE)){floating=false;dx=dy=0;invalidate();}
        for(String action:new ArrayList<>(f.actions)){
            long minimum=action.equals("jump")?95:action.startsWith("hotbar.")||action.equals("togglePerspective")||action.equals("swapOffhand")?65:0;
            if(elapsed<minimum)later(minimum-elapsed,()->press(f,action,false));
            else press(f,action,false);
        }
    }
    public boolean onTouchEvent(MotionEvent e){
        int i=e.getActionIndex();
        if(scale<=0)return false;
        // 捕获状态与布局切换之间可能相差一帧。先吞掉过渡事件，避免按旧坐标系处理新手势。
        if(cursor.grabbed!=playing)return true;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:case MotionEvent.ACTION_POINTER_DOWN:
                down(e.getPointerId(i),e.getX(i)/scale,e.getY(i)/scale);break;
            case MotionEvent.ACTION_MOVE:
                // 多指操作中，其他手指抬起会改变数组下标。持续跟踪手指必须使用 pointerId。
                for(int n=0;n<e.getPointerCount();n++){
                    full.move(e.getPointerId(n),e.getX(n)/scale,e.getY(n)/scale);
                    Finger f=touches.get(e.getPointerId(n));
                    if(f!=null)move(f,e.getX(n)/scale,e.getY(n)/scale);
                }break;
            case MotionEvent.ACTION_UP:case MotionEvent.ACTION_POINTER_UP:
                up(e.getPointerId(i),e.getX(i)/scale,e.getY(i)/scale);break;
            case MotionEvent.ACTION_CANCEL:releaseAll();break;
        }
        return true;
    }
}
