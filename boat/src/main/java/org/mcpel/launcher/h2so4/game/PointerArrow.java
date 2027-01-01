package org.mcpel.launcher.h2so4.game;

import android.graphics.*;

/** Vector drawn directly on the device canvas. The tip is the mouse hotspot. */
final class PointerArrow {
    private final Path arrow=new Path();
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    int color=Color.WHITE;
    private final LinearGradient face=new LinearGradient(0,0,12,27,
        new int[]{Color.WHITE,0xfff8fcff,0xffcfdfef},new float[]{0,.55f,1},Shader.TileMode.CLAMP);
    PointerArrow(){
        arrow.moveTo(0,0);arrow.lineTo(0,22);
        arrow.lineTo(5.45f,16.7f);arrow.lineTo(9.7f,26.6f);
        arrow.lineTo(14.1f,24.7f);arrow.lineTo(9.95f,15.2f);
        arrow.lineTo(17.65f,15.2f);arrow.close();
        ink.setStrokeJoin(Paint.Join.ROUND);
    }
    void tint(int rgb){color=rgb;}
    void draw(Canvas canvas,MenuPointer p,float scale){
        canvas.save();canvas.translate(p.x,p.y);
        canvas.scale(p.flipX(scale)?-scale:scale,p.flipY(scale)?-scale:scale);
        ink.setStyle(Paint.Style.FILL_AND_STROKE);ink.setStrokeWidth(2.6f);
        ink.setColor(0x44000000);
        canvas.save();canvas.translate(1,1.7f);canvas.drawPath(arrow,ink);canvas.restore();
        ink.setColor(Color.luminance(color)<.18f?Color.WHITE:0xff10151a);
        ink.setStrokeWidth(2.3f);canvas.drawPath(arrow,ink);
        ink.setStyle(Paint.Style.FILL);ink.setColor(color);
        if(color==Color.WHITE)ink.setShader(face);
        canvas.drawPath(arrow,ink);
        ink.setShader(null);canvas.restore();
    }
}
