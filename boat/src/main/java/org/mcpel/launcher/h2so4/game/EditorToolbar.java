package org.mcpel.launcher.h2so4.game;

import android.app.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import org.mcpel.launcher.h2so4.app.*;
import org.mcpel.launcher.h2so4.home.Glyph;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** Layout editor chrome, shared by the launcher and the live editor. */
final class EditorToolbar extends LinearLayout {
    static final int ICON=30;
    private static final int BUTTON_WIDTH=80,BUTTON_HEIGHT=64,GAP=4,END_WIDTH=48,ARROW_WIDTH=42;
    private final Activity host;
    private final BoatColors colors;
    private final LayoutKeys.Bar bar;
    private final Runnable changed;
    private final HorizontalScrollView scroll;
    private final View previous,next;
    private final LinearLayout items;
    private int pointer=-1;
    private float startX,startY,oldX,oldY;
    private boolean dragging;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}

    EditorToolbar(Activity host,BoatColors colors,LayoutKeys.Bar bar,Runnable changed){
        super(host);
        this.host=host;this.colors=colors;this.bar=bar;this.changed=changed;
        setPivotX(0);setPivotY(0);
        setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setLayoutDirection(LAYOUT_DIRECTION_LTR);
        GradientDrawable bg=new GradientDrawable();bg.setColor(colors.BG);bg.setCornerRadius(dp(28));
        setBackground(bg);setElevation(dp(4));setPadding(dp(4),dp(4),dp(4),dp(4));setClickable(true);
        // 把手和设置留在滚动区外，只有把手能拖动整条工具栏。
        View grip=new View(host){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas c){
                p.setColor(colors.MUTED);
                for(int x:new int[]{-4,4})for(int y=-8;y<=8;y+=8)
                    c.drawCircle(getWidth()/2f+dp(x),getHeight()/2f+dp(y),dp(2),p);
            }
        };
        grip.setContentDescription(get("tool_grip"));grip.setOnTouchListener(this::drag);
        addView(grip,dp(END_WIDTH),dp(BUTTON_HEIGHT));
        scroll=new HorizontalScrollView(host);scroll.setHorizontalScrollBarEnabled(false);
        scroll.setHorizontalFadingEdgeEnabled(true);scroll.setFadingEdgeLength(dp(10));
        items=new LinearLayout(host);scroll.addView(items,-2,-2);
        previous=arrow(-1);
        addView(scroll,new LinearLayout.LayoutParams(0,dp(BUTTON_HEIGHT),1));
        next=arrow(1);
        scroll.setOnScrollChangeListener((v,x,y,ox,oy)->updateArrows());
        Glyph tune=new Glyph(host,"tune",colors.ACC,ICON);
        FrameLayout settings=new FrameLayout(host);
        settings.addView(tune,new FrameLayout.LayoutParams(dp(ICON),dp(ICON),Gravity.CENTER));
        settings.setContentDescription(get("tool_settings"));settings.setOnClickListener(v->options());
        addView(settings,dp(END_WIDTH),dp(BUTTON_HEIGHT));
    }
    private View arrow(int direction){
        FrameLayout button=new FrameLayout(host);
        button.setContentDescription(get(direction<0?"tool_previous":"tool_next"));
        Glyph icon=new Glyph(host,"next",colors.ACC,26);
        if(direction<0)icon.setRotation(180);
        GradientDrawable bg=new GradientDrawable();bg.setColor(colors.TINT);bg.setCornerRadius(dp(18));
        icon.setBackground(bg);
        button.addView(icon,new FrameLayout.LayoutParams(dp(36),dp(36),Gravity.CENTER));
        button.setOnClickListener(v->{
            // 每次按完整按钮的宽度翻页。末页保留前一页的边缘，避免跳过中间选项。
            int step=dp(BUTTON_WIDTH)+dp(GAP);
            int page=Math.max(1,scroll.getWidth()/step);
            int first=direction>0?scroll.getScrollX()/step:(scroll.getScrollX()+step-1)/step;
            scroll.smoothScrollTo((first+direction*page)*step,0);
        });
        addView(button,dp(ARROW_WIDTH),dp(BUTTON_HEIGHT));
        return button;
    }
    private void updateArrows(){
        boolean left=scroll.canScrollHorizontally(-1),right=scroll.canScrollHorizontally(1);
        previous.setEnabled(left);previous.setAlpha(left?1f:.28f);
        next.setEnabled(right);next.setAlpha(right?1f:.28f);
    }
    void addTool(View tool){
        LayoutParams lp=new LayoutParams(dp(BUTTON_WIDTH),dp(BUTTON_HEIGHT));
        if(items.getChildCount()>0)lp.leftMargin=dp(GAP);
        items.addView(tool,lp);
    }
    void clearTools(){scroll.scrollTo(0,0);items.removeAllViews();}
    // 空白触摸由画板处理，不重启计时。拖动把手或按键时直接淡化，抬手不闪回亮态。
    private final Runnable idle=this::fade;
    void fade(){
        removeCallbacks(idle);animate().cancel();animate().alpha(.42f).setDuration(180).start();
    }
    private void wake(){
        removeCallbacks(idle);animate().cancel();setAlpha(1f);
    }
    protected void onAttachedToWindow(){super.onAttachedToWindow();postDelayed(idle,3000);}
    protected void onDetachedFromWindow(){removeCallbacks(idle);animate().cancel();super.onDetachedFromWindow();}
    public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            if(e.getX()>=getPaddingLeft()+dp(END_WIDTH))wake();
            else removeCallbacks(idle);
        }
        boolean consumed=super.dispatchTouchEvent(e);
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL)postDelayed(idle,3000);
        return consumed;
    }
    private int scalePercent(){return bar.scalePercent(getResources().getConfiguration().smallestScreenWidthDp>=600);}
    protected void onMeasure(int w,int h){
        // 宽度只调节可见范围。整体缩放交给 Android 的视图变换，图标、文字和触摸坐标一起缩放。
        float scale=scalePercent()/100f;
        setScaleX(scale);setScaleY(scale);
        // 只裁剪可视窗口，保留每个操作原来的触摸面积和字体。
        int count=items.getChildCount();
        int full=getPaddingLeft()+getPaddingRight()+2*dp(END_WIDTH)
                +count*dp(BUTTON_WIDTH)+Math.max(0,count-1)*dp(GAP);
        int available=Math.min(full,(int)(MeasureSpec.getSize(w)/scale));
        int minimum=getPaddingLeft()+getPaddingRight()+2*(dp(END_WIDTH)+dp(ARROW_WIDTH))+dp(BUTTON_WIDTH);
        int width=Math.min(available,Math.max(minimum,Math.round(available*bar.width/100f)));
        int arrows=width<full?VISIBLE:GONE;
        previous.setVisibility(arrows);next.setVisibility(arrows);
        super.onMeasure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),h);
    }
    protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);place();updateArrows();
    }
    private int travel(boolean horizontal){
        View parent=(View)getParent();
        return Math.max(0,horizontal?parent.getWidth()-Math.round(getWidth()*getScaleX())-2*getLeft():
                parent.getHeight()-Math.round(getHeight()*getScaleY())-2*getTop());
    }
    void place(){
        setTranslationX(bar.x*travel(true));setTranslationY(bar.y*travel(false));
    }
    private static float offset(float origin,float delta,int range){
        return range<=0?origin:Math.min(1f,Math.max(0f,origin+delta/range));
    }
    private boolean drag(View v,MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            pointer=e.getPointerId(0);dragging=false;
            startX=e.getRawX();startY=e.getRawY();oldX=bar.x;oldY=bar.y;
        }else if(action==MotionEvent.ACTION_CANCEL){
            if(pointer>=0){bar.x=oldX;bar.y=oldY;place();pointer=-1;}
        }else if(pointer>=0&&e.getPointerId(0)==pointer){
            float dx=e.getRawX()-startX,dy=e.getRawY()-startY;
            if(!dragging&&Math.hypot(dx,dy)>ViewConfiguration.get(host).getScaledTouchSlop()){
                dragging=true;fade();
            }
            if(dragging){
                bar.x=offset(oldX,dx,travel(true));bar.y=offset(oldY,dy,travel(false));place();
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP&&e.getActionIndex()==0){
                if(!dragging)wake();
                if(oldX!=bar.x||oldY!=bar.y)changed.run();
                pointer=-1;
            }
        }
        return true;
    }
    private void slider(LinearLayout body,boolean scale){
        String name=get(scale?"tool_scale":"tool_width");
        int min=scale?LayoutKeys.Bar.MIN_SCALE:LayoutKeys.Bar.MIN_WIDTH;
        int max=scale?LayoutKeys.Bar.MAX_SCALE:100;
        int initial=scale?scalePercent():bar.width;
        TextView label=new TextView(host);label.setTextColor(colors.FG);label.setTextSize(15);
        label.setText(name+"  "+initial+"%");body.addView(label,-1,-2);
        SeekBar seek=new SeekBar(host);seek.setMax(max-min);seek.setProgress(initial-min);
        seek.setThumbTintList(ColorStateList.valueOf(colors.ACC));seek.setProgressTintList(ColorStateList.valueOf(colors.ACC));
        seek.setContentDescription(name);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){wake();}
            public void onStopTrackingTouch(SeekBar s){postDelayed(idle,3000);}
            public void onProgressChanged(SeekBar s,int value,boolean user){
                if(scale)bar.scale=min+value;else bar.width=min+value;
                label.setText(name+"  "+(min+value)+"%");requestLayout();
            }
        });
        body.addView(seek,-1,dp(46));
    }
    private void options(){
        int width=bar.width,scale=bar.scale;
        LinearLayout body=new LinearLayout(host);body.setOrientation(VERTICAL);body.setPadding(dp(24),dp(12),dp(24),0);
        slider(body,true);slider(body,false);
        TextView hint=new TextView(host);hint.setText(get("tool_hint"));hint.setTextSize(13);hint.setTextColor(colors.MUTED);
        body.addView(hint,-1,-2);
        boolean[] accepted={false};
        AlertDialog dialog=BoatDialogs.builder(host).setTitle(get("tool_settings")).setView(DialogScroll.wrap(body))
            .setNegativeButton(get("msg_cancel"),null).setPositiveButton(get("msg_done"),(d,n)->{
                accepted[0]=true;
                if(width!=bar.width||scale!=bar.scale)changed.run();
            }).show();
        dialog.setOnDismissListener(d->{
            if(!accepted[0]){bar.width=width;bar.scale=scale;requestLayout();}
        });
    }
}
