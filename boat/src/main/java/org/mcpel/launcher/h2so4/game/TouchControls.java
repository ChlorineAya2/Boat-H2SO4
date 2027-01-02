package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.util.*;

/** Actions stay independent of both their screen positions and the current input bindings. */
final class TouchControls {
    static final String[] DIRECTIONS={"forward","left","back","right"};
    static final String[] SLOTS=new String[9];
    static final int UNKNOWN=0, BLOCK=1, ENTITY=2, MISS=3;
    static final int HOLD_MS=350;
    static int keyboardLift(int height,int ime,float bottom){
        if(height<=0||ime<=0||!(bottom>0))return 0;
        return Math.max(0,Math.round(height*Math.min(1f,bottom))-height+Math.min(ime,height));
    }
    // A grab is a coordinate-system change, never a physical mouse motion.
    static final class Cursor {
        final boolean queued;
        final float centerX,centerY;
        float x,y;
        volatile boolean grabbed;
        Cursor(int width,int height,boolean queued){
            this.queued=queued;centerX=width/2f;centerY=height/2f;
            sync();
        }
        void sync(){
            // GLFW3 recenters internally. LWJGL2 polls deltas against the last
            // position delivered to its mouse callback, even across menus.
            // 新版 GLFW 切回游戏会回中，旧版 LWJGL 仍以上次坐标计算位移。旧版强制回中会造成瞬间转头。
            if(queued){x=centerX;y=centerY;}
        }
        boolean menu(float px,float py){
            if(grabbed)return false;
            x=px;y=py;return true;
        }
        boolean look(float dx,float dy){
            if(!grabbed||(dx==0&&dy==0))return false;
            x+=dx;y+=dy;return true;
        }
    }
    // All square controls use this half-size and the same six-unit gutter.
    static final int KEY_RADIUS=41,STEP=2*KEY_RADIUS+6;
    static final int GRID_X=148,GRID_Y=414,GRID_EDGE=STEP*3/2;
    static final int GYRO_MIN=1,GYRO_MAX=150;
    static int gyroSensitivity(int saved){return Math.max(GYRO_MIN,Math.min(GYRO_MAX,saved));}
    static final class GyroMotion {
        float dx,dy;
        void map(int rotation,float x,float y,float gain,boolean reverseX,boolean reverseY){
            // 传感器坐标始终基于设备自然方向。按 Surface.ROTATION_* 把角速度转到屏幕坐标，再应用玩家的反转设置。
            float pitch=x,yaw=y;
            switch(rotation){
                case 1:pitch=-y;yaw=x;break; // 90°
                case 2:pitch=-x;yaw=-y;break;
                case 3:pitch=y;yaw=-x;break; // 270°
            }
            dx=Math.abs(yaw)<.012f?0:(reverseX?yaw:-yaw)*gain;
            dy=Math.abs(pitch)<.012f?0:(reverseY?pitch:-pitch)*gain;
        }
    }
    static int gridCell(float x,float y){
        if(Math.abs(x)>GRID_EDGE||Math.abs(y)>GRID_EDGE)return -1;
        return (x< -STEP/2?0:x>STEP/2?2:1)+(y< -STEP/2?0:y>STEP/2?6:3);
    }
    static final String WHEEL_UP="wheelUp",WHEEL_DOWN="wheelDown";
    static int wheelDirection(String id){
        return WHEEL_UP.equals(id)?1:WHEEL_DOWN.equals(id)?-1:0;
    }
    static final Map<String,Integer> DEFAULTS=new LinkedHashMap<>();
    static {
        int[] movement={87,65,83,68};
        for(int i=0;i<4;i++)DEFAULTS.put(DIRECTIONS[i],movement[i]);
        DEFAULTS.put("jump",32);DEFAULTS.put("sneak",340);DEFAULTS.put("sprint",341);
        DEFAULTS.put("attack",0);DEFAULTS.put("use",1);DEFAULTS.put("pickItem",2);
        DEFAULTS.put("chat",84);DEFAULTS.put("command",47);
        DEFAULTS.put("inventory",69);DEFAULTS.put("drop",81);
        DEFAULTS.put("swapOffhand",70);DEFAULTS.put("togglePerspective",294);
        for(int i=0;i<9;i++)DEFAULTS.put(SLOTS[i]="hotbar."+(i+1),49+i);
        // F3 is the fallback on versions without a configurable debug overlay.
        DEFAULTS.put("esc",256);DEFAULTS.put("debug",292);
        DEFAULTS.put("lmb",0);DEFAULTS.put("rmb",1);
    }
    static boolean follows(String action){
        return action.equals("attack")||action.equals("use")||action.equals("pickItem")||action.equals("jump");
    }
    static final class DoubleTap {
        private long first=-1;
        void clear(){first=-1;}
        boolean tap(long now){
            boolean pair=first>=0&&now>=first&&now-first<=300;
            first=pair?-1:now;
            return pair;
        }
    }
    // The centre retains direction only when it is a jump button.
    static final class Motion {
        int mask;
        boolean cancelledSprint;
        int update(int next,boolean centre,boolean jumpCentre){
            // 滑到跳跃中心时沿用原方向，滑到潜行中心则停止移动。离开前进方向后，本次手势不再自动恢复疾跑。
            if(centre&&jumpCentre)return mask;
            if(centre)next=0;
            if((mask&1)!=0&&(next&1)==0)cancelledSprint=true;
            mask=next;
            return mask;
        }
    }
    static boolean gridVisible(int cell,int pressed){
        if((cell&1)!=0||cell==4||pressed==cell)return true;
        if(pressed<0||(pressed&1)==0)return false;
        return cell/3==pressed/3||cell%3==pressed%3;
    }
    static boolean square(String action){
        return action.equals("jump")||action.equals("sneak")||action.equals("attack")||action.equals("use");
    }
    static final String[] LEFT_ROW={"esc","debug",WHEEL_UP,WHEEL_DOWN};
    static final String[] RIGHT_ROW={"pickItem","swapOffhand","togglePerspective","sprint"};
    // Measure once in a common coordinate system. Scale with the live button radius,
    // including hotbar slots that change size when the game GUI scale changes.
    static final float LABEL_EM=64f, LABEL_PAD=3f;
    static float labelScale(int letters,float inkWidth,float inkHeight){
        float cap=letters<=1?1f:letters==2?.80f:letters==3?.72f:letters==4?.66f:.62f;
        double diagonal=Math.hypot(inkWidth+2*LABEL_PAD,inkHeight+2*LABEL_PAD);
        return (float)Math.min(cap/LABEL_EM,1.78/diagonal);
    }
    static float rowCenter(int index,float screenWidth){
        return 48+index*Math.min(76,Math.max(63,(screenWidth/2-84)/3));
    }
    static boolean topZone(float x,float width){
        float edge=rowCenter(3,width)+71;
        return x<edge||x>width-edge;
    }
    static String gesture(int target,boolean hold){
        if(target!=BLOCK&&target!=ENTITY&&target!=MISS)return null;
        return (target==ENTITY)^hold?"attack":"use";
    }
    // 松手后等一次新采样。一次攻击要经过客户端输入、服务端击退和客户端更新，
    // 这三个游戏刻内的连点不排队，否则第二次点击可能打到刚露出的方块。
    static final class EntityTap {
        private static final int RECOVERY_MS=3*50;
        private int sample;
        private long started,nextTap;
        boolean waiting;
        void clear(){waiting=false;nextTap=0;}
        boolean begin(int tick,long now){
            if(waiting||now<nextTap)return false;
            sample=tick;started=now;waiting=true;return true;
        }
        boolean confirm(int tick,int target,long now){
            if(!waiting)return false;
            if(target!=ENTITY||now-started>80){waiting=false;return false;}
            if(tick==sample)return false;
            waiting=false;nextTap=now+RECOVERY_MS;return true;
        }
    }
    // Bit order follows DIRECTIONS. Centre is handled independently.
    static int directions(float x,float y,boolean grid){
        return directions(x,y,grid,16);
    }
    static int directions(float x,float y,boolean grid,float dead){
        if(grid&&gridCell(x,y)<0)return 0;
        if(!grid&&Math.hypot(x,y)<=dead)return 0;
        float threshold=grid?STEP/2:(float)Math.hypot(x,y)*.38f;
        return (y< -threshold?1:0)|(x< -threshold?2:0)|(y>threshold?4:0)|(x>threshold?8:0);
    }
    // The joystick and pad share their scale. Keep the stock crouch key clear
    // of the joystick rim even after switching from an enlarged pad.
    static float stickSneakX(float stickScale,float keyScale){
        float center=Math.max(138f,130f*stickScale);
        return Math.max(286f,center+104f*stickScale+KEY_RADIUS*keyScale+3f);
    }
    static boolean protectedX(float x,float width,boolean right,int percent){
        return (right?width-x:x)<=width*percent/100f;
    }
    static final class FloatingStick {
        float x,y;
        void start(float x,float y){this.x=x;this.y=y;}
        // 保留落指相对原摇杆中心的方向，超出摇杆时只平移底座，保留一段有效行程。
        void land(float px,float py,float originX,float originY,float radius,boolean direct){
            if(!direct){start(px,py);return;}
            start(originX,originY);follow(px,py,radius);
        }
        // Keep the finger within one travel radius. Reversing direction then
        // needs only a short stroke even after dragging across the whole region.
        void follow(float px,float py,float radius){
            float a=px-x,b=py-y,d=(float)Math.hypot(a,b);
            if(d>radius){x=px-a*radius/d;y=py-b*radius/d;}
        }
    }
    // Vanilla lays out the hotbar in GUI pixels, independently of Android density.
    static final class Hotbar {
        static final float MIN_SLOT_DP=18f;
        int requested;
        boolean unicode,leftHand,toggleCrouch,toggleSprint;
        float left,top,step,height,applied;
        void layout(int w,int h){
            int max=Math.max(1,Math.min(w/320,h/240));
            int scale=requested<=0?max:Math.min(requested,max);
            if(unicode&&(scale&1)!=0)scale++;
            layout(w,h,scale);
        }
        void layout(int w,int h,float scale){
            applied=scale;
            // 先按游戏的 GUI 缩放还原逻辑尺寸，再把九个物品格的位置换算成比例。能否点击由手机上的实际触摸面积决定。
            int guiW=(int)Math.ceil(w/(double)scale),guiH=(int)Math.ceil(h/(double)scale);
            left=(guiW/2-90)/(float)guiW;
            step=20f/guiW;
            height=22f/guiH;
            top=1f-height;
        }
        boolean usable(int width,int heightPx,float density){
            return density>0&&Math.min(width*step,heightPx*height)>=MIN_SLOT_DP*density;
        }
        float side(float width,boolean inventory,boolean offhand,float radius){
            return side(width,inventory,offhand,radius,leftHand);
        }
        float side(float width,boolean inventory,boolean offhand,float radius,boolean layoutLeft){
            // 按键位置跟随布局主手，副手栏位置跟随游戏主手。固定主手的方案可能让两者不同。
            boolean left=inventory==layoutLeft;
            float edge=left?this.left:1-(this.left+9*step);
            // Vanilla adds a 29 GUI-pixel slot plus a small gap on the off-hand side.
            float space=width*(edge-(left!=leftHand&&offhand?1.6f*step:0));
            float offset=Math.max(radius+3,space-radius-9);
            return left?offset:width-offset;
        }
        int slot(float x,float y){
            if(y<top||y>1||x<left||x>=left+9*step)return -1;
            return Math.min(8,(int)((x-left)/step));
        }
    }
    static Map<String,Integer> read(BufferedReader reader)throws IOException{
        return read(reader,new Hotbar());
    }
    static Map<String,Integer> read(BufferedReader reader,Hotbar bar)throws IOException{
        // 用原版默认值补足未写入的键位，再按 options.txt 覆盖。默认按钮保存动作名，自定义按钮保存玩家指定的键码。
        Map<String,Integer> map=new LinkedHashMap<>(DEFAULTS);
        for(String line;(line=reader.readLine())!=null;){
            if(line.startsWith("guiScale:")){
                try{bar.requested=Integer.parseInt(line.substring(9).trim());}
                catch(NumberFormatException ignored){bar.requested=0;}
            }
            if(line.startsWith("forceUnicodeFont:"))bar.unicode=Boolean.parseBoolean(line.substring(17).trim());
            if(line.startsWith("mainHand:"))bar.leftHand=line.substring(9).replace("\"","").trim().equalsIgnoreCase("left");
            if(line.startsWith("toggleCrouch:"))bar.toggleCrouch=Boolean.parseBoolean(line.substring(13).trim());
            if(line.startsWith("toggleSprint:"))bar.toggleSprint=Boolean.parseBoolean(line.substring(13).trim());
            if(!line.startsWith("key_"))continue;
            int colon=line.indexOf(':');
            int start=line.startsWith("key_key.")?8:4;
            if(colon<=start)continue;
            String name=line.substring(start,colon);
            if(name.equals("swapHands"))name="swapOffhand";
            if(name.equals("debug.overlay")||name.equals("debugOverlay"))name="debug";
            if(!map.containsKey(name)||name.equals("esc")||name.equals("lmb")||name.equals("rmb"))continue;
            String value=line.substring(colon+1).trim();
            int suffix=value.indexOf(':');
            map.put(name,decode(suffix<0?value:value.substring(0,suffix)));
        }
        return map;
    }
    static int decode(String value){
        if(value.startsWith("key.mouse.")){
            String button=value.substring(10);
            switch(button){
                case "left":return 0;
                case "right":return 1;
                case "middle":return 2;
                default:return button.matches("[4-8]")?button.charAt(0)-'1':-1;
            }
        }
        if(value.startsWith("key.keyboard.")){
            String name=value.substring(13);
            if(name.matches("[a-z0-9]"))return Character.toUpperCase(name.charAt(0));
            if(name.matches("f([1-9]|1[0-9]|2[0-5])"))return 289+Integer.parseInt(name.substring(1));
            if(name.matches("keypad\\.[0-9]"))return 320+name.charAt(7)-'0';
            String[] names={"space","apostrophe","comma","minus","period","slash","semicolon","equal",
                "left.bracket","backslash","right.bracket","grave.accent","escape","enter","tab","backspace",
                "insert","delete","right","left","down","up","page.up","page.down","home","end","caps.lock",
                "scroll.lock","num.lock","print.screen","pause","keypad.decimal","keypad.divide","keypad.multiply",
                "keypad.subtract","keypad.add","keypad.enter","keypad.equal","left.shift","left.control","left.alt",
                "left.win","right.shift","right.control","right.alt","right.win","menu"};
            int[] codes={32,39,44,45,46,47,59,61,91,92,93,96,256,257,258,259,260,261,262,263,264,265,
                266,267,268,269,280,281,282,283,284,330,331,332,333,334,335,336,340,341,342,343,344,345,346,347,348};
            for(int i=0;i<names.length;i++)if(names[i].equals(name))return codes[i];
            return -1;
        }
        // LWJGL 2 options.txt uses scan codes and mouse button minus 100.
        int n;
        try{n=Integer.parseInt(value);}catch(NumberFormatException ignored){return -1;}
        if(n>=-100&&n<=-93)return n+100;
        if(n>=2&&n<=11)return "1234567890".charAt(n-2);
        if(n>=16&&n<=25)return "QWERTYUIOP".charAt(n-16);
        if(n>=30&&n<=38)return "ASDFGHJKL".charAt(n-30);
        if(n>=44&&n<=50)return "ZXCVBNM".charAt(n-44);
        if(n>=59&&n<=68)return 290+n-59;
        int[] old={1,12,13,14,15,26,27,28,29,39,40,41,42,43,51,52,53,54,55,56,57,58,69,70,71,72,73,
            74,75,76,77,78,79,80,81,82,83,87,88,100,101,102,156,157,181,183,184,197,199,200,201,203,205,207,208,209,210,211,219,220,221};
        int[] keys={256,45,61,259,258,91,93,257,341,59,39,96,340,92,44,46,47,344,332,342,32,280,282,281,
            327,328,329,333,324,325,326,334,321,322,323,320,330,300,301,302,303,304,335,345,331,283,346,284,268,265,266,263,262,269,264,267,260,261,343,347,348};
        for(int i=0;i<old.length;i++)if(old[i]==n)return keys[i];
        return -1;
    }
}
