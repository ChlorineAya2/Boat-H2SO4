package org.mcpel.launcher.h2so4.home;

import android.graphics.*;
import android.view.View;

public final class Glyph extends View {
    String icon;
    int tint;
    void color(int c){tint=c;invalidate();}
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int maxDp;
    public Glyph(android.content.Context home,String name,int color){this(home,name,color,24);}
    public Glyph(android.content.Context home,String name,int color,int maxDp){
        super(home);icon=name;tint=color;this.maxDp=maxDp;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void line(Canvas c,float... xy){
        Path a=new Path();a.moveTo(xy[0],xy[1]);
        for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);
        c.drawPath(a,p);
    }
    void rect(Canvas c,int x,int y,int a,int b){c.drawRoundRect(x,y,a,b,2,2,p);}
    protected void onDraw(Canvas c){
        float s=Math.min(Math.min(getWidth(),getHeight()),getResources().getDisplayMetrics().density*maxDp)/24;
        c.translate((getWidth()-24*s)/2,(getHeight()-24*s)/2);c.scale(s,s);
        p.setColor(tint);p.setStrokeWidth(1.85f);p.setStrokeJoin(Paint.Join.ROUND);p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);
        switch(icon){
        case "lens":c.drawCircle(10,10,7,p);line(c,15,15,21,21);line(c,7,10,13,10);line(c,10,7,10,13);break;
        case "contrast":c.drawCircle(12,12,9,p);p.setStyle(Paint.Style.FILL);c.drawArc(3,3,21,21,90,180,true,p);break;
        case "terminal":rect(c,2,4,22,20);line(c,6,9,9,12,6,15);line(c,12,15,17,15);break;
        case "cursor":line(c,4,3,20,12,13,13,17,20,14,22,10,15,5,20,4,3);break;
        case "crosshair":c.drawCircle(12,12,7,p);for(int i=0;i<4;i++){line(c,12,2,12,8);c.rotate(90,12,12);}break;
        case "shield":line(c,12,2,20,5,20,11,18,16,12,21,6,16,4,11,4,5,12,2);line(c,8,11,11,14,16,9);break;
        case "gyro":c.rotate(-28,12,12);c.drawOval(2,8,22,16,p);c.drawOval(8,2,16,22,p);p.setStyle(Paint.Style.FILL);c.drawCircle(12,12,1.5f,p);break;
        case "reflect":line(c,3,8,21,8,17,4);line(c,21,16,3,16,7,20);break;
        case "reset":c.drawArc(4,4,20,20,-155,300,false,p);line(c,4,3,4,9,10,9);break;
        case "multi":rect(c,7,3,21,17);line(c,3,7,3,21,17,21);line(c,10,10,13,13,18,7);break;
        case "add":line(c,5,12,19,12);line(c,12,5,12,19);break;
        case "back":line(c,20,12,4,12);line(c,11,5,4,12,11,19);break;
        case "next":line(c,9,6,15,12,9,18);break;
        case "java":rect(c,5,5,19,19);rect(c,9,9,15,15);for(int i=0;i<4;i++){line(c,9,2,9,5);line(c,15,2,15,5);c.rotate(90,12,12);}break;
        case "display":rect(c,2,4,22,17);line(c,12,17,12,21);line(c,7,21,17,21);break;
        case "up":line(c,5,15,12,8,19,15);break;
        case "eye":case "eyeOff":
            Path lens=new Path();lens.moveTo(2,12);lens.quadTo(12,-2,22,12);lens.quadTo(12,26,2,12);c.drawPath(lens,p);
            c.drawCircle(12,12,3,p);if(icon.equals("eyeOff"))line(c,3,3,21,21);break;
        case "code":line(c,7,7,2,12,7,17);line(c,17,7,22,12,17,17);line(c,14,4,10,20);break;
        case "menu":for(int i=6;i<=18;i+=6)c.drawLine(3,i,21,i,p);break;
        case "user":c.drawCircle(12,8,3.4f,p);c.drawArc(4,14,20,25,180,180,false,p);break;
        case "edit":line(c,4,16,16,4,20,8,8,20,4,20,4,16);line(c,13,7,17,11);break;
        case "log":rect(c,5,3,19,21);line(c,8,8,16,8);line(c,8,12,16,12);line(c,8,16,13,16);break;
        case "warning":line(c,12,3,22,20,2,20,12,3);line(c,12,9,12,13);line(c,12,16,12,16.3f);break;
        case "optimizationWarning":
            Path triangle=new Path();triangle.moveTo(12,2);triangle.lineTo(23,21);triangle.lineTo(1,21);triangle.close();
            p.setColor(0xffffd329);p.setStyle(Paint.Style.FILL);c.drawPath(triangle,p);
            p.setColor(Color.BLACK);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.65f);c.drawPath(triangle,p);
            p.setStrokeWidth(2.4f);line(c,12,9,12,13.5f);p.setStyle(Paint.Style.FILL);c.drawCircle(12,17,1.3f,p);break;
        case "language":c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);line(c,3,12,21,12);break;
        case "home":line(c,3,10,12,3,21,10,21,21,15,21,15,14,9,14,9,21,3,21,3,10);break;
        case "world":c.drawCircle(12,12,9,p);c.drawOval(8,3,16,21,p);line(c,3,12,21,12);line(c,5,7,19,7);line(c,5,17,19,17);break;
        case "data":c.drawOval(4,3,20,9,p);line(c,4,6,4,18);line(c,20,6,20,18);c.drawArc(4,9,20,15,0,180,false,p);c.drawArc(4,15,20,21,0,180,false,p);break;
        case "photo":rect(c,2,4,22,20);c.drawCircle(8,9,1.6f,p);line(c,3,18,9,12,12,15,16,10,22,16);break;
        case "feedback":line(c,3,4,21,4,21,17,8,17,3,21,3,4);line(c,7,9,17,9);line(c,7,13,13,13);break;
        case "cube":line(c,12,2,21,7,21,17,12,22,3,17,3,7,12,2);line(c,3,7,12,12,21,7);line(c,12,12,12,22);break;
        case "play":p.setStyle(Paint.Style.FILL_AND_STROKE);line(c,6,4,19,12,6,20,6,4);break;
        case "down":line(c,6,9,12,15,18,9);break;
        case "check":line(c,4,12,10,18,20,6);break;
        case "ok":c.drawCircle(12,12,9,p);line(c,8,12,11,15,16,9);break;
        case "layers":line(c,12,2,22,7,12,12,2,7,12,2);line(c,2,12,12,17,22,12);line(c,2,17,12,22,22,17);break;
        case "download":line(c,12,3,12,15);line(c,7,10,12,15,17,10);line(c,4,16,4,20,20,20,20,16);break;
        case "close":line(c,6,6,18,18);line(c,6,18,18,6);break;
        case "tune":for(int i=0;i<3;i++){int x=i==1?8:16,y=5+i*7;line(c,3,y,x-2,y);line(c,x+2,y,21,y);c.drawCircle(x,y,2,p);}break;
        case "folder":line(c,3,6,3,20,21,20,21,7,12,7,10,4,3,4,3,6);line(c,3,10,21,10);break;
        case "unknown":
            c.drawCircle(12,12,9,p);Path q=new Path();q.moveTo(9,9);
            q.cubicTo(9,5,15,5,15,9);q.cubicTo(15,11.5f,12,11,12,13.5f);
            c.drawPath(q,p);c.drawPoint(12,17,p);break;
        case "trash":line(c,4,6,20,6);line(c,9,3,15,3);line(c,6,6,7,21,17,21,18,6);line(c,10,10,10,17);line(c,14,10,14,17);break;
        case "disc":
            c.drawCircle(12,12,9,p);c.drawCircle(12,12,2,p);
            c.drawArc(6,6,18,18,195,58,false,p);c.drawArc(6,6,18,18,15,58,false,p);break;
        case "mods":rect(c,3,3,10,10);rect(c,3,14,10,21);rect(c,14,14,21,21);line(c,17.5f,3,17.5f,10);line(c,14,6.5f,21,6.5f);break;
        case "game":rect(c,2,6,22,18);line(c,6,12,10,12);line(c,8,10,8,14);p.setStyle(Paint.Style.FILL);c.drawCircle(15,13,1.2f,p);c.drawCircle(18,10,1.2f,p);break;
        case "settings":c.drawCircle(12,12,7.5f,p);c.drawCircle(12,12,3,p);for(int i=0;i<8;i++){line(c,12,2,12,4);c.rotate(45,12,12);}break;
        }
    }
}
