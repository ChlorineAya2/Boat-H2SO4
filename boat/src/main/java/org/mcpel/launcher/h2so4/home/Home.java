package org.mcpel.launcher.h2so4.home;

import org.mcpel.launcher.h2so4.account.AccountPanel;
import org.mcpel.launcher.h2so4.account.AccountProvider;
import org.mcpel.launcher.h2so4.account.AuthFlow;
import org.mcpel.launcher.h2so4.account.Players;
import org.mcpel.launcher.h2so4.account.SessionVault;
import org.mcpel.launcher.h2so4.account.UserSheet;
import org.mcpel.launcher.h2so4.app.AppVersion;
import org.mcpel.launcher.h2so4.app.BoatApp;
import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.LaunchHost;
import org.mcpel.launcher.h2so4.content.ContentImport;
import org.mcpel.launcher.h2so4.content.ContentPage;
import org.mcpel.launcher.h2so4.content.OnlinePage;
import org.mcpel.launcher.h2so4.content.InstanceWarnings;
import org.mcpel.launcher.h2so4.download.MusicRepair;
import org.mcpel.launcher.h2so4.game.Menu;
import org.mcpel.launcher.h2so4.game.LayoutPage;
import org.mcpel.launcher.h2so4.files.InstanceDocuments;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.instance.InstanceRuntime;
import org.mcpel.launcher.h2so4.instance.InstanceViews;
import org.mcpel.launcher.h2so4.instance.Instances;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.LoaderExport;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.report.LogPages;
import org.mcpel.launcher.h2so4.report.Reports;
import org.mcpel.launcher.h2so4.runtime.RuntimeDepot;
import org.mcpel.launcher.h2so4.settings.DisplaySettings;
import org.mcpel.launcher.h2so4.settings.MemorySettings;
import org.mcpel.launcher.h2so4.settings.Resolution;

import static org.mcpel.launcher.h2so4.game.VersionSpec.*;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.content.res.*;
import android.graphics.*;
import android.graphics.drawable.*;
import java.io.*;

public class Home extends Activity {
    public int FG,MUTED,BG,ACC,ON_ACC,TINT,CARD,ERROR,sky;
    public boolean dark;
    public String selected;
    public Instances instances;
    final LayoutPage layouts=new LayoutPage(this);
    public final LoaderExport loaderExport=new LoaderExport(this);
    public ContentPage contentPage;
    public OnlinePage onlinePage;
    public SharedPreferences prefs;
    public SessionVault vault;
    AccountPanel panel;
    public Players users;
    TextView welcome,versionTitle;
    public LogPages logs;
    public RuntimeDepot depot;
    public void saveUser(){prefs.edit().putString("players",users.encode()).apply();refresh();instances.scanCopies();}
    public boolean layoutList;
    public void refreshInstanceLists(){
        refresh();
        if(sheet==2)versions();
        if(sheet==4){if(layoutList)layouts.instances();else instances.manage();}
    }
    public String playerId(){
        AuthFlow.Result auth=AccountProvider.current();
        return users.online&&auth!=null?auth.id:users.selected;
    }
    void bedrock(View anchor){
        TextView bubble=new TextView(this);bubble.setText(Language.get("msg_launch_bedrock_edition"));bubble.setTextSize(16);
        bubble.setTextColor(ON_ACC);bubble.setGravity(Gravity.CENTER);pad(bubble,24,14,24,14);
        bubble.setBackground(ripple(ACC,23));
        PopupWindow pop=new PopupWindow(bubble,-2,-2,true);
        pop.setBackgroundDrawable(bg(0,24));org.mcpel.launcher.h2so4.app.BoatDialogs.keepOpen(pop);pop.setElevation(u(8));
        pop.setAnimationStyle(android.R.style.Animation_Dialog);
        bubble.setOnClickListener(v->{
            pop.dismiss();
            try{
                Intent app=getPackageManager().getLaunchIntentForPackage("com.mojang.minecraftpe");
                if(app!=null){startActivity(app);return;}
            }catch(ActivityNotFoundException|SecurityException ignored){}
            instances.show(instances.dialog(Language.get("msg_bedrock_edition_not_found")).setMessage(Language.get("msg_could_not_open_minecraft_bedrock_edition_check")).setPositiveButton(Language.get("msg_ok"),null));
        });
        pop.showAsDropDown(anchor,0,u(4));
    }
    protected void attachBaseContext(Context base){super.attachBaseContext(BoatApp.local(base));}

