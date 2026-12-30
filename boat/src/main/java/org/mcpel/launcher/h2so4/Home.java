package org.mcpel.launcher.h2so4;

import static org.mcpel.launcher.h2so4.VersionSpec.*;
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
    int FG,MUTED,BG,ACC,ON_ACC,TINT,CARD,ERROR,sky;
    boolean dark;
    String selected;
    Instances instances;
    ContentPage contentPage;
    SharedPreferences prefs;
    SessionVault vault;
    AccountPanel panel;
    Players users;
    TextView welcome,versionTitle;
    LogPages logs;
    RuntimeDepot depot;
    void saveUser(){prefs.edit().putString("players",users.encode()).apply();refresh();}
    String playerId(){
        AuthFlow.Result auth=AccountProvider.current();
        return users.online&&auth!=null?auth.id:users.selected;
    }
    void bedrock(View anchor){
        TextView bubble=new TextView(this);bubble.setText(Language.get("msg_launch_bedrock_edition"));bubble.setTextSize(16);
        bubble.setTextColor(ON_ACC);bubble.setGravity(Gravity.CENTER);pad(bubble,24,14,24,14);
        bubble.setBackground(ripple(ACC,23));
        PopupWindow pop=new PopupWindow(bubble,-2,-2,true);
        pop.setBackgroundDrawable(bg(0,24));pop.setOutsideTouchable(true);pop.setElevation(u(8));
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

    MemorySettings memoryPage;
    FrameLayout root,overlay;
    LinearLayout page,start,deck,body,playTitle;
    SkyView art;View glass;Wallpaper wall;
    LaunchSheet launchSheet;
    Glyph menu,eye,profile;
    LinearLayout top;
    FrameLayout avatar;
    TextView folderCaption;
    boolean hidden,lightStatus;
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
    TextView mode,number,details,cache,action,quick;
    LinearLayout versionSelector;
    float unit;
    int u(float d){return Math.round(unit*d);}
    void palette(){
        dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        sky=dark?0xff142539:0xffd0f0fb;
        FG=dark?0xffe2ebe5:0xff17241f;MUTED=dark?0xffb6c9c0:0xff51635d;
        BG=dark?0xff111c19:0xfff7fbf7;CARD=dark?0xff22332e:0xffe8f1ec;
        ACC=dark?0xff72dbba:0xff006c52;ON_ACC=dark?0xff003828:0xffffffff;
        TINT=dark?0xff124f40:0xffb9f1dc;ERROR=dark?0xffffb4ab:0xffad2720;
        if(Build.VERSION.SDK_INT>=31){
            ACC=getColor(dark?android.R.color.system_accent1_200:android.R.color.system_accent1_600);
            ON_ACC=dark?getColor(android.R.color.system_accent1_800):Color.WHITE;
            TINT=getColor(dark?android.R.color.system_accent1_700:android.R.color.system_accent1_100);
            FG=getColor(dark?android.R.color.system_neutral1_100:android.R.color.system_neutral1_900);
            MUTED=getColor(dark?android.R.color.system_neutral2_200:android.R.color.system_neutral2_700);
            BG=getColor(dark?android.R.color.system_neutral1_900:android.R.color.system_neutral1_10);
            CARD=getColor(dark?android.R.color.system_neutral2_800:android.R.color.system_neutral2_100);
        }
        // Keep the system hue, with quieter surfaces than the accent used for actions.
        BG=soften(BG,.48f);CARD=soften(CARD,.30f);TINT=soften(TINT,.48f);
        ACC=soften(ACC,.78f);ON_ACC=soften(ON_ACC,.78f);
        FG=soften(FG,.70f);MUTED=soften(MUTED,.6f);
    }
    private static int soften(int color,float chroma){
        int r=Color.red(color),g=Color.green(color),b=Color.blue(color);
        float gray=.2126f*r+.7152f*g+.0722f*b;
        return Color.rgb(Math.round(gray+(r-gray)*chroma),Math.round(gray+(g-gray)*chroma),
            Math.round(gray+(b-gray)*chroma));
    }
    GradientDrawable bg(int color,int radius){
        GradientDrawable b=new GradientDrawable();b.setColor(color);b.setCornerRadius(u(radius));return b;
    }
    GradientDrawable rounded(boolean drawer){
        GradientDrawable b=bg(BG,0);float v=u(32);
        b.setCornerRadii(drawer?new float[]{0,0,v,v,v,v,0,0}:new float[]{v,v,v,v,0,0,0,0});return b;
    }
    RippleDrawable ripple(int color,int radius){
        return new RippleDrawable(ColorStateList.valueOf(dark?0x30ffffff:0x20003124),bg(color,radius),bg(Color.WHITE,radius));
    }
    void pad(View v,int a,int b,int c,int d){v.setPadding(u(a),u(b),u(c),u(d));}
    TextView text(LinearLayout parent,String str,int size,int height,int color,boolean medium){
        TextView t=new TextView(this);t.setText(str);t.setGravity(Gravity.CENTER_VERTICAL);
        t.setTextSize(size);t.setTextColor(color);t.setIncludeFontPadding(false);
        if(medium)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        t.setMinHeight(u(height));parent.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
    }
    void weight(View v){v.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));}
    LinearLayout box(LinearLayout parent,boolean row,int width,int height){
        LinearLayout l=new LinearLayout(this);l.setOrientation(row?0:1);
        if(row)l.setGravity(Gravity.CENTER_VERTICAL);
        if(parent!=null)parent.addView(l,new LinearLayout.LayoutParams(width>0?u(width):width,height>0?u(height):height));return l;
    }
    void gap(LinearLayout p,int width,int height){p.addView(new Space(this),u(width),u(height));}
    Glyph glyph(LinearLayout p,String icon,int color,int size){
        Glyph g=new Glyph(this,icon,color);p.addView(g,u(size),u(size));return g;
    }
    void press(View v,String name,Runnable click){
        v.setContentDescription(name);v.setFocusable(true);v.setOnClickListener(x->click.run());
        if(v instanceof Glyph)v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    void accounts(Runnable after){
        if(!Players.MICROSOFT_ENABLED)return;
        if(panel==null||panel.closed)panel=new AccountPanel(this,after);
    }
    void persist(){prefs.edit().putString("instance",selected).apply();}
    void refresh(){
        if(users.online&&AccountProvider.active==null&&!vault.has())users.online=false;
        AuthFlow.Result login=users.online?AccountProvider.current():null;
        welcome.setText(Language.get("msg_welcome")+(!users.online?users.name():login==null?Language.get("msg_microsoft_account"):login.name));
        mode.setText(!users.online?Language.get("msg_offline"):login!=null?Language.get("msg_signed_in"):vault.has()?Language.get("msg_saved_account"):Language.get("msg_expired"));
        VersionSpec spec=instances.configs.get(selected);
        folderCaption.setText(selected==null?"":instances.folder(selected));
        quick.setVisibility(spec==null?View.GONE:launchSheet.fraction>=.999f?View.INVISIBLE:View.VISIBLE);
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
        versionTitle.setText(instances.description(selected)+(instances.profile(selected).parts.isEmpty()?Language.get("msg_vanilla"):""));
        versionSelector.setContentDescription(Language.get("msg_select_game_version_current")+instances.folder(selected)+Language.get("msg_separator_165")+instances.description(selected));
        details.setText(runtime.description());
        cache.setText(local?Language.get("msg_installed"):Language.get("msg_repair_needed"));
        action.setText(!ok?Language.get("msg_check_runtime_settings"):expired?Language.get("msg_sign_in_again"):resume?Language.get("msg_refresh_and_play"):Language.get("msg_play"));
        start.setContentDescription(action.getText()+" "+instances.folder(selected)+Language.get("msg_separator_165")+mode.getText()+Language.get("msg_verify_files_before_launch"));
        quick.setEnabled(ok);launchSheet.position(launchSheet.fraction);
        View.OnClickListener launchClick=v->{
            if(!ok){instances.detail(selected);return;}
            final boolean skip=v==quick;
            if(users.online&&AccountProvider.current()==null&&vault.has()){
                String index=selected;
                accounts(()->{if(AccountProvider.current()!=null)launch(index,j,r,skip);});return;
            }
            if(users.online&&(expired||login!=AccountProvider.current())){accounts(null);return;}
            launch(selected,j,r,skip);
        };
        start.setOnClickListener(launchClick);quick.setOnClickListener(launchClick);
    }
    void launch(String i,int java,int render,boolean skip){
        Runnable run=()->depot.before(i,java,render,()->startGame(i,java,render,skip));
        if(skip)run.run();else instances.inspect(i,run);
    }
    void startGame(String i,int java,int render,boolean skip){
        persist();
        Intent game=new Intent(this,Menu.class).putExtra("version",i).putExtra("java",java)
            .putExtra("r",render).putExtra("skipGameCheck",skip)
            .putExtra(MemorySettings.EXTRA,MemorySettings.forLaunch(prefs))
            .putExtra(DisplaySettings.SCALE,DisplaySettings.percent(this));
        android.util.Log.i("Boat_H2SO4Launch",skip?"Direct launch":"Launch after preflight");
        AuthFlow.Result current=AccountProvider.current();
        if(!users.online)game.putExtra("localName",users.name()).putExtra("localId",users.selected);
        else if(current!=null)game.putExtra("profile",current.id);
        else{refresh();return;}
        Reports.log("Starting Minecraft "+instances.base(i)+" Java "+java+" renderer="+render);
        Reports.beginGame(new File(getFilesDir(),"players/"+playerId()+"/"+instances.folder(i)));
        startActivityForResult(game,81);
    }
    public void onCreate(Bundle saved){
        palette();super.onCreate(saved);BoatApp.visible=this;Language.init(this);
        unit=getResources().getDisplayMetrics().density;
        vault=new SessionVault(this);prefs=getSharedPreferences("home",0);
        users=new Players(prefs.getString("players",""));
        prefs.edit().putString("players",users.encode()).apply();
        instances=new Instances(this);logs=new LogPages(this);depot=new RuntimeDepot(this);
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
        root=new FrameLayout(this);root.setBackgroundColor(sky);setContentView(root);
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
        glyph(row,"cube",ACC,28);gap(row,15,0);
        LinearLayout version=box(row,false,-1,-2);weight(version);
        number=text(version,"",16,25,FG,true);number.setSingleLine();number.setEllipsize(android.text.TextUtils.TruncateAt.END);
        versionTitle=text(version,"",12,19,MUTED,false);versionTitle.setMaxLines(2);versionTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
                cache=text(row,"",12,24,MUTED,false);
        cache.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));gap(row,6,0);
        glyph(row,"down",MUTED,24);press(row,Language.get("msg_select_version"),this::versions);
        LinearLayout meta=box(body,true,-1,-2);pad(meta,6,10,6,17);
        details=text(meta,"",13,21,MUTED,false);
        int buttonWidth=Math.min(510,getResources().getConfiguration().screenWidthDp)-44;
        start=box(deck,false,buttonWidth,62);start.setGravity(Gravity.CENTER);start.setBackground(ripple(ACC,40));start.setFocusable(true);
        pad(start,16,0,16,0);
        playTitle=box(start,true,-2,-2);
        glyph(playTitle,"play",ON_ACC,24);gap(playTitle,8,0);
        action=text(playTitle,"",18,25,ON_ACC,true);
        action.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));action.setSingleLine();
        action.setEllipsize(android.text.TextUtils.TruncateAt.END);
        folderCaption=text(start,"",12,18,ON_ACC,false);folderCaption.setGravity(Gravity.CENTER);
        folderCaption.setSingleLine();folderCaption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        quick=text(deck,Language.get("msg_play_without_checking_files"),14,48,MUTED,true);
        quick.setLayoutParams(new LinearLayout.LayoutParams(u(buttonWidth),-2));
        gap(deck,0,4);
        quick.setGravity(Gravity.CENTER);quick.setBackground(ripple(0,24));quick.setFocusable(true);
        quick.setTooltipText(Language.get("msg_skip_game_file_checks_once"));
        setResult(RESULT_OK);refresh();
        if(saved!=null&&saved.getInt("sheet")==3)instances.detailId=saved.getString("detailId");
        if(saved!=null&&saved.getInt("sheet")==ContentPage.PAGE)ContentPage.restore(this,saved);
        else if(saved!=null)root.post(()->{switch(saved.getInt("sheet")){case 1:drawer();break;case 2:versions();break;case 3:instances.detail(saved.getString("detailId"),saved.getInt("listY"));break;case 4:case 5:case 9:instances.manage();break;case MemorySettings.PAGE:memoryPage=new MemorySettings(this);break;case DisplaySettings.HUB:settings();break;case DisplaySettings.PAGE:new DisplaySettings(this);break;}});
    }
    int sheet;
    LinearLayout modal;
    ScrollView content;
    void close(){
        if(overlay==null)return;
        if(contentPage!=null){contentPage.close();contentPage=null;}
        if(sheet==9)instances.stopPage();
        if(sheet==5||sheet==9)((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(),0);
        memoryPage=null;
        FrameLayout old=overlay;LinearLayout panel=modal;
        old.setOnClickListener(null);old.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        old.setOnTouchListener((v,event)->true);old.setClickable(true);
        old.animate().cancel();panel.animate().cancel();
        android.view.animation.Interpolator out=android.view.animation.AnimationUtils.loadInterpolator(this,android.R.interpolator.fast_out_linear_in);
        if(sheet==1)panel.animate().translationX(-panel.getWidth());
        else if(isDetail(sheet))panel.animate().translationX(panel.getWidth()*.25f);
        else panel.animate().translationY(panel.getHeight());
        panel.animate().setDuration(200).setInterpolator(out).start();
        old.animate().alpha(0).setDuration(200).setInterpolator(out).withEndAction(()->root.removeView(old)).start();
        overlay=null;modal=null;content=null;sheet=0;
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        getWindow().setStatusBarColor(Color.TRANSPARENT);statusIcons(lightStatus);
    }
    boolean isDetail(int which){return which==9||which==5||which==3||which==MemorySettings.PAGE||which==DisplaySettings.HUB||which==DisplaySettings.PAGE||which>=11;}
    LinearLayout open(int which,String title){return open(which,title,null);}
    LinearLayout open(int which,String title,java.util.function.Consumer<LinearLayout> heading){
        close();sheet=which;
        boolean side=which==1;
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        overlay=new FrameLayout(this);overlay.setBackgroundColor(0x66000000);root.addView(overlay,-1,-1);
        overlay.setOnClickListener(v->close());
        overlay.setPadding(0,inset,0,0);getWindow().setStatusBarColor(BG);statusIcons(!dark);
        modal=box(null,false,-1,-2);modal.setClickable(true);modal.setBackground(rounded(side));
        int width=getResources().getDisplayMetrics().widthPixels;
        int height=root.getHeight();
        if(height==0)height=getResources().getDisplayMetrics().heightPixels;
        boolean detail=isDetail(which);
        overlay.setAlpha(0f);overlay.animate().alpha(1f).setDuration(190).start();
        int mh=(side||detail||which==5)?-1:Math.min((int)(height*.89f),u(which==2?620:680));
        int mw=side?Math.min(u(360),width-u(56)):Math.min(u(580),width);
        overlay.addView(modal,new FrameLayout.LayoutParams(mw,mh,side?Gravity.START:Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        if(side)modal.setTranslationX(-mw);else if(detail)modal.setTranslationX(mw*.35f);else modal.setTranslationY(mh<0?height:mh);
        modal.animate().translationX(0).translationY(0).setDuration(295).setInterpolator(android.view.animation.AnimationUtils.loadInterpolator(this,android.R.interpolator.linear_out_slow_in)).start();
        if(detail||which==5)modal.setBackgroundColor(BG);
        if(!side&&!detail&&which!=5){
            LinearLayout grip=box(modal,true,-1,24);grip.setGravity(Gravity.CENTER);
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
        content=new ScrollView(this);modal.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout list=box(null,false,-1,-2);pad(list,12,0,12,16);content.addView(list,-1,-2);
        modal.setAccessibilityPaneTitle(title);return list;
    }
    void nav(LinearLayout list,String icon,String name,Runnable listener){
        boolean active=icon.equals("home");
        LinearLayout row=box(list,true,-1,-2);pad(row,16,0,16,0);
        int color=active?ACC:FG;
        glyph(row,icon,color,24);gap(row,16,0);weight(text(row,name,15,56,color,active));
        if(listener==null){
            text(row,Language.get("msg_coming_soon"),12,32,MUTED,false).setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
            row.setAlpha(.58f);row.setEnabled(false);
        }else{
            row.setBackground(ripple(active?TINT:0,32));press(row,name,()->{close();listener.run();});
        }
    }
    void settings(){DisplaySettings.hub(this);}
    void drawer(){
        LinearLayout list=open(1,"Boat_H2SO4");
        nav(list,"home",Language.get("msg_home"),()->{});
        nav(list,"user",Language.get("msg_accounts"),()->new UserSheet(this));
        nav(list,"folder",Language.get("msg_instances"),instances::manage);
        nav(list,"settings",Language.get("msg_launcher_settings"),this::settings);
        LinearLayout divider=box(list,false,-1,1);divider.setBackgroundColor(CARD);
        gap(list,0,8);
        nav(list,"game",Language.get("msg_touch_controls"),null);

        TextView foot=text(modal,AppVersion.label(),13,54,MUTED,false);pad(foot,28,0,0,4);
    }
    LinearLayout option(LinearLayout parent,String label,String note,boolean selected,boolean enabled,Runnable listener){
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
        LinearLayout list=open(2,Language.get("msg_select_version"));
        for(String id:instances.order())instances.views.row(list,id,true);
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
        if(request>=ContentImport.JAR&&request<=ContentImport.TREE){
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
    public void onBackPressed(){if(hidden&&sheet==0){toggleHome();return;}if(contentPage!=null){contentPage.back();return;}if(sheet>=11){logs.back();return;}if(sheet==MemorySettings.PAGE||sheet==DisplaySettings.PAGE)settings();else if(sheet==3)instances.backToList();else if(sheet==5||sheet==9){if(instances.changing!=null)instances.detail(instances.changing.key,instances.listY);else instances.manage();}else if(sheet!=0)close();else super.onBackPressed();}
    protected void onSaveInstanceState(Bundle b){b.putInt("sheet",sheet);
        if(contentPage!=null)contentPage.save(b);
        if(sheet==3){b.putString("detailId",instances.detailId);b.putInt("listY",instances.listY);}
        super.onSaveInstanceState(b);}
    public void onResume(){
        super.onResume();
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
        if(contentPage!=null)contentPage.close();
        if(wall!=null)wall.clear();
        if(BoatApp.visible==this)BoatApp.visible=null;
        if(instances!=null)instances.destroy();
        if(panel!=null)panel.destroy();
        super.onDestroy();
    }
}
