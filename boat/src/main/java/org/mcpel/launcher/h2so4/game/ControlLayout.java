package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.util.*;
import org.mcpel.launcher.h2so4.settings.Resolution;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

/** 游戏、编辑器和导入检查共用同一套排布。屏幕比例决定可用宽度，游戏缓冲区只参与物品栏换算。 */
final class ControlLayout {
    private static final String MOVE=LayoutKeys.MOVE,SETTINGS="settings";
    private static final float ACTION_X=127,ACTION_Y=462;
    final List<Button> buttons=new ArrayList<>();
    final float moveX,moveY,moveEdge,moveScale,handleX,handleY;
    final boolean hasMove;
    private final TouchLayouts.Plan plan;
    private final float width;
    private final boolean grid,left;
    static float width(int w,int h){return w/(h/600f);}
    // 导入发生在竖屏首页，按横屏实际显示区域预演。只读目标实例的配置，绝不改写分享者保存的坐标。
    static Hotbar previewBar(File options,Resolution screen,int percent){
        Hotbar bar=new Hotbar();
        Resolution window=screen;
        try{
            Resolution selected=Resolution.read(options);
            if(selected!=null)window=selected;
            if(options.isFile())try(BufferedReader reader=java.nio.file.Files.newBufferedReader(options.toPath())){
                TouchControls.read(reader,bar);
            }
        }catch(IOException ignored){} // 新实例或配置暂不可读时沿用默认值。
        Resolution buffer=window.buffer(percent);
        bar.layout(buffer.w,buffer.h);
        return bar;
    }
    static ControlLayout imported(TouchLayouts data,TouchLayouts.Plan plan,boolean game,Hotbar bar,
                                  Resolution screen,float density,boolean fallbackGrid,boolean swap,boolean slots){
        boolean grid=data.game.grid(game?plan:data.game.current(),fallbackGrid);
        return new ControlLayout(plan,data.handle,width(screen.w,screen.h),bar,game,plan.keys.hand.left(bar.leftHand),
                grid,swap,slots&&bar.usable(screen.w,screen.h,density),false);
    }
    private float mirror(float x){return TouchLayouts.Plan.flip(x,width,left);}
    static float bound(float n,float size,float edge){return Math.max(edge,Math.min(size-edge,n));}
    final class Button {
        final String id,action;
        final LayoutKeys.Style style;
        final float x,y,r,edge,w,h,edgeX,edgeY,base;
        Button(String id,String action,float x,float y,float base){
            this.id=id;this.action=action;
            style=plan.keys.get(id,action);
            this.base=base;
            w=base*style.sx();h=base*style.sy();r=Math.min(w,h);
            edgeX=w+(square(action)?3:2);edgeY=h+(square(action)?3:2);edge=Math.max(edgeX,edgeY);
            float normalX=x<0?width+x:x;
            this.x=plan.x(id,bound(normalX,width,edgeX),width,edgeX,left);
            this.y=plan.axis(id,1,bound(y,600,edgeY),600,edgeY);
        }
        boolean contains(float px,float py){
            float a=Math.abs(px-x),b=Math.abs(py-y),corner=r*style.round/100f;
            float pad=square(action)?3:Math.min(6,r*.2f);
            if(square(action)&&style.round==34)return a<=w+pad&&b<=h+pad;
            return Math.hypot(Math.max(0,a-w+corner),Math.max(0,b-h+corner))<=corner+pad;
        }
    }
    private void button(String action,float x,float y,float r){
        if(plan.keys.visible(action))buttons.add(new Button(action,action,x,y,r));
    }
    static float radius(String action){
        if(square(action))return KEY_RADIUS;
        if("lmb".equals(action)||"rmb".equals(action))return 40;
        if("drop".equals(action)||"inventory".equals(action))return 27;
        return 31;
    }

