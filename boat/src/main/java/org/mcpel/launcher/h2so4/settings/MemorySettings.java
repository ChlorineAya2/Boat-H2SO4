package org.mcpel.launcher.h2so4.settings;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.home.Home;

import android.app.ActivityManager;
import android.content.*;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.util.Locale;

/** All instances and both launch paths use the same settings. Only the home process reads preferences. */
public final class MemorySettings {
    public static final int PAGE=6;
    public static final String EXTRA="manualHeapMb";
    private static final String MODE="memory.manual", VALUE="memory.mb";
    public static int forLaunch(SharedPreferences prefs){
        return prefs.getBoolean(MODE,false)?prefs.getInt(VALUE,0):0;
    }
    public static HeapPolicy sample(Context context,VersionSpec spec){
        ActivityManager am=context.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        am.getMemoryInfo(info);
        return new HeapPolicy((int)(info.totalMem>>20),(int)(info.availMem>>20),
            (int)(info.threshold>>20),info.lowMemory,am.isLowRamDevice(),spec==null?17:spec.java);
    }

    private final Home ui;
    private final VersionSpec spec;
    private final LinearLayout list,manualControls;
    private final TextView auto,manual,value,caption,hint,apply,warning,available;
    private final View less,more;
    private final SeekBar slider;
    private final ProgressBar device;
    private HeapPolicy policy;
    private boolean fixed;
    private int chosen;

