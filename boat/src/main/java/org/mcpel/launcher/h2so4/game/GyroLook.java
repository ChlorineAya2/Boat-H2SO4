package org.mcpel.launcher.h2so4.game;

import android.hardware.*;
import android.view.Display;

// 只在游戏捕获鼠标且窗口有焦点时订阅陀螺仪。重新启用时丢掉首帧，避免把暂停时长算进旋转。
final class GyroLook implements SensorEventListener {
    private final TouchPad pad;
    private final SensorManager manager;
    private final Sensor gyro;
    private final TouchControls.GyroMotion motion=new TouchControls.GyroMotion();
    private boolean active;
    private long last;
    GyroLook(TouchPad pad){
        this.pad=pad;
        manager=pad.getContext().getSystemService(SensorManager.class);
        gyro=manager==null?null:manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
    }
    boolean available(){return gyro!=null;}
    void enable(boolean on){
        if(!available()||active==on)return;
        last=0;
        if(on)active=manager.registerListener(this,gyro,SensorManager.SENSOR_DELAY_GAME);
        else{manager.unregisterListener(this);active=false;}
    }
    public void onAccuracyChanged(Sensor sensor,int accuracy){}
    public void onSensorChanged(SensorEvent e){
        if(!active||!pad.playing||!pad.cursor.grabbed||!pad.hasWindowFocus()||!pad.isShown()){last=0;return;}
        float dt=(e.timestamp-last)*1e-9f;last=e.timestamp;
        Display display=pad.getDisplay();
        if(dt<=0||dt>.1f||display==null)return;
        motion.map(display.getRotation(),e.values[0],e.values[1],dt*3.82f*pad.settings.sensitivity,
            pad.settings.reverseX,pad.settings.reverseY);
        pad.lookBy(motion.dx,motion.dy);
    }
}
