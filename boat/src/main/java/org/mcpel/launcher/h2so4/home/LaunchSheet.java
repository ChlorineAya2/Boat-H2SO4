package org.mcpel.launcher.h2so4.home;

import org.mcpel.launcher.h2so4.app.Language;

import android.animation.ValueAnimator;
import android.graphics.Rect;
import android.view.*;
import android.widget.*;
import android.view.animation.DecelerateInterpolator;

/** The wallpaper and expanded content keep their measured size throughout a drag. */
final class LaunchSheet extends FrameLayout {
    private static final String COLLAPSED="folded";
    final Home home;
    final ScrollView info;
    final FrameLayout grip,expand;
    final Glyph foldedWarning;
    final int slop;
    float fraction,origin,downX,downY;
    int travel;
    float foldOffset;
    boolean dragging,folded;
    VelocityTracker samples;
    ValueAnimator animator;
    final Rect clip=new Rect();

    LaunchSheet(Home h){
        super(h);home=h;slop=ViewConfiguration.get(h).getScaledTouchSlop();
        folded=h.prefs.getBoolean(COLLAPSED,false);
        fraction=folded?1f:0f;
        setClickable(true);
        addView(h.glass=h.art.glass(),-1,-1);
        h.deck=h.box(null,false,-1,-2);
        h.deck.setGravity(Gravity.CENTER_HORIZONTAL);
        addView(h.deck,-1,-2);
        grip=new FrameLayout(h);
        h.deck.addView(grip,-1,h.u(36));
        View bar=new View(h);bar.setBackground(h.bg(h.MUTED,4));bar.setAlpha(.6f);
        grip.addView(bar,new LayoutParams(h.u(42),h.u(5),Gravity.CENTER));
        h.press(grip,Language.get("sheet14"),()->settle(!folded));
        expand=new FrameLayout(h);
        addView(expand,new LayoutParams(-1,h.u(48),Gravity.TOP));
        LinearLayout hint=h.box(null,true,-2,-2);
        hint.setBackground(h.bg(0xad14202b,18));h.pad(hint,11,0,13,0);
        h.glyph(hint,"up",0xffffffff,19);h.gap(hint,4,0);
        h.text(hint,Language.get("swipe_up"),12,29,0xffffffff,true).setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        expand.addView(hint,new LayoutParams(-2,-2,Gravity.CENTER));
        // 警告与展开提示共用一行，横屏时随提示移到启动按钮下方，点击图标不触发展开。
        foldedWarning=h.warningIcon();
        LayoutParams badge=new LayoutParams(h.u(48),h.u(48),Gravity.RIGHT|Gravity.CENTER_VERTICAL);
        badge.rightMargin=h.u(22);
        expand.addView(foldedWarning,badge);
        h.press(expand,Language.get("swipe_up"),()->settle(false));
        info=new ScrollView(h);info.setVerticalScrollBarEnabled(false);
        h.deck.addView(info,new LinearLayout.LayoutParams(-1,-2,1));
        h.body=h.box(null,false,-1,-2);
        h.pad(h.body,22,0,22,0);
        info.addView(h.body,new LayoutParams(-1,-2,Gravity.CENTER_HORIZONTAL));
    }