    ControlLayout(TouchLayouts.Plan plan,TouchLayouts.Plan handle,float width,Hotbar hotbar,
                  boolean playing,boolean left,boolean grid,boolean swap,boolean showSlots,boolean offhand){
        this.plan=plan;this.width=width;this.left=left;this.grid=grid;
        hasMove=playing&&plan.keys.visible(MOVE);
        // 大倍率下仍保证整个移动区可触及，不对十字键或摇杆单独拉伸某个轴。
        moveScale=Math.min(plan.keys.get(MOVE,MOVE).scale(),Math.min(width,600)/(2*(grid?GRID_EDGE:130)));
        moveEdge=(grid?GRID_EDGE:130)*moveScale;
        moveX=plan.x(MOVE,bound(grid?GRID_X:138,width,moveEdge),width,moveEdge,left);
        // 较窄的横屏给物品栏两侧的默认按钮留出底部空间。只按屏幕比例取初值，手动坐标仍优先。
        float gridY=width<=1200?Math.min(GRID_Y,565-radius("drop")-GRID_EDGE-6):GRID_Y;
        moveY=plan.axis(MOVE,1,bound(grid?gridY:425,600,moveEdge),600,moveEdge);
        handleX=handle.axis(SETTINGS,0,width-51,width,30);
        handleY=handle.axis(SETTINGS,1,139,600,30);
        for(int i=0;i<LEFT_ROW.length;i++){
            float offset=rowCenter(i,width);
            button(LEFT_ROW[i],offset,48,31);
            if(playing)button(RIGHT_ROW[i],-offset,48,31);
        }
        if(!playing){
            button("lmb",58,501,40);
            button("rmb",-58,501,40);
        }else{
            button("chat",48,124,31);
            button("command",124,124,31);
            float y=Math.min(565,600*(1-hotbar.height/2));
            // Hotbar.side already knows which side vanilla uses. Unmirror the fallback only.
            for(String id:new String[]{"inventory","drop"}){
                // 玩家移动过的背包和丢弃键使用固定位置。重置位置后才重新跟随物品栏并避开副手栏。
                if(plan.moved(id)){
                    // Button reads both saved axes. Never consult GUI scale or offhand while pinned.
                    button(id,width/2,300,radius(id));
                    continue;
                }
                float r=radius(id)*plan.keys.get(id,id).sx();
                button(id,mirror(hotbar.side(width,"inventory".equals(id),offhand,r,left)),y,radius(id));
            }
            if(!grid){
                float x=hasMove&&!plan.moved(MOVE)?stickSneakX(moveScale,plan.keys.get("sneak","sneak").sx()):286;
                button("sneak",x,485,KEY_RADIUS);
            }
            button("attack",-ACTION_X-STEP,ACTION_Y,KEY_RADIUS);
            button("use",-ACTION_X,ACTION_Y-STEP,KEY_RADIUS);
            if(plan.keys.visible(LayoutKeys.SIDE))buttons.add(new Button(LayoutKeys.SIDE,
                LayoutKeys.sideAction(grid,swap),-ACTION_X,ACTION_Y,KEY_RADIUS));
            if(showSlots)for(int i=0;i<9;i++){
                float slotX=width*(hotbar.left+(i+.5f)*hotbar.step);
                button(SLOTS[i],mirror(slotX),600*(1-hotbar.height/2),Math.min(width*hotbar.step,600*hotbar.height)*.43f);
            }
        }
        for(Map.Entry<String,String> e:plan.keys.added.entrySet())
            buttons.add(new Button(e.getKey(),e.getValue(),width/2,300,radius(e.getValue())));
    }

    // 按绘制轮廓判断重叠，不计入方便手指点击而额外扩大的热区。十字键和摇杆按整体计算。
    List<ControlBounds> bounds(){
        List<ControlBounds> bounds=new ArrayList<>();
        bounds.add(new ControlBounds(SETTINGS,handleX,handleY,30,18));
        if(hasMove){
            float r=grid?moveEdge:104*moveScale;
            bounds.add(new ControlBounds(MOVE,moveX,moveY,r,grid?0:r*plan.keys.get(MOVE,MOVE).round/100f));
        }
        for(Button b:buttons)bounds.add(new ControlBounds(b.id,b.x,b.y,b.w,b.h,b.r*b.style.round/100f));
        return bounds;
    }
    Set<String> conflicts(){
        List<ControlBounds> bounds=bounds();
        Set<String> ids=new LinkedHashSet<>();
        for(int i=0;i<bounds.size();i++)for(int j=0;j<i;j++){
            ControlBounds a=bounds.get(i),b=bounds.get(j);
            if(a.overlaps(b)){ids.add(b.id);ids.add(a.id);}
        }
        return ids;
    }
    // 吸附看可见边界，间距从 dp 换成布局单位后再计算。两个轴分别选最近候选。
    float[] snap(String id,float x,float y,boolean edges,boolean adjacent,float gap,float near){
        List<ControlBounds> items=bounds();
        ControlBounds key=null;
        for(ControlBounds b:items)if(b.id.equals(id))key=b;
        if(key==null)return new float[]{x,y};
        float ax=x,ay=y,dx=near,dy=near;
        if(edges){
            for(float v:new float[]{key.w+gap,width-key.w-gap})
                if(Math.abs(v-x)<dx){dx=Math.abs(v-x);ax=v;}
            for(float v:new float[]{key.h+gap,600-key.h-gap})
                if(Math.abs(v-y)<dy){dy=Math.abs(v-y);ay=v;}
        }
        if(adjacent)for(ControlBounds b:items){
            if(b==key||Math.abs(x-b.x)>key.w+b.w+gap+near||Math.abs(y-b.y)>key.h+b.h+gap+near)continue;
            float sx=b.w+key.w+gap,sy=b.h+key.h+gap;
            for(float v:new float[]{b.x-sx,b.x+sx,b.x})
                if(Math.abs(v-x)<dx){dx=Math.abs(v-x);ax=v;}
            for(float v:new float[]{b.y-sy,b.y+sy,b.y})
                if(Math.abs(v-y)<dy){dy=Math.abs(v-y);ay=v;}
        }
        return new float[]{ax,ay};
    }
}