    public MemorySettings(Home home){
        ui=home;spec=ui.instances.configs.get(ui.selected);
        policy=sample(ui,spec);fixed=ui.prefs.getBoolean(MODE,false);
        chosen=policy.clamp(ui.prefs.getInt(VALUE,policy.recommended));
        list=ui.open(PAGE,Language.get("msg_game_memory"));ui.pad(list,20,12,20,20);
        LinearLayout head=ui.box(list,true,-1,-2);
        ui.weight(ui.text(head,Language.get("msg_allocation_mode"),19,40,ui.FG,true));
        TextView scope=ui.text(head,Language.get("msg_all_instances"),13,32,ui.MUTED,false);wrap(scope);
        ui.gap(list,0,10);

        LinearLayout strip=ui.box(list,true,-1,-2);
        strip.setBackground(ui.bg(ui.CARD,30));ui.pad(strip,4,4,4,4);
        auto=segment(strip,Language.get("msg_automatic"),false);manual=segment(strip,Language.get("msg_manual_371"),true);
        ui.gap(list,0,16);

        LinearLayout card=ui.box(list,false,-1,-2);
        card.setBackground(ui.bg(ui.CARD,26));ui.pad(card,18,18,18,16);
        caption=ui.text(card,"",14,24,ui.MUTED,false);
        LinearLayout number=ui.box(card,true,-1,-2);
        number.setGravity(Gravity.CENTER_VERTICAL);
        value=ui.text(number,"",40,61,ui.ACC,true);wrap(value);
        ui.gap(number,8,0);wrap(ui.text(number,"MB",18,44,ui.ACC,true));
        manualControls=ui.box(card,false,-1,-2);
        LinearLayout adjust=ui.box(manualControls,true,-1,-2);
        less=stepButton(adjust,false);
        slider=new SeekBar(ui);slider.setContentDescription(Language.get("msg_java_heap_limit_in_mb"));
        slider.setProgressTintList(ColorStateList.valueOf(ui.ACC));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(ui.TINT));
        slider.setThumbTintList(ColorStateList.valueOf(ui.ACC));slider.setSplitTrack(false);
        adjust.addView(slider,new LinearLayout.LayoutParams(0,ui.u(48),1));
        more=stepButton(adjust,true);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int progress,boolean user){
                if(user)change(HeapPolicy.MIN+progress*HeapPolicy.STEP);
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        ui.gap(manualControls,0,8);
        apply=ui.text(manualControls,"",14,48,ui.ACC,true);apply.setGravity(Gravity.CENTER);
        apply.setBackground(ui.ripple(ui.TINT,26));
        apply.setOnClickListener(v->change(policy.recommended));
        hint=ui.text(card,"",14,30,ui.MUTED,false);ui.pad(hint,0,8,0,0);
        warning=ui.text(card,"",14,30,ui.ERROR,false);ui.pad(warning,0,8,0,0);
        ui.gap(list,0,20);
        LinearLayout stats=ui.box(list,false,-1,-2);ui.pad(stats,4,0,4,0);
        LinearLayout labels=ui.box(stats,true,-1,-2);
        ui.weight(ui.text(labels,Language.get("msg_available_memory"),14,32,ui.FG,true));
        available=ui.text(labels,"",13,32,ui.MUTED,false);wrap(available);
        device=new ProgressBar(ui,null,android.R.attr.progressBarStyleHorizontal);
        device.setMax(1000);device.setProgressTintList(ColorStateList.valueOf(ui.ACC));
        device.setProgressBackgroundTintList(ColorStateList.valueOf(ui.CARD));
        stats.addView(device,-1,ui.u(12));
        TextView foot=ui.text(stats,Language.get("msg_changes_are_saved_automatically_and_apply_on"),13,40,ui.MUTED,false);
        ui.pad(foot,0,10,0,0);
        render();
    }
    void wrap(View v){v.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));}
    TextView segment(LinearLayout strip,String label,boolean manualMode){
        TextView button=ui.text(strip,label,15,48,ui.FG,true);
        ui.weight(button);button.setGravity(Gravity.CENTER);
        ui.press(button,label,()->{
            if(fixed==manualMode)return;
            updateSample();fixed=manualMode;
            SharedPreferences.Editor edit=ui.prefs.edit().putBoolean(MODE,fixed);
            if(fixed){
                chosen=policy.clamp(ui.prefs.getInt(VALUE,policy.recommended));
                edit.putInt(VALUE,chosen);
            }
            edit.apply();render();
        });
        return button;
    }
    void highlight(TextView t,boolean on){
        t.setSelected(on);t.setTextColor(on?ui.ON_ACC:ui.MUTED);
        t.setBackground(ui.ripple(on?ui.ACC:0,26));
    }
    View stepButton(LinearLayout row,boolean plus){
        TextView btn=ui.text(row,plus?"+":"−",24,48,ui.ACC,true);
        btn.setGravity(Gravity.CENTER);btn.setLayoutParams(new LinearLayout.LayoutParams(ui.u(48),ui.u(48)));
        btn.setBackground(ui.ripple(ui.BG,24));
        ui.press(btn,(plus?Language.get("msg_increase_375"):Language.get("msg_decrease_376"))+" 128 MB",()->change(chosen+(plus?1:-1)*HeapPolicy.STEP));
        return btn;
    }
    void updateSample(){policy=sample(ui,spec);}
    public void resume(){updateSample();chosen=policy.clamp(chosen);render();}
    void change(int mb){
        chosen=policy.clamp(mb);
        ui.prefs.edit().putInt(VALUE,chosen).apply();renderValue();
    }
    void renderValue(){
        int mb=fixed?chosen:policy.recommended;
        value.setText(String.valueOf(mb));
        slider.setProgress((chosen-HeapPolicy.MIN)/HeapPolicy.STEP);
        if(android.os.Build.VERSION.SDK_INT>=30)slider.setStateDescription(chosen+" MB");
        less.setEnabled(chosen>HeapPolicy.MIN);more.setEnabled(chosen<policy.limit);
        less.setAlpha(less.isEnabled()?1f:.35f);more.setAlpha(more.isEnabled()?1f:.35f);
        boolean same=chosen==policy.recommended;
        apply.setText((same?Language.get("msg_recommended_103"):Language.get("msg_use_recommended"))+policy.recommended+" MB");
        apply.setEnabled(!same);apply.setAlpha(same?.74f:1f);
        String problem=policy.pressure?Language.get("msg_low_available_memory_close_other_apps_first"):
            mb>policy.headroom?Language.get("msg_high_allocation_android_may_close_the_game"):
            fixed&&mb<Math.min(1024,policy.recommended)?Language.get("msg_low_allocation_may_cause_stuttering_or_startup"):"";
        warning.setText(problem);warning.setVisibility(problem.isEmpty()?View.GONE:View.VISIBLE);
    }
    void render(){
        highlight(auto,!fixed);highlight(manual,fixed);
        String version=spec==null?"":"  ·  "+spec.id;
        caption.setText(fixed?Language.get("msg_java_heap_limit"):Language.get("msg_estimated_limit")+version);
        slider.setMax((policy.limit-HeapPolicy.MIN)/HeapPolicy.STEP);
        manualControls.setVisibility(fixed?View.VISIBLE:View.GONE);
        hint.setText(fixed?Language.get("msg_128_mb_steps_up_to")+policy.limit+Language.get("msg_mb"):
            Language.get("msg_adjusts_the_java_heap_limit_on_each"));
        available.setText(String.format(Locale.ROOT,"%.1f GB / %.1f GB",policy.available/1024d,policy.total/1024d));
        device.setProgress((int)(1000L*policy.available/policy.total));
        renderValue();
    }
}