    @Override protected void onMeasure(int width,int height){
        int gutter=Math.max(0,(MeasureSpec.getSize(width)-home.u(510))/2);
        home.deck.setPadding(gutter,0,gutter,0);
        int max=Math.max(home.u(145),MeasureSpec.getSize(height)-home.u(home.tablet?16:72));
        home.deck.measure(width,MeasureSpec.makeMeasureSpec(max,MeasureSpec.AT_MOST));
        int h=home.deck.getMeasuredHeight();
        expand.measure(width,MeasureSpec.makeMeasureSpec(home.u(48),MeasureSpec.EXACTLY));
        home.glass.measure(width,MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
        setMeasuredDimension(MeasureSpec.getSize(width),h);
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);
        travel=Math.max(1,getHeight()-home.start.getHeight()-home.u(64));
        // 横屏时按钮中心与岛屿共用同一条水平线。手势行程仍按抽屉高度计算，避免短距离误触。
        float top=((View)getParent()).getTop()+getTop();
        foldOffset=home.wide?home.art.islandCenterY()-top-home.u(48)-home.start.getHeight()/2f:travel;
        position(fraction);
    }
    void position(float f){
        // 展开为 0，收起为 1。拖动只平移抽屉和内部控件，背景始终按整屏绘制，避免岛屿随抽屉上下跳动。
        fraction=Math.max(0,Math.min(1,f));
        setTranslationY(foldOffset*fraction);
        home.glass.invalidate();
        float fade=Math.max(0,1-fraction*1.6f);
        grip.setAlpha(fade);info.setAlpha(fade);
        home.glass.setAlpha(Math.min(1,(1-fraction)*3));
        float offset=(home.u(48)-home.start.getTop())*fraction;
        home.start.setTranslationY(offset);
        clip.set(0,0,info.getWidth(),Math.max(0,info.getHeight()+Math.round(offset)));
        info.setClipBounds(clip);
        home.quick.setAlpha(fade*(home.quick.isEnabled()?1:.5f));
        float subtitle=Math.max(0,(fraction-.55f)/.45f);
        home.folderCaption.setAlpha(subtitle);
        // 只有平板横屏把手势提示放在启动按钮下方，点击区域与提示一起移动。
        expand.setTranslationY(home.wide?home.start.getBottom()+offset:0);
        expand.setVisibility(fraction>.7f?VISIBLE:INVISIBLE);
        expand.setAlpha(Math.max(0,(fraction-.7f)/.3f));
        home.playTitle.setTranslationY(home.folderCaption.getHeight()*.5f*(1-subtitle));
        int visibility=fraction>=.999f?INVISIBLE:VISIBLE;
        info.setVisibility(visibility);grip.setVisibility(visibility);
        if(home.quick.getVisibility()!=GONE)home.quick.setVisibility(visibility);
    }
    void settle(boolean collapse){
        if(animator!=null)animator.cancel();
        if(folded!=collapse){
            folded=collapse;
            home.prefs.edit().putBoolean(COLLAPSED,folded).apply();
        }
        float target=collapse?1:0;
        if(fraction==target){position(target);return;}
        animator=ValueAnimator.ofFloat(fraction,target);
        animator.setDuration(140+(long)(130*Math.abs(fraction-target)));
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(a->position((Float)a.getAnimatedValue()));
        animator.start();
    }
    void resetTracker(){
        if(samples!=null){samples.recycle();samples=null;}
        dragging=false;
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int type=event.getActionMasked();
        if(type==MotionEvent.ACTION_DOWN){
            if(fraction>=.999f){
                float y=event.getY()-(home.wide?home.u(48):0);
                if(y<0||y>home.u(48)+home.start.getHeight())return false;
            }
            resetTracker();samples=VelocityTracker.obtain();
            downX=event.getRawX();downY=event.getRawY();origin=fraction;
        }
        if(samples!=null){
            // Local Y changes with translation. Keep velocity in screen coordinates.
            MotionEvent raw=MotionEvent.obtain(event);
            raw.offsetLocation(event.getRawX()-event.getX(),event.getRawY()-event.getY());
            samples.addMovement(raw);raw.recycle();
        }
        boolean result=super.dispatchTouchEvent(event);
        if(type==MotionEvent.ACTION_CANCEL||type==MotionEvent.ACTION_UP)resetTracker();
        return result;
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE)return beginDrag(e);
        return false;
    }
    boolean beginDrag(MotionEvent e){
        if(dragging)return true;
        float dy=e.getRawY()-downY;
        if(Math.abs(dy)<slop||Math.abs(dy)<Math.abs(e.getRawX()-downX))return false;
        if(origin==0&&e.getY()>=info.getTop()&&e.getY()<info.getBottom()&&info.canScrollVertically(dy>0?-1:1))return false;
        if(animator!=null)animator.cancel();
        dragging=true;
        position(origin+dy/travel);
        return true;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
        case MotionEvent.ACTION_MOVE:
            if(beginDrag(e))position(origin+(e.getRawY()-downY)/travel);
            break;
        case MotionEvent.ACTION_CANCEL:
            if(dragging)settle(folded);
            break;
        case MotionEvent.ACTION_UP:
            if(dragging){
                float velocity=0;
                if(samples!=null){
                    samples.computeCurrentVelocity(1000);velocity=samples.getYVelocity();
                }
                settle(Math.abs(velocity)>home.u(480)?velocity>0:fraction>=.5f);
            }else if(folded&&e.getActionMasked()==MotionEvent.ACTION_UP)settle(false);
            break;
        }
        return true;
    }
    @Override protected void onDetachedFromWindow(){
        if(animator!=null)animator.cancel();
        resetTracker();super.onDetachedFromWindow();
    }
}
