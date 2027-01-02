package org.mcpel.launcher.h2so4.app;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;

/** Use the launcher palette for message, list and form dialogs in both processes. */
public final class BoatDialogs {
    private BoatDialogs(){}
    public static AlertDialog.Builder builder(Context context){
        BoatColors c=new BoatColors(context);
        return new AlertDialog.Builder(context,c.dark?android.R.style.Theme_Material_Dialog_Alert:
            android.R.style.Theme_Material_Light_Dialog_Alert){
            @Override public AlertDialog create(){
                AlertDialog dialog=super.create();
                dialog.setCanceledOnTouchOutside(false);
                return dialog;
            }
            @Override public AlertDialog show(){
                AlertDialog d=create();
                Window w=d.getWindow();
                w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
                float dp=context.getResources().getDisplayMetrics().density;
                w.setBackgroundDrawable(new InsetDrawable(round(c.BG,28*dp),Math.round(10*dp)));
                w.setDimAmount(.46f);
                d.show();
                TextView message=d.findViewById(android.R.id.message);
                if(message!=null){message.setTextColor(c.FG);message.setTextSize(15);}
                ListView list=d.getListView();
                if(list!=null){
                    list.setDivider(null);
                    list.setOnScrollListener(new AbsListView.OnScrollListener(){
                        public void onScrollStateChanged(AbsListView v,int state){}
                        public void onScroll(AbsListView v,int first,int count,int total){
                            for(int i=0;i<v.getChildCount();i++)styleItem(v.getChildAt(i),c);
                        }
                    });
                }
                for(int k=-3;k<=-1;k++){
                    Button b=d.getButton(k);if(b==null)continue;
                    b.setAllCaps(false);b.setTextColor(c.ACC);
                    b.setBackground(new RippleDrawable(ColorStateList.valueOf((c.ACC&0xffffff)|0x22000000),
                        round(k==AlertDialog.BUTTON_POSITIVE?c.TINT:Color.TRANSPARENT,24*dp),round(Color.WHITE,24*dp)));
                    int pad=Math.round(14*dp);b.setPadding(pad,0,pad,0);
                }
                return d;
            }
        };
    }
    private static void styleItem(View v,BoatColors c){
        if(v instanceof TextView)((TextView)v).setTextColor(c.FG);
        if(v instanceof CheckedTextView){
            CheckedTextView t=(CheckedTextView)v;
            t.setCheckMarkTintList(ColorStateList.valueOf(c.ACC));
            t.setCompoundDrawableTintList(ColorStateList.valueOf(c.ACC));
        }
    }
    // 可聚焦的 PopupWindow 也会收到窗口外的按下事件，单独禁用 outsideTouchable 仍可能关闭。
    public static void keepOpen(PopupWindow popup){
        popup.setOutsideTouchable(false);
        popup.setTouchInterceptor((v,event)->event.getActionMasked()==MotionEvent.ACTION_OUTSIDE||
            event.getActionMasked()==MotionEvent.ACTION_DOWN&&(event.getX()<0||event.getY()<0||
                event.getX()>=v.getWidth()||event.getY()>=v.getHeight()));
    }
    public static void choices(View anchor,java.util.List<String> names,int checked,java.util.function.IntConsumer select){
        Context ctx=anchor.getContext();
        BoatColors c=new BoatColors(ctx);
        float dp=ctx.getResources().getDisplayMetrics().density;
        LinearLayout rows=new LinearLayout(ctx);rows.setOrientation(LinearLayout.VERTICAL);
        int gap=Math.round(6*dp);rows.setPadding(gap,gap,gap,gap);
        PopupWindow popup=new PopupWindow(DialogScroll.wrap(rows),-2,-2,true);
        popup.setBackgroundDrawable(round(c.BG,22*dp));
        popup.setElevation(8*dp);keepOpen(popup);
        for(int i=0;i<names.size();i++){
            final int index=i;
            TextView t=new TextView(ctx);t.setText((i==checked?"✓  ":"")+names.get(i));
            t.setTextColor(i==checked?c.ACC:c.FG);t.setTextSize(15);
            t.setGravity(Gravity.CENTER_VERTICAL);
            t.setMinWidth(Math.round(156*dp));t.setMinHeight(Math.round(48*dp));
            t.setPadding(3*gap,gap,3*gap,gap);
            t.setBackground(new RippleDrawable(ColorStateList.valueOf(0x23000000),
                round(i==checked?c.TINT:Color.TRANSPARENT,17*dp),round(Color.WHITE,17*dp)));
            t.setOnClickListener(view->{popup.dismiss();select.accept(index);});
            rows.addView(t,-1,-2);
        }
        popup.showAsDropDown(anchor,0,0,Gravity.END);
    }
    private static GradientDrawable round(int color,float radius){
        GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(radius);return shape;
    }
}
