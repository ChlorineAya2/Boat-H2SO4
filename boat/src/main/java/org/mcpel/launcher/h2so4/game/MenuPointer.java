package org.mcpel.launcher.h2so4.game;

/** Menu coordinates are in the same 600-high display space as the touch overlay.
 * Never use the accumulated in-world mouse deltas as an absolute position. */
final class MenuPointer {
    static final int LONG_MS=420,MIN=50,MAX=500;
    static int size(int value){return Math.max(MIN,Math.min(MAX,value));}
    static boolean visible(boolean playing,boolean grabbed,boolean trackpad,boolean hide){
        return !playing&&!grabbed&&(trackpad||!hide);
    }
    float x,y;
    private float width,bottom=600,lift;
    private static float clip(float n,float limit){return Math.max(0,Math.min(limit-.01f,n));}
    void resize(float w){
        if(w<=0)return;
        x=width==0?w/2:clip(x*w/width,w);
        if(width==0)y=300;
        width=w;
    }
    void center(){x=width/2;y=bottom/2;}
    void viewport(float shift,float covered){
        bottom=Math.max(1,600-covered);
        y=clip(y+lift-shift,bottom);lift=shift;
    }
    // 屏幕上的指针坐标要加回输入法引起的画面上移量，才能命中游戏中的原位置。
    float gameY(){return clip(y+lift,600);}
    float lift(){return lift;}
    // Match the game input buffer, including the IME's lift. Relative look deltas are not positions.
    String coordinates(boolean locked,int bufferWidth,int bufferHeight){
        double px=locked||width<=0?.5:x/(double)width;
        double gy=locked?.5:gameY()/600.0;
        StringBuilder text=new StringBuilder(32);
        text.append("X ");decimal(text,px*bufferWidth);text.append("  Y ");
        decimal(text,gy*bufferHeight);return text.append(" px").toString();
    }
    private static void decimal(StringBuilder out,double n){
        long val=Math.round(n*1000);
        out.append(val/1000).append('.');
        int fraction=(int)(val%1000);
        if(fraction<100)out.append('0');
        if(fraction<10)out.append('0');
        out.append(fraction);
    }
    // Flip the artwork, never the hit point. Include the soft shadow in the margin.
    boolean flipX(float scale){return x>width/2&&width-x<21*scale;}
    boolean flipY(float scale){return y>bottom/2&&bottom-y<31*scale;}
    void move(float a,float b,boolean relative){
        x=clip(relative?x+a:a,width);
        y=clip(relative?y+b:b,bottom);
    }

    enum Action { WAIT, MOVE, LEFT, RIGHT, EXTERNAL }
    // 放大镜内部永远按图像上的落点单击，不继承触控板模式，也不根据停留时间触发右键。
    static Gesture lensTap(float x,float y){
        Gesture tap=new Gesture(false,false,x,y);
        tap.decide(0,true,false);
        return tap;
    }
    static final class Gesture {
        final boolean trackpad;
        private Action action;
        private float lastX,lastY;
        Gesture(boolean trackpad,boolean external,float x,float y){
            this.trackpad=trackpad;lastX=x;lastY=y;
            action=external?Action.EXTERNAL:Action.WAIT;
        }
        void external(){if(action!=Action.LEFT)action=Action.EXTERNAL;}
        Action current(){return action;}
        Action decide(long elapsed,boolean up,boolean leftHeld){
            // 玩家已按住左键时，把这次触摸交给外部按键处理，防止长按又发出右键。
            if(leftHeld)external();
            return decide(elapsed,up);
        }
        Action decide(long elapsed,boolean up){
            if(action==Action.WAIT){
                if(elapsed>=LONG_MS)action=Action.RIGHT;
                else if(up)action=Action.LEFT;
            }
            return action;
        }
        boolean motion(MenuPointer pointer,float x,float y){
            if(action==Action.WAIT){
                if(Math.hypot(x-lastX,y-lastY)<(trackpad?4:9))return false;
                action=trackpad?Action.MOVE:Action.LEFT;
            }
            if(x==lastX&&y==lastY)return false;
            if(trackpad)pointer.move(x-lastX,y-lastY,true);
            else pointer.move(x,y,false);
            lastX=x;lastY=y;return true;
        }
    }
}
