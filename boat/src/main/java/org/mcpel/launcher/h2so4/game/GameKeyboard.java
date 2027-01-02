package org.mcpel.launcher.h2so4.game;

import android.graphics.Rect;
import android.os.Build;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.EditText;
import com.tungsten.fcl.game.sdl.SdlBridge;
import org.libsdl.app.SDLActivity;
import org.lwjgl.glfw.CallbackBridge;
import java.nio.ByteBuffer;
import java.util.List;

/** Android handles composition. Minecraft keeps its own selection and draws the text. */
final class GameKeyboard extends EditText {
    private final TouchPad pad;
    private final View surface;
    final InputLens lens;
    private final InputMethodManager ime;
    private final Rect frame=new Rect();
    private final int[] location=new int[2];
    private int token,covered,previousCover;
    private float left,top,right,bottom;
    private boolean active,changing,shown,closing,focused;
    private boolean forced,pendingCommand;
    private int animations;
    private final Runnable settle=()->{if(closing)cover(0);};
    private final Runnable hidden=()->{
        if(active&&shown&&covered==0)close(false);
    };
    private final ViewTreeObserver.OnGlobalLayoutListener layout=this::measureKeyboard;
    GameKeyboard(Menu owner,TouchPad pad,View surface){
        super(owner);this.pad=pad;this.surface=surface;
        lens=new InputLens(pad,surface);
        ime=owner.getSystemService(InputMethodManager.class);
        setSingleLine(true);setBackground(null);setPadding(0,0,0,0);setAlpha(0);
        setImportantForAutofill(IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setSaveEnabled(false);setCursorVisible(false);setFocusableInTouchMode(true);
        setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_SHORT_MESSAGE);
        setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI|EditorInfo.IME_FLAG_NO_FULLSCREEN|
            EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING|EditorInfo.IME_ACTION_DONE);
        setOnEditorActionListener((v,id,key)->{
            if(key==null||key.getAction()==KeyEvent.ACTION_DOWN)sendKey(257);
            return true;
        });
        if(Build.VERSION.SDK_INT>=30)animateInsets();
    }
    @android.annotation.TargetApi(30)
    private void animateInsets(){
        setWindowInsetsAnimationCallback(new WindowInsetsAnimation.Callback(WindowInsetsAnimation.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE){
            public void onPrepare(WindowInsetsAnimation a){
                if((a.getTypeMask()&WindowInsets.Type.ime())!=0)animations++;
            }
            public WindowInsets onProgress(WindowInsets insets,List<WindowInsetsAnimation> running){
                cover(insets.getInsets(WindowInsets.Type.ime()).bottom);return insets;
            }
            public void onEnd(WindowInsetsAnimation a){
                if((a.getTypeMask()&WindowInsets.Type.ime())!=0)animations=Math.max(0,animations-1);
                post(GameKeyboard.this::measureKeyboard);
            }
        });
    }
    protected void onAttachedToWindow(){
        super.onAttachedToWindow();getViewTreeObserver().addOnGlobalLayoutListener(layout);
    }
    protected void onDetachedFromWindow(){
        getViewTreeObserver().removeOnGlobalLayoutListener(layout);
        removeCallbacks(show);removeCallbacks(hidden);removeCallbacks(settle);super.onDetachedFromWindow();
    }
    private void measureKeyboard(){
        if((!active&&!closing)||animations>0||!isAttachedToWindow())return;
        WindowInsets insets=getRootWindowInsets();
        if(Build.VERSION.SDK_INT>=30&&insets!=null){
            cover(insets.getInsets(WindowInsets.Type.ime()).bottom);
        }else{
            pad.getWindowVisibleDisplayFrame(frame);pad.getLocationOnScreen(location);
            int h=location[1]+pad.getHeight()-frame.bottom;
            cover(h>pad.getHeight()/6?h:0);
        }
    }
    private void cover(int value){
        if(!active&&!closing)return;
        if(closing&&value==0){closing=false;removeCallbacks(settle);}
        if(covered==value)return;
        covered=value;
        removeCallbacks(hidden);
        if(value>0&&active)shown=true;
        else if(shown)postDelayed(hidden,110);
        pan();
    }
    private void pan(){
        // 只上移被输入法遮挡的部分，同时更新指针视口，否则玩家点到的位置会与游戏收到的坐标错开。
        float y=-TouchControls.keyboardLift(pad.getHeight(),covered,bottom);
        if(surface.getTranslationY()!=y||previousCover!=covered){
            surface.setTranslationY(y);previousCover=covered;pad.menuViewport(-y,covered);
        }
        updateLens();
    }
    void updateLens(){
        if(!active||forced||!pad.settings.magnify||pad.playing||covered<=0||token==0){lens.hideLens();return;}
        lens.position(token,covered,left,top,right,bottom);
    }
    void observe(ByteBuffer channel,boolean available){
        if(!available){if(!forced||pad.playing)reset();return;}
        // TextFocus 写入时序号为奇数。读完再比一次序号，避免把上一帧的焦点和下一帧的位置拼在一起。
        int seq=channel.get(10);
        if((seq&1)!=0)return;
        boolean waitForTap=channel.get(11)!=0;
        int id=channel.getInt(12),x=channel.getInt(16),y=channel.getInt(20),
            w=channel.getInt(24),h=channel.getInt(28),size=channel.getInt(32);
        if(seq!=channel.get(10))return;
        if(id==0){if(!forced)reset();return;}
        forced=false;
        if(pendingCommand)return;
        if(size<=0)size=(int)Math.ceil(pad.inputHeight/Math.max(1f,pad.hotbar.applied));
        float width=size*(float)pad.inputWidth/pad.inputHeight;
        left=x/width;right=(x+w)/width;top=y/(float)size;bottom=Math.min(1f,(y+h)/(float)size);
        if(token!=id&&pad.hasWindowFocus()){
            token=id;if(waitForTap){focus(false);if(active)close(true);}else open();
        }else if(active){measureKeyboard();pan();}
    }
    void tap(float x,float y){
        // Already normalized to game space, including the keyboard pan.
        if(token==0||x<left||x>right||y<top||y>bottom)return;
        if(!active)open();else clearBuffer();
    }
    private final Runnable show=()->showNow();
    private void showNow(){
        if(!active||!hasWindowFocus()||pad.playing)return;
        requestFocus();
        ime.showSoftInput(this,InputMethodManager.SHOW_IMPLICIT);
    }
    private void focus(boolean value){
        focused=value;pad.full.focus(value);
    }
    boolean textFocused(){
        if(pad.playing)return false;
        if(focused)return true;
        ByteBuffer ch=pad.channel;
        if(ch==null)return false;
        int seq=ch.get(10);
        return (seq&1)==0&&ch.get(11)==0&&ch.getInt(12)!=0&&seq==ch.get(10);
    }
    void reopen(){
        if(!textFocused())return;
        if(!active)open();else post(show);
    }
    private void open(){
        if(!active)lens.newSession();
        focus(true);
        removeCallbacks(show);removeCallbacks(settle);closing=false;active=true;
        requestFocus();clearBuffer();post(show);measureKeyboard();
    }
    private void clearBuffer(){
        changing=true;
        try{getText().clear();setSelection(0);}finally{changing=false;}
        ime.restartInput(this);
    }
    boolean dismiss(){
        if(!active)return false;
        close(true);return true;
    }
    void reset(){forced=false;token=0;focus(false);if(active)close(true);}
    private void close(boolean hide){
        lens.hideLens();
        forced=false;active=false;shown=false;removeCallbacks(show);removeCallbacks(hidden);
        closing=hide&&covered>0&&Build.VERSION.SDK_INT>=30;
        if(closing)postDelayed(settle,500);
        else{covered=0;pan();}
        if(hide)ime.hideSoftInputFromWindow(getWindowToken(),0);
        clearFocus();getText().clear();
    }
    private boolean ready(){return active&&!changing&&!pad.playing&&!pad.cursor.grabbed&&hasWindowFocus();}
    private void sendKey(int key){
        if(!ready())return;
        pad.send(key,true);pad.send(key,false);
    }
    private void erase(int before,int after){
        for(int i=0;i<Math.min(256,before);i++)sendKey(259);
        for(int i=0;i<Math.min(256,after);i++)sendKey(261);
    }
    protected void onTextChanged(CharSequence s,int start,int before,int count){
        super.onTextChanged(s,start,before,count);
        if(!ready())return;
        // 输入法选词可能替换已输入的拼音。先撤回被替换的内容，再转发这次新增的文本。
        erase(before,0);
        if(count==0)return;
        String text=s.subSequence(start,start+count).toString().replace("\n","").replace("\r","");
        type(text);
    }
    private void type(String text){
        if(SdlBridge.enabled){SDLActivity.commitTextInput(text);return;}
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(c>=32&&c!=127&&!CallbackBridge.nativeSendChar(c))CallbackBridge.nativeSendCharMods(c,0);
        }
    }
    // 手动唤起允许无法识别的模组输入框使用系统键盘，但不能伪造快捷文本所需的游戏焦点。
    void manual(){
        if(pad.playing){
            pad.postDelayed(()->{if(!pad.playing&&pad.hasWindowFocus())manual();},250);return;
        }
        if(!textFocused()){forced=true;bottom=1;}
        if(!active)open();else post(show);
    }
    private int gameField(){
        return pad.hasWindowFocus()?liveField():0;
    }
    // 悬浮菜单本身会接管窗口焦点。判断入口时只看游戏字段，实际写入仍要求窗口焦点。
    int liveField(){
        ByteBuffer ch=pad.channel;
        if(pad.playing||pad.cursor.grabbed||ch==null||
                android.os.SystemClock.uptimeMillis()-pad.screenTime>650)return 0;
        byte seq=ch.get(10);
        int field=ch.getInt(12);
        boolean ready=ch.get(11)==0||token==field&&focused&&!forced;
        return (seq&1)==0&&ready&&seq==ch.get(10)?field:0;
    }
    boolean insertFocused(String text){
        if(gameField()==0)return false;
        if(active)clearBuffer();
        type(text);return true;
    }
    private int batch;
    private final java.util.ArrayDeque<String> queue=new java.util.ArrayDeque<>();
    boolean busy(){return pendingCommand;}
    void cancelCommands(){batch++;queue.clear();pendingCommand=false;}
    void commands(List<String> lines){
        if(pendingCommand||lines.isEmpty())return;
        int token=++batch;
        boolean fromGame=pad.playing;
        int initial=liveField();
        queue.addAll(lines);
        pendingCommand=true;
        postDelayed(()->{
            if(token!=batch)return;
            if(!isAttachedToWindow()||!pad.hasWindowFocus()||fromGame!=pad.playing){failed();return;}
            if(!pad.playing){
                if(initial==0||initial!=gameField()||!pad.commandsVisible()){failed();return;}
                // 单条保持填入行为，不在任意输入框自动回车。多条经确认后先返回角色操作状态。
                if(queue.size()==1){
                    String line=queue.removeFirst();pendingCommand=false;
                    if(!insertFocused(line))failed();
                }else{dismiss();pad.escape();waitForGame(token,35);}
                return;
            }
            waitForGame(token,35);
        },180);
    }
    // 每条命令等待上一次聊天界面关闭，重新抓取鼠标之后才打开下一次聊天。失焦或超时立即停止。
    private void waitForGame(int token,int attempts){
        if(token!=batch)return;
        if(attempts<=0||!isAttachedToWindow()||!pad.hasWindowFocus()||pad.channel==null){failed();return;}
        if(!pad.playing||!pad.cursor.grabbed||!pad.commandsVisible()){
            postDelayed(()->waitForGame(token,attempts-1),80);return;
        }
        if(pad.bindings.getOrDefault("chat",-1)<0){failed();return;}
        int tick=pad.channel.get(9);
        pad.pulse("chat");
        waitForChat(token,queue.removeFirst(),tick,30);
    }
    private void failed(){
        cancelCommands();
        if(isAttachedToWindow())android.widget.Toast.makeText(getContext(),
            org.mcpel.launcher.h2so4.app.Language.get("quick_failed"),android.widget.Toast.LENGTH_LONG).show();
    }
    private void waitForChat(int token,String line,int tick,int attempts){
        // 切换场景会清空 TouchPad 的按键队列。只在新的焦点快照到达后写入，并在回车前复查。
        postDelayed(()->{
            if(token!=batch)return;
            if(!isAttachedToWindow()||pad.channel==null||!pad.hasWindowFocus()||attempts<=0){failed();return;}
            int field=gameField();
            if(field==0||pad.channel.get(9)==tick||!pad.commandsVisible()){waitForChat(token,line,tick,attempts-1);return;}
            type(line);
            postDelayed(()->{
                if(token!=batch)return;
                if(gameField()!=field||!pad.commandsVisible()){failed();return;}
                pad.keyState(257,true);pad.later(60,()->pad.keyState(257,false));
                if(queue.isEmpty())pendingCommand=false;
                else postDelayed(()->waitForGame(token,35),220);
            },120);
        },70);
    }
    public boolean onKeyDown(int code,KeyEvent event){
        if(ready()){
            switch(code){
                case KeyEvent.KEYCODE_ENTER:case KeyEvent.KEYCODE_NUMPAD_ENTER:sendKey(257);return true;
                case KeyEvent.KEYCODE_DEL:if(getSelectionStart()==0){sendKey(259);return true;}break;
                case KeyEvent.KEYCODE_FORWARD_DEL:sendKey(261);return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:clearBuffer();sendKey(263);return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:clearBuffer();sendKey(262);return true;
                case KeyEvent.KEYCODE_TAB:clearBuffer();sendKey(258);return true;
            }
        }
        return super.onKeyDown(code,event);
    }
    public InputConnection onCreateInputConnection(EditorInfo out){
        InputConnection target=super.onCreateInputConnection(out);
        if(target==null)return null;
        return new InputConnectionWrapper(target,false){
            public boolean deleteSurroundingText(int before,int after){
                int extra=Math.max(0,before-Math.max(0,getSelectionStart()));
                boolean result=super.deleteSurroundingText(before,0);
                erase(extra,after);return result;
            }
            public boolean deleteSurroundingTextInCodePoints(int before,int after){
                int extra=Math.max(0,before-Character.codePointCount(getText(),0,Math.max(0,getSelectionStart())));
                boolean result=super.deleteSurroundingTextInCodePoints(before,0);
                erase(extra,after);return result;
            }
        };
    }
}