    public MemorySettings memoryPage;
    public FrameLayout root,overlay;
    LinearLayout page,start,deck,body,playTitle;
    SkyView art;View glass;public Wallpaper wall;
    LaunchSheet launchSheet;
    Glyph menu,eye,profile;
    ImageView instanceIcon;
    LinearLayout top;
    FrameLayout avatar;
    TextView folderCaption;
    boolean hidden,lightStatus;
    boolean tablet,landscape,wide;
    int sheetWidth,sideSpace;
    int inset;
    void statusIcons(boolean light){
        int flags=View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
        if(light)flags|=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if(!dark)flags|=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
    void contrast(boolean statusBright,boolean topBright){
        lightStatus=statusBright;
        if(overlay==null)statusIcons(lightStatus);
        int ink=topBright?0xff14202b:Color.WHITE;
        welcome.setTextColor(ink);
        welcome.setShadowLayer(u(2),0,0,topBright?0x66ffffff:0x88000000);
        menu.color(ink);eye.color(ink);profile.color(ink);
        profile.setBackground(bg(topBright?0x85ffffff:0x55000000,22));
    }
    void toggleHome(){
        hidden=!hidden;
        eye.icon=hidden?"eyeOff":"eye";eye.invalidate();
        String hint=Language.get(hidden?"show_home":"hide_home");
        eye.setContentDescription(hint);eye.setTooltipText(hint);
        for(View child:new View[]{menu,welcome,avatar,launchSheet}){
            child.animate().cancel();
            if(!hidden)child.setVisibility(View.VISIBLE);
            child.animate().alpha(hidden?0:1).setDuration(185).withEndAction(()->{
                if(hidden)child.setVisibility(View.INVISIBLE);
            }).start();
        }
    }
    TextView mode,number,details,cache,action,quick,javaChoice,rendererChoice;
    Glyph warning;
    AlertDialog warningDialog;
    Glyph warningIcon(){
        Glyph icon=new Glyph(this,"warning",ACC,29);
        icon.setBackground(ripple(0,24));icon.setVisibility(View.GONE);
        return icon;
    }
    final java.util.concurrent.ExecutorService warningWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    java.util.concurrent.Future<?> warningTask;
    int warningGeneration;
    void refreshWarnings(Profiles.Profile instance){
        int generation=++warningGeneration;
        if(warningTask!=null)warningTask.cancel(true);
        if(warningDialog!=null)warningDialog.dismiss();
        warning.setVisibility(View.GONE);
        launchSheet.foldedWarning.setVisibility(View.GONE);
        if(instance==null||isDestroyed()||isFinishing())return;
        String player=playerId();
        // 只扫描当前玩家的当前实例。切换实例后，旧任务不能再向首页写入提示。
        warningTask=warningWorker.submit(()->{
            InstanceWarnings result;
            try{result=InstanceWarnings.collect(Profiles.gameDir(getFilesDir(),player,instance),instance);}
            catch(IOException failure){return;}
            runOnUiThread(()->{
                if(generation!=warningGeneration||isDestroyed()||isFinishing()||!instance.key.equals(selected)
                    ||!player.equals(playerId())||result.messages.isEmpty())return;
                for(Glyph icon:new Glyph[]{warning,launchSheet.foldedWarning}){
                    // 多种提醒共用弹窗，仅检测到优化模组时使用黑边黄底警告。
                    icon.icon=result.hasOptimizationMods?"optimizationWarning":"warning";
                    icon.invalidate();
                    press(icon,Language.get("instance_warnings"),()->showWarnings(result.messages));
                    icon.setVisibility(View.VISIBLE);
                }
            });
        });
    }
    void showWarnings(java.util.List<String> messages){
        if(instances.busy())return;
        LinearLayout rows=box(null,false,-1,-2);pad(rows,24,12,24,12);
        for(String message:messages){
            if(rows.getChildCount()>0)instances.divide(rows);
            pad(text(rows,message,15,26,FG,false),0,6,0,6);
        }
        warningDialog=instances.show(instances.dialog(Language.get("instance_warnings"))
            .setView(org.mcpel.launcher.h2so4.app.DialogScroll.wrap(rows))
            .setPositiveButton(Language.get("msg_ok"),null));
        warningDialog.setOnDismissListener(d->{if(warningDialog==d)warningDialog=null;});
    }
    LinearLayout versionSelector;
    float unit;
    public int u(float d){return Math.round(unit*d);}
    void palette(){
        org.mcpel.launcher.h2so4.app.BoatColors colors=new org.mcpel.launcher.h2so4.app.BoatColors(this);
        dark=colors.dark;sky=colors.sky;FG=colors.FG;MUTED=colors.MUTED;BG=colors.BG;ACC=colors.ACC;
        ON_ACC=colors.ON_ACC;TINT=colors.TINT;CARD=colors.CARD;ERROR=colors.ERROR;
    }
    public GradientDrawable bg(int color,int radius){
        GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(u(radius));return b;
    }
    GradientDrawable bottomSheetBackground(){
        GradientDrawable b=bg(BG,0);float v=u(32);
        b.setCornerRadii(new float[]{v,v,v,v,0,0,0,0});return b;
    }
    public RippleDrawable ripple(int color,int radius){
        return new RippleDrawable(ColorStateList.valueOf(dark?0x30ffffff:0x20003124),bg(color,radius),bg(Color.WHITE,radius));
    }
    public void pad(View v,int a,int b,int c,int d){v.setPadding(u(a),u(b),u(c),u(d));}
    public TextView text(LinearLayout parent,String str,int size,int height,int color,boolean medium){
        TextView t=new TextView(this);t.setText(str);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);
        if(medium)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setMinHeight(u(height));parent.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
    }
    public void weight(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    public LinearLayout box(LinearLayout parent,boolean row,int width,int height){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
        if(row)l.setGravity(Gravity.CENTER_VERTICAL);
        if(parent!=null)parent.addView(l,new LinearLayout.LayoutParams(width>0?u(width):width,height>0?u(height):height));return l;
    }
    public void gap(LinearLayout p,int width,int height){p.addView(new Space(this),u(width),u(height));}
    public Glyph glyph(LinearLayout p,String icon,int color,int size){
        Glyph g=new Glyph(this,icon,color);p.addView(g,u(size),u(size));return g;
    }
    public void press(View v,String name,Runnable click){
        v.setContentDescription(name);v.setFocusable(true);v.setOnClickListener(x->click.run());
        if(v instanceof Glyph)v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    public void accounts(Runnable after){
        if(!Players.MICROSOFT_ENABLED)return;
        if(panel==null||panel.closed)panel=new AccountPanel(this,after);
    }
    public void persist(){prefs.edit().putString("instance",selected).apply();}
    private TextView runtimeChoice(LinearLayout row,boolean javaPicker){
        TextView label=text(row,"",13,48,ACC,true);
        weight(label);label.setGravity(Gravity.CENTER);label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        pad(label,3,2,3,2);label.setBackground(ripple(0,14));
        label.setFocusable(true);label.setOnClickListener(v->instances.homePicker(javaPicker));
        return label;
    }
    public void refresh(){
        if(users.online&&AccountProvider.active==null&&!vault.has())users.online=false;
        AuthFlow.Result login=users.online?AccountProvider.current():null;
        welcome.setText(Language.get("msg_welcome")+(!users.online?users.name():login==null?Language.get("msg_microsoft_account"):login.name));
        mode.setText(!users.online?Language.get("msg_offline"):login!=null?Language.get("msg_signed_in"):vault.has()?Language.get("msg_saved_account"):Language.get("msg_expired"));
        VersionSpec spec=instances.configs.get(selected);
        Profiles.Profile current=instances.profile(selected);
        refreshWarnings(spec==null?null:current);
        java.util.List<Loaders.Choice> parts=current==null?java.util.Collections.emptyList():instances.visibleParts(current);
        instanceIcon.setImageResource(instances.views.badge(InstanceViews.badgeName(spec,parts)));
        folderCaption.setText(selected==null?Language.get("no_game_version"):instances.folder(selected));
        quick.setVisibility(spec==null?View.GONE:launchSheet.fraction>=.999f?View.INVISIBLE:View.VISIBLE);
        details.setVisibility(spec==null?View.VISIBLE:View.GONE);
        javaChoice.setVisibility(spec==null?View.GONE:View.VISIBLE);
        rendererChoice.setVisibility(spec==null?View.GONE:View.VISIBLE);
        if(spec==null){
            boolean empty=selected==null;
            versionTitle.setText(empty?Language.get("msg_select_version"):Language.get("msg_repair_needed"));number.setText(empty?Language.get("msg_add_instance"):instances.folder(selected));
            details.setText(empty?Language.get("msg_install_a_game_in_instances"):Language.get("msg_version_unavailable"));cache.setText("");
            action.setText(empty?Language.get("msg_install_game"):Language.get("msg_repair_instance"));start.setContentDescription(action.getText());
            start.setOnClickListener(v->{if(empty)instances.manage();else instances.recover(selected);});return;
        }
        InstanceRuntime runtime=instances.runtime(selected);
        int j=runtime.java,r=runtime.renderer;
        boolean ok=spec.supports(j,r);
        boolean resume=users.online&&login==null&&vault.has();
        boolean expired=users.online&&login==null&&!resume;
        boolean local=new File(getFilesDir(),"versions/"+spec.id+"/"+spec.id+".jar").isFile();
        number.setText(instances.folder(selected));
        String description=Loaders.label(current.base,parts);
        versionTitle.setText(description+(current.parts.isEmpty()?Language.get("msg_vanilla"):""));
        versionSelector.setContentDescription(Language.get("msg_select_game_version_current")+current.folder+Language.get("msg_separator_165")+description);
        javaChoice.setText(runtime.label(true)+" ▾");
        rendererChoice.setText(runtime.label(false)+(spec.sdl?"":" ▾"));
        rendererChoice.setEnabled(!spec.sdl);
        rendererChoice.setTextColor(spec.sdl?MUTED:ACC);
        cache.setText(local?Language.get("msg_installed"):Language.get("msg_repair_needed"));
        action.setText(!ok?Language.get("msg_check_runtime_settings"):expired?Language.get("msg_sign_in_again"):resume?Language.get("msg_refresh_and_play"):Language.get("msg_play"));
        start.setContentDescription(action.getText()+" "+instances.folder(selected)+Language.get("msg_separator_165")+mode.getText()+Language.get("msg_verify_files_before_launch"));
        quick.setEnabled(ok);launchSheet.position(launchSheet.fraction);
        View.OnClickListener launchClick=v->{
            if(!ok){instances.detail(selected);return;}
            final boolean skip=v==quick;
            if(users.online&&AccountProvider.current()==null&&vault.has()){
                String index=selected;
                accounts(()->{if(AccountProvider.current()!=null)launch(index,j,skip);});return;
            }
            if(users.online&&(expired||login!=AccountProvider.current())){accounts(null);return;}
            launch(selected,j,skip);
        };
        start.setOnClickListener(launchClick);quick.setOnClickListener(launchClick);
    }
    public void launchWorld(String id,String player,String folder,boolean skip){
        VersionSpec spec=instances.configs.get(id);
        if(spec==null||!spec.quickPlay||!playerId().equals(player)){instances.toast(Language.get("world_invalid"));return;}
        if(users.online&&AccountProvider.current()==null){accounts(null);return;}
        InstanceRuntime runtime=instances.runtime(id);
        if(!spec.supports(runtime.java,runtime.renderer)){instances.detail(id);return;}
        launch(id,runtime.java,skip,new String[]{player,folder});
    }
    // 直进存档只对本次启动生效。沿用普通启动的检查，不切换首页实例，不修改实例参数。
    void launch(String i,int java,boolean skip){
        launch(i,java,skip,null);
    }
    void launch(String i,int java,boolean skip,String[] world){
        if(!layouts.check(i,()->launch(i,java,skip,world)))return;
        Runnable run=()->instances.checkMods(i,sodium->{
            int actual=instances.runtime(i).renderer;
            depot.before(i,java,actual,()->startGame(i,java,actual,skip,sodium,world));
        });
        if(skip)run.run();else instances.inspect(i,run);
    }
    void startGame(String i,int java,int render,boolean skip,boolean sodium,String[] world){
        // Downloads can outlast the original layout check.
        // 下载和弹窗可能让启动流程暂停很久，交给游戏进程前再确认两套布局仍可用。
        if(!layouts.check(i,()->startGame(i,java,render,skip,sodium,world)))return;
        if(world!=null&&!playerId().equals(world[0])){instances.toast(Language.get("world_invalid"));return;}
        persist();
        // 历史字段 version 传的是实例 ID。游戏进程会用它重新读取实例，不能直接填 Minecraft 版本号。
        Intent game=new Intent(this,Menu.class).putExtra("version",i).putExtra("java",java)
            .putExtra("r",render).putExtra("skipGameCheck",skip)
            .putExtra("sodiumEnabled",sodium)
            .putExtra(MemorySettings.EXTRA,MemorySettings.forLaunch(prefs))
            .putExtra(DisplaySettings.SCALE,DisplaySettings.percent(this));
        if(world!=null)game.putExtra("quickWorld",world[1]);
        android.util.Log.i("Boat_H2SO4Launch",skip?"Direct launch":"Launch after preflight");
        AuthFlow.Result current=AccountProvider.current();
        if(!users.online)game.putExtra("localName",users.name()).putExtra("localId",users.selected);
        else if(current!=null)game.putExtra("profile",current.id);
        else{refresh();return;}
        Reports.log("Starting Minecraft "+instances.base(i)+" Java "+java+" renderer="+render);
        Reports.beginGame(new File(getFilesDir(),"players/"+playerId()+"/"+instances.folder(i)));
        startActivityForResult(game,81);
    }
    void configure(Configuration config){
        tablet=LaunchHost.orientLauncher(this,config);
        landscape=config.orientation==Configuration.ORIENTATION_LANDSCAPE;
    }
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        configure(config);
        // 旋转只重新测量已有视图，保留下载任务、列表滚动位置和弹窗中的输入。
        if(root!=null){root.requestLayout();root.requestApplyInsets();}
    }
    private void measureWindow(int width,int height){
        if(launchSheet==null)return;
        boolean large=tablet&&width>=u(600);
        wide=large&&landscape;
        sideSpace=wide?Math.min(u(96),width/(width<u(760)?28:16)):0;
        sheetWidth=wide?Math.min(u(480),Math.max(u(width<u(760)?322:364),Math.round(width*.40f))):
            large?Math.min(u(510),width-u(64)):width;
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)launchSheet.getLayoutParams();
        lp.width=sheetWidth;
        lp.gravity=wide?Gravity.RIGHT|Gravity.CENTER_VERTICAL:Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
        lp.rightMargin=sideSpace;
        lp.bottomMargin=large&&!wide?u(28):0;
        int margin=large?u(24):0;
        top.setPadding(margin+u(8),0,margin+u(12),0);
        if(modal!=null)sizePanel((FrameLayout.LayoutParams)modal.getLayoutParams(),width,height);
    }
    private void sizePanel(FrameLayout.LayoutParams lp,int width,int height){
        boolean side=sheet==1,detail=isDetail(sheet);
        boolean centered=tablet&&!side&&width>=u(600);
        int available=Math.max(1,height-inset);
        lp.width=side?Math.min(u(360),Math.max(1,width-u(56))):
            centered?Math.min(u(detail?720:640),width-u(64)):Math.min(u(580),width);
        lp.height=side?-1:centered?Math.min(u(detail?860:sheet==2?620:720),Math.max(1,available-Math.min(u(56),available/10))):
            detail?-1:Math.min(available,Math.min((int)(height*.89f),u(sheet==2?620:680)));
        lp.gravity=side?Gravity.START:centered?Gravity.CENTER:Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL;
        if(!side&&!Boolean.valueOf(centered).equals(modal.getTag())){
            modal.setTag(centered);
            if(centered)modal.setBackground(bg(BG,28));
            else if(detail)modal.setBackgroundColor(BG);
            else modal.setBackground(bottomSheetBackground());
            modal.setClipToOutline(centered);
        }
    }
    public void onCreate(Bundle saved){
        palette();super.onCreate(saved);BoatApp.visible=this;Language.init(this);
        configure(getResources().getConfiguration());
        if(saved!=null)loaderExport.restore(saved);
        unit=getResources().getDisplayMetrics().density;
        vault=new SessionVault(this);prefs=getSharedPreferences("home",0);
        users=new Players(prefs.getString("players",""),()->vault.has()||AccountProvider.active!=null?1:0);
        prefs.edit().putString("players",users.encode()).apply();
        instances=new Instances(this);logs=new LogPages(this);depot=new RuntimeDepot(this);
        if(saved!=null)instances.listPosition=saved.getInt("listPosition");
        Reports.log("Home "+AppVersion.name+" / Android "+Build.VERSION.SDK_INT+" / dynamic="+(Build.VERSION.SDK_INT>=31));
        selected=prefs.getString("instance",ALL[bounded(prefs.getInt("i",6),ALL.length,6)].id);
        // Only the version active in 1.7 owned its global choices.
        if(prefs.contains("j")||prefs.contains("r")){
            InstanceRuntime.migrate(instances.runtimeDb,instances.configs.get(selected),prefs.getInt("j",0),prefs.getInt("r",0));
            prefs.edit().remove("j").remove("r").apply();
        }
        if(!instances.configs.containsKey(selected))selected=instances.configs.isEmpty()?null:instances.configs.keySet().iterator().next();
        getWindow().setStatusBarColor(Color.TRANSPARENT);getWindow().setNavigationBarColor(BG);
        if(Build.VERSION.SDK_INT>=29)getWindow().setStatusBarContrastEnforced(false);
        statusIcons(!dark);
        root=new FrameLayout(this){
            @Override protected void onMeasure(int w,int h){
                measureWindow(MeasureSpec.getSize(w),MeasureSpec.getSize(h));
                super.onMeasure(w,h);
            }
        };root.setBackgroundColor(sky);setContentView(root);
        wall=new Wallpaper(this);art=new SkyView(this);root.addView(art,-1,-1);
        page=box(null,false,-1,-1);root.addView(page,-1,-1);
        root.setOnApplyWindowInsetsListener((v,in)->{
            inset=in.getSystemWindowInsetTop();
            page.setPadding(0,inset,0,0);
            if(overlay!=null)overlay.setPadding(0,inset,0,0);
            art.post(art::sampleColors);
            return in;
        });
        top=box(page,true,-1,64);pad(top,8,0,12,0);
        menu=glyph(top,"menu",FG,48);menu.setBackground(ripple(0,24));press(menu,Language.get("msg_open_navigation"),this::drawer);
        gap(top,8,0);welcome=text(top,"",21,48,FG,true);weight(welcome);welcome.setSingleLine();
        welcome.setAutoSizeTextTypeUniformWithConfiguration(13,21,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        welcome.setEllipsize(android.text.TextUtils.TruncateAt.END);
        eye=glyph(top,"eye",FG,48);eye.setBackground(ripple(0,24));
        press(eye,Language.get("hide_home"),this::toggleHome);eye.setTooltipText(Language.get("hide_home"));
        avatar=new FrameLayout(this);top.addView(avatar,u(48),u(48));
        profile=new Glyph(this,"user",ACC);
        profile.setBackground(bg(TINT,22));
        avatar.addView(profile,new FrameLayout.LayoutParams(u(40),u(40),Gravity.CENTER));
        avatar.setForeground(ripple(0,24));press(avatar,Language.get("msg_accounts"),()->new UserSheet(this));
        // A bottom-aligned sheet sits over the full-size, independently drawn artwork.
        FrameLayout stage=new FrameLayout(this);
        page.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        launchSheet=new LaunchSheet(this);
        stage.addView(launchSheet,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        LinearLayout title=box(body,true,-1,-2);
        LinearLayout name=box(title,false,-1,-2);weight(name);
        TextView heading=text(name,"Minecraft",30,37,FG,true);heading.setLetterSpacing(-.025f);
        text(name,"JAVA EDITION",12,22,MUTED,true).setLetterSpacing(.16f);
        name.setBackground(ripple(0,12));press(name,Language.get("msg_launch_bedrock_edition"),()->bedrock(name));
        mode=text(title,"",13,32,ACC,true);mode.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        press(mode,Language.get("msg_accounts"),()->new UserSheet(this));pad(mode,13,4,13,4);mode.setBackground(bg(TINT,24));
        gap(body,0,22);
        LinearLayout row=versionSelector=box(body,true,-1,-2);pad(row,16,14,16,14);row.setBackground(ripple(CARD,22));
        instanceIcon=instances.views.icon(row,"grass",35);
        LinearLayout version=box(row,false,-1,-2);weight(version);
        number=text(version,"",16,25,FG,true);number.setSingleLine();number.setEllipsize(android.text.TextUtils.TruncateAt.END);
        versionTitle=text(version,"",12,19,MUTED,false);versionTitle.setMaxLines(2);versionTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
                cache=text(row,"",12,24,MUTED,false);
        cache.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));gap(row,6,0);
        glyph(row,"down",MUTED,24);press(row,Language.get("msg_select_version"),this::versions);
        LinearLayout meta=box(body,true,-1,-2);pad(meta,6,0,0,0);
        details=text(meta,"",13,21,MUTED,false);weight(details);pad(details,0,10,0,17);
        javaChoice=runtimeChoice(meta,true);
        rendererChoice=runtimeChoice(meta,false);
        warning=warningIcon();meta.addView(warning,u(48),u(48));
        start=box(deck,false,-1,62);start.setGravity(Gravity.CENTER);start.setBackground(ripple(ACC,40));start.setFocusable(true);
        pad(start,16,0,16,0);
        playTitle=box(start,true,-2,-2);
        glyph(playTitle,"play",ON_ACC,24);gap(playTitle,8,0);
        action=text(playTitle,"",18,25,ON_ACC,true);
        action.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));action.setSingleLine();
        action.setEllipsize(android.text.TextUtils.TruncateAt.END);
        folderCaption=text(start,"",12,18,ON_ACC,false);folderCaption.setGravity(Gravity.CENTER);
        folderCaption.setSingleLine();folderCaption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        quick=text(deck,Language.get("msg_play_without_checking_files"),14,48,MUTED,true);
        for(View button:new View[]{start,quick}){
            LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)button.getLayoutParams();
            lp.leftMargin=lp.rightMargin=u(22);
        }
        gap(deck,0,tablet?16:4);
        quick.setGravity(Gravity.CENTER);quick.setBackground(ripple(0,24));quick.setFocusable(true);
        quick.setTooltipText(Language.get("msg_skip_game_file_checks_once"));
        setResult(RESULT_OK);refresh();
        if(saved!=null)layouts.restoreState(saved);
        if(saved!=null&&saved.getInt("sheet")==3)instances.detailId=saved.getString("detailId");
        if(saved!=null&&saved.getInt("sheet")==OnlinePage.PAGE)OnlinePage.restore(this,saved);
        else if(saved!=null&&saved.getInt("sheet")==ContentPage.PAGE)ContentPage.restore(this,saved);
        else if(saved!=null)root.post(()->{switch(saved.getInt("sheet")){case 1:drawer();break;case 2:versions();break;case 3:instances.detail(saved.getString("detailId"),saved.getInt("listY"));break;case 4:case 5:case 9:instances.manage();break;case MemorySettings.PAGE:memoryPage=new MemorySettings(this);break;case DisplaySettings.HUB:settings();break;case DisplaySettings.PAGE:new DisplaySettings(this);break;}});
    }
    public int sheet;
    public LinearLayout modal;
    public ScrollView content;
    public ListView instanceList;
    private View fadeTarget;
    public void close(){close(false);}
    private void close(boolean replacing){
        if(overlay==null)return;
        if(instanceList!=null)instances.views.stopLabels();
        if(onlinePage!=null){onlinePage.close();onlinePage=null;}
        if(contentPage!=null){contentPage.close();contentPage=null;}
        if(sheet==9)instances.stopPage();
        if(sheet==5||sheet==9)((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        memoryPage=null;
        FrameLayout old=overlay;LinearLayout panel=modal;
        old.setOnClickListener(null);old.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        old.setOnTouchListener((v,event)->true);old.setClickable(true);
        fadeTarget.animate().cancel();panel.animate().cancel();
        android.view.animation.Interpolator out=android.view.animation.AnimationUtils.loadInterpolator(this,android.R.interpolator.fast_out_linear_in);
        if(sheet==1)panel.animate().translationX(-panel.getWidth());
        else if(isDetail(sheet))panel.animate().translationX(panel.getWidth()*.25f);
        else panel.animate().translationY(panel.getHeight());
        panel.animate().setDuration(200).setInterpolator(out).start();
        fadeTarget.animate().alpha(0).setDuration(200).setInterpolator(out).withEndAction(()->root.removeView(old)).start();
        overlay=null;modal=null;content=null;instanceList=null;fadeTarget=null;sheet=0;
        if(replacing)return;
        root.post(depot::suggestIfReady);
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        getWindow().setStatusBarColor(Color.TRANSPARENT);statusIcons(lightStatus);
    }
    boolean isDetail(int which){return which==9||which==5||which==3||which==MemorySettings.PAGE||which==DisplaySettings.HUB||which==DisplaySettings.PAGE||which>=11;}
    public LinearLayout open(int which,String title){return open(which,title,null);}
    public LinearLayout open(int which,String title,java.util.function.Consumer<LinearLayout> heading){
        boolean replacing=overlay!=null;
        close(true);sheet=which;
        boolean side=which==1;
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        overlay=new FrameLayout(this);root.addView(overlay,-1,-1);
        boolean instancesSheet=which==2||which==4;
        // Sliding sheets already move off screen. Fade just the dim background so
        // swapping the drawer for a list doesn't blend two full-screen layers.
        fadeTarget=overlay;
        if(side||instancesSheet){
            fadeTarget=new View(this);
            fadeTarget.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            overlay.addView(fadeTarget,-1,-1);
        }
        fadeTarget.setBackgroundColor(0x66000000);
        overlay.setClickable(true);
        overlay.setPadding(0,inset,0,0);
        if(!replacing){getWindow().setStatusBarColor(tablet?0x66000000:BG);statusIcons(!tablet&&!dark);}
        modal=box(null,false,-1,-2);modal.setClickable(true);
        if(side)modal.setBackgroundColor(BG);
        int width=root.getWidth()>0?root.getWidth():getResources().getDisplayMetrics().widthPixels;
        int height=root.getHeight();
        if(height==0)height=getResources().getDisplayMetrics().heightPixels;
        boolean detail=isDetail(which);
        fadeTarget.setAlpha(0f);fadeTarget.animate().alpha(1f).setDuration(190).start();
        FrameLayout.LayoutParams bounds=new FrameLayout.LayoutParams(-1,-1);
        sizePanel(bounds,width,height);
        int mw=bounds.width,mh=bounds.height;
        overlay.addView(modal,bounds);
        if(side)modal.setTranslationX(-mw);else if(detail)modal.setTranslationX(mw*.35f);else modal.setTranslationY(mh<0?height:mh);
        modal.animate().translationX(0).translationY(0).setDuration(295).setInterpolator(android.view.animation.AnimationUtils.loadInterpolator(this,android.R.interpolator.linear_out_slow_in)).start();
        if(!side&&!detail&&which!=5){
            LinearLayout grip=box(modal,true,-1,24);grip.setGravity(Gravity.CENTER);
            press(grip,Language.get("msg_close"),this::close);
            grip.setOnTouchListener(new View.OnTouchListener(){
                float start;
                public boolean onTouch(View v,MotionEvent e){
                    if(e.getActionMasked()==MotionEvent.ACTION_DOWN)start=e.getRawY();
                    if(e.getActionMasked()==MotionEvent.ACTION_UP&&e.getRawY()-start>u(24)){
                        v.performClick();return true;
                    }
                    return false;
                }
            });
            View handle=new View(this);handle.setBackground(bg(MUTED,3));handle.setAlpha(.55f);grip.addView(handle,u(34),u(4));
        }
        LinearLayout header=box(modal,true,-1,-2);pad(header,24,side?12:0,8,8);
        if(detail){
            pad(header,8,6,16,6);
            Glyph back=glyph(header,"back",FG,48);back.setBackground(ripple(0,24));
            if(which>=11)press(back,Language.get("msg_back"),this::onBackPressed);
            else if(which==9||which==5)press(back,Language.get("msg_back_to_instances"),this::onBackPressed);
            else if(which==DisplaySettings.HUB)press(back,Language.get("msg_back_to_home"),this::close);
            else if(which==MemorySettings.PAGE||which==DisplaySettings.PAGE)press(back,Language.get("msg_back_to_launcher_settings"),this::settings);
            else press(back,Language.get("msg_back_to_instances"),instances::backToList);
            gap(header,8,0);
        }
        if(heading!=null)heading.accept(header);
        else weight(text(header,title,22,54,FG,true));
        if(!detail){
            Glyph end=glyph(header,"close",MUTED,48);end.setBackground(ripple(0,24));press(end,Language.get("msg_close"),this::close);
        }
        LinearLayout list=box(null,false,-1,-2);
        if(instancesSheet){
            instanceList=new ListView(this);
            instanceList.setDivider(null);instanceList.setDividerHeight(0);
            instanceList.setSelector(new ColorDrawable(Color.TRANSPARENT));
            pad(instanceList,12,0,12,16);
            if(which==4)instanceList.addHeaderView(list,null,false);
            modal.addView(instanceList,new LinearLayout.LayoutParams(-1,0,1));
        }else{
            content=new ScrollView(this);modal.addView(content,new LinearLayout.LayoutParams(-1,0,1));
            pad(list,12,0,12,16);content.addView(list,-1,-2);
        }
        modal.setAccessibilityPaneTitle(title);return list;
    }
    void nav(LinearLayout list,String icon,String name,Runnable listener){
        nav(list,icon,name,null,listener);
    }
    void nav(LinearLayout list,String icon,String name,String note,Runnable listener){
        boolean active=icon.equals("home");
        LinearLayout row=box(list,true,-1,-2);pad(row,16,0,16,0);
        int color=active?ACC:FG;
        glyph(row,icon,color,24);gap(row,16,0);
        if(note==null)weight(text(row,name,15,56,color,active));
        else{
            LinearLayout labels=box(row,false,-1,-2);weight(labels);pad(labels,0,8,0,8);
            text(labels,name,15,24,color,active);text(labels,note,12,20,MUTED,false);
        }
        if(listener==null){
            text(row,Language.get("msg_coming_soon"),12,32,MUTED,false).setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
            row.setAlpha(.58f);row.setEnabled(false);
        }else{
            row.setBackground(ripple(active?TINT:0,32));press(row,note==null?name:name+" · "+note,listener);
        }
    }
    public void settings(){DisplaySettings.hub(this);}
    void drawer(){
        LinearLayout list=open(1,"Boat_H2SO4");
        nav(list,"home",Language.get("msg_home"),this::close);
        nav(list,"user",Language.get("msg_accounts"),()->{close();new UserSheet(this);});
        nav(list,"folder",Language.get("msg_instances"),selected==null?Language.get("no_game_version"):instances.folder(selected),instances::manage);
        nav(list,"settings",Language.get("msg_launcher_settings"),this::settings);
        gap(list,0,8);box(list,false,-1,1).setBackgroundColor(CARD);gap(list,0,8);
        nav(list,"layers",Language.get("resource_hub"),Language.get("resource_nav_hint"),()->{close();OnlinePage.resources(this);});
        gap(list,0,8);box(list,false,-1,1).setBackgroundColor(CARD);gap(list,0,8);
        nav(list,"game",Language.get("msg_touch_controls"),layouts::instances);

        TextView foot=text(modal,AppVersion.label(),13,54,MUTED,false);pad(foot,28,0,0,4);
    }
    public LinearLayout option(LinearLayout parent,String label,String note,boolean selected,boolean enabled,Runnable listener){
        LinearLayout item=box(parent,true,-1,-2);pad(item,16,7,16,7);
        LinearLayout name=box(item,false,-1,-2);weight(name);
        text(name,label,16,note==null?36:24,selected?ACC:FG,true);
        if(note!=null)text(name,note,13,21,MUTED,false);
        if(selected)glyph(item,"check",ACC,22);
        item.setSelected(selected);item.setBackground(ripple(selected?TINT:0,20));
        if(enabled)press(item,label+(note==null?"":Language.get("msg_separator_165")+note),listener);
        else{item.setEnabled(false);item.setAlpha(.48f);}
        return item;
    }
    void versions(){
        if(instances.configs.isEmpty()){instances.manage();return;}
        open(2,Language.get("msg_select_version"));
        instances.views.populate(true);
        TextView add=text(modal,Language.get("msg_manage_instances"),15,55,ACC,true);add.setGravity(Gravity.CENTER);
        add.setBackground(ripple(CARD,20));press(add,Language.get("msg_manage_instances"),instances::manage);
    }
    float downX,downY;
    public boolean dispatchTouchEvent(MotionEvent e){
        float x=e.getX(),y=e.getY();
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=x;downY=y;}
        if(e.getActionMasked()==MotionEvent.ACTION_UP&&e.getPointerCount()==1){
            float dx=x-downX,dy=y-downY;
            boolean horizontal=Math.abs(dx)>u(64)&&Math.abs(dx)>2*Math.abs(dy);
            boolean show=horizontal&&downX<u(36)&&dx>0&&sheet==0&&!hidden;
            boolean hide=(horizontal&&dx<0&&sheet==1)||(sheet>1&&downY<modal.getTop()+u(110)&&dy>u(64)&&dy>2*Math.abs(dx));
            if(show||hide){
                MotionEvent cancel=MotionEvent.obtain(e);cancel.setAction(MotionEvent.ACTION_CANCEL);super.dispatchTouchEvent(cancel);cancel.recycle();
                if(show)drawer();else onBackPressed();return true;
            }
        }
        return super.dispatchTouchEvent(e);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        checkOnResume=false;
        if(request==LayoutPage.REQUEST){layouts.returned(result,data);return;}
        if(request==LayoutPage.IMPORT||request==LayoutPage.EXPORT){layouts.fileResult(request,result,data);return;}
        if(request==LoaderExport.REQUEST){loaderExport.result(result,data);return;}
        if(request==OnlinePage.PICK){
            if(onlinePage!=null)onlinePage.folderResult(result,data);
            return;
        }
        if((request>=ContentImport.JAR&&request<=ContentImport.TREE)||request==ContentImport.LITEMOD){
            if(contentPage!=null)contentPage.result(request,result,data);
            return;
        }
        if(request==MusicRepair.PICK){
            if(result==RESULT_OK&&data!=null&&data.getData()!=null)
                new MusicRepair(instances).run(instances.detailId,data.getData());
            else instances.toast(Language.get("msg_canceled"));
            return;
        }
        if(request==81){
            close();refresh();
            start.setEnabled(false);quick.setEnabled(false);
            new Thread(()->{
                try{Reports.endGame(this,result==RESULT_OK);}
                finally{runOnUiThread(()->{
                    if(isFinishing()||isDestroyed())return;
                    start.setEnabled(true);refresh();logs.notifyCrash();
                });}
            },"ExitReport").start();return;
        }
        if(request==85&&result==RESULT_OK&&data!=null&&data.getData()!=null){depot.receive(data.getData());return;}
        if(request==84&&result==RESULT_OK&&data!=null&&data.getData()!=null){wall.load(data.getData());return;}
        if(request==82&&result==RESULT_OK&&data!=null&&data.getData()!=null){logs.save(data.getData());return;}
        if(instances!=null&&instances.installPage!=null&&result==RESULT_OK&&data!=null&&data.getData()!=null)
            instances.installPage.document(request,data.getData());
    }
    public void onBackPressed(){if(layouts.back())return;if(hidden&&sheet==0){toggleHome();return;}if(onlinePage!=null){onlinePage.back();return;}if(contentPage!=null){contentPage.back();return;}if(sheet>=11){logs.back();return;}if(sheet==MemorySettings.PAGE||sheet==DisplaySettings.PAGE)settings();else if(sheet==3)instances.backToList();else if(sheet==5||sheet==9){if(instances.changing!=null)instances.detail(instances.changing.key,instances.listY);else instances.manage();}else if(sheet!=0)close();else super.onBackPressed();}
    protected void onSaveInstanceState(Bundle b){b.putInt("sheet",sheet);
        b.putInt("listPosition",instances.listPosition);
        loaderExport.save(b);
        layouts.saveState(b);
        if(onlinePage!=null)onlinePage.save(b);
        if(contentPage!=null)contentPage.save(b);
        if(sheet==3){b.putString("detailId",instances.detailId);b.putInt("listY",instances.listY);}
        super.onSaveInstanceState(b);}
    private boolean checkOnResume;
    protected void onStart(){
        super.onStart();
        checkOnResume=true;
    }
    public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(focus&&depot!=null){instances.resumeScan();depot.suggestIfReady();}
    }
    public void onResume(){
        super.onResume();
        if(checkOnResume){checkOnResume=false;depot.start(true);}
        InstanceDocuments.close(this);
        instances.scanCopies();
        if(art!=null)art.update();
        if(start!=null){
            VersionSpec current=instances.configs.get(selected);
            if(current!=null&&current.sdl){
                try{Resolution.restore(DisplaySettings.options(this,selected),current);}
                catch(IOException e){instances.toast(Language.get("msg_cannot_restore_resolution_check_available_storage"));}
            }
            refresh();
        }
        if(memoryPage!=null)memoryPage.resume();
        if(logs!=null)root.post(logs::notifyCrash);
    }
    protected void onDestroy(){
        warningGeneration++;warningWorker.shutdownNow();
        if(onlinePage!=null)onlinePage.close();
        if(contentPage!=null)contentPage.close();
        if(wall!=null)wall.clear();
        if(BoatApp.visible==this)BoatApp.visible=null;
        if(depot!=null)depot.stop();
        if(instances!=null)instances.destroy();
        if(panel!=null)panel.destroy();
        super.onDestroy();
    }
}
