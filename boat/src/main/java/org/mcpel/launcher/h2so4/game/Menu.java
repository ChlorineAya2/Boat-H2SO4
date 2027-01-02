package org.mcpel.launcher.h2so4.game;

import org.mcpel.launcher.h2so4.account.AccountProvider;
import org.mcpel.launcher.h2so4.account.Players;
import org.mcpel.launcher.h2so4.app.AppVersion;
import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.app.SystemLanguages;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ActivePack;
import org.mcpel.launcher.h2so4.report.ReportText;
import org.mcpel.launcher.h2so4.report.Reports;
import org.mcpel.launcher.h2so4.runtime.RuntimeDepot;
import org.mcpel.launcher.h2so4.settings.DisplaySettings;
import org.mcpel.launcher.h2so4.settings.HeapPolicy;
import org.mcpel.launcher.h2so4.settings.MemorySettings;
import org.mcpel.launcher.h2so4.settings.Resolution;

import android.app.Activity;
import android.os.Bundle;
import android.system.Os;
import android.util.Log;
import android.view.*;
import android.graphics.SurfaceTexture;
import android.widget.*;
import java.io.*;

import java.nio.file.*;

import java.util.*;

import org.lwjgl.glfw.CallbackBridge;
import net.kdt.pojavlaunch.utils.JREUtils;
import net.kdt.pojavlaunch.Logger;
import com.oracle.dalvik.VMLauncher;

public class Menu extends Activity implements SurfaceHolder.Callback {
    static final String TAG="BoatGame";
    File home,game,rt;
    String version,index,logfile,jna,profile,localName;
    int jdk,renderer;
    VersionSpec spec;
    GameStore.Plan plan;
    Profiles.Profile instance;
    ActivePack pack;
    List<String> modernJars;
    boolean verifiedLog;
    boolean modern;
    boolean sdl;
    com.tungsten.fclauncher.bridge.FCLBridge fcl;
    GameLoading loading;
    TouchPad pad;
    GameKeyboard keyboard;
    volatile boolean started,attached;
    int W,H;
    Resolution requested;
    public void onCreate(Bundle b) {
        super.onCreate(b);
        home=getFilesDir();
        try{
            GameStore store=new GameStore(home,n->getAssets().open(n));
            // 先按实例 ID 读取配置，再按 base 查游戏版本。相同版本的多个实例可以使用不同的加载器和参数。
            instance=new Profiles(store).get(getIntent().getStringExtra("version"));
            plan=store.plan(instance.base);pack=new ActivePack(home,instance);
            spec=plan.spec;
        }catch(Exception ex){Reports.exception(true,ex);Toast.makeText(this,Language.get("msg_invalid_version_data_repair_this_instance"),Toast.LENGTH_LONG).show();finish();return;}
        version=spec.id;index=spec.index;
        jdk=getIntent().getIntExtra("java",spec.java);
        jdk=Math.max(jdk,pack.minimum);
        renderer=getIntent().getIntExtra("r",spec.renderer);
        if(!spec.supports(jdk,renderer)){Reports.exception(true,new IOException("Java "+jdk+" / "+renderer));finish();return;}
        modern=spec.modern;
        sdl=spec.sdl;
        profile=getIntent().getStringExtra("profile");
        if(profile!=null&&!profile.matches("(?i)[0-9a-f]{32}")){finish();return;}
        localName=getIntent().getStringExtra("localName");
        String pid=profile==null?getIntent().getStringExtra("localId"):profile;
        if(pid==null||!pid.matches("(?i)[0-9a-f]{32}")||profile==null&&!Players.valid(localName)){finish();return;}
        try{
            game=Profiles.gameDir(home,pid,instance);java.nio.file.Files.createDirectories(game.toPath());
            File options=new File(game,"options.txt");
            Resolution.restore(options,spec);
            requested=Resolution.read(options);
        }catch(IOException ex){
            Toast.makeText(this,Language.get("msg_cannot_read_options_txt"),Toast.LENGTH_LONG).show();finish();return;
        }
        // requested 是游戏窗口尺寸，W、H 是实际渲染缓冲区尺寸。触控覆盖层另按手机屏幕布局。
        Resolution screen=DisplaySettings.screen(this);
        if(requested==null)requested=screen;
        int percent=Resolution.scale(getIntent().getIntExtra(DisplaySettings.SCALE,DisplaySettings.recommend(this)));
        // 早期客户端写死窗口大小，EGL 缓冲区必须匹配，否则只绘制左下角。
        Resolution buffer=plan.positional
            ?("com.mojang.rubydung.RubyDung".equals(plan.main)?new Resolution(1024,768):new Resolution(854,480))
            :requested.buffer(percent);
        W=CallbackBridge.windowWidth=buffer.w;H=CallbackBridge.windowHeight=buffer.h;
        Log.i("Boat_H2SO4Display",version+" screen="+screen+" game="+requested+" scale="+percent+" buffer="+buffer);
        rt=new File(home,"runtime/"+jdk);rt.mkdirs();
        logfile=spec.log;jna=spec.jna;
        Log.i(TAG,"Profile "+version+" Java "+jdk+" "+VersionSpec.RENDER[renderer]);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams params=getWindow().getAttributes();
        params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        getWindow().setAttributes(params);
        immersive();
        SurfaceView s=new SurfaceView(this);
        View display=s;
        if(sdl){
            TextureView view=new TextureView(this);
            view.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
                public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){
                    t.setDefaultBufferSize(W,H);
                    Surface surface=new Surface(t);
                    if(!started)begin(surface);
                    else if(attached){org.libsdl.app.SDLSurface.setNativeSurface(surface);CallbackBridge.setupBridgeWindow(surface);}
                }
                public boolean onSurfaceTextureDestroyed(SurfaceTexture t){return true;}
                public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
                public void onSurfaceTextureUpdated(SurfaceTexture t){if(loading!=null)loading.textureUpdated();}
            });
            display=view;setContentView(view);
        }else setContentView(s);
        try{
            TouchLayouts layouts=new TouchLayouts(home,instance.key);
            if(!layouts.ready()){Toast.makeText(this,Language.get("layout_required"),Toast.LENGTH_LONG).show();finish();return;}
            pad=new TouchPad(this,W,H,new File(game,"options.txt"),spec.inputQueue,layouts,null,false);
        }catch(IOException e){Toast.makeText(this,Language.get("layout_error"),Toast.LENGTH_LONG).show();finish();return;}
        pad.setVisibility(View.GONE);
        addContentView(pad,new FrameLayout.LayoutParams(-1,-1));
        keyboard=new GameKeyboard(this,pad,display);
        pad.keyboard=keyboard;
        addContentView(keyboard,new FrameLayout.LayoutParams(1,1));
        addContentView(keyboard.lens,new FrameLayout.LayoutParams(1,1,Gravity.LEFT|Gravity.TOP));
        loading=new GameLoading(this,display,pad,version);
        addContentView(loading,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout corner=new LinearLayout(this);corner.setOrientation(LinearLayout.VERTICAL);
        corner.setGravity(Gravity.LEFT);corner.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView mouse=watermark(),mark=watermark();
        mark.setText(AppVersion.label());pad.mouseLabel(mouse);
        corner.addView(mouse,-1,-2);corner.addView(mark,-2,-2);
        addContentView(corner,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM|Gravity.LEFT));
        CallbackBridge.listener=grab->{
            // Stop stale input immediately, even while the UI thread is still
            // processing a batch of Android touch events from the old screen.
            pad.cursor.grabbed=grab;
            runOnUiThread(()->pad.setGrab(grab));
        };
        status(Language.get("msg_preparing_to_launch"));
        if(!sdl){s.getHolder().setFixedSize(W,H);s.getHolder().addCallback(this);}
    }
    private TextView watermark(){
        TextView mark=new TextView(this);
        mark.setTextSize(10);mark.setTextColor(0x70ffffff);mark.setSingleLine();
        mark.setShadowLayer(2f,0,1,0x88000000);mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        mark.setIncludeFontPadding(false);mark.setPadding(0,0,0,0);return mark;
    }
    void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();else if(pad!=null)pad.releaseAll();}
    void status(String msg){
        Log.i(TAG,msg);
        runOnUiThread(()->loading.status(msg));
    }
    public void surfaceCreated(SurfaceHolder h){
        if(attached){
            if(sdl){org.libsdl.app.SDLSurface.setNativeSurface(h.getSurface());CallbackBridge.setupBridgeWindow(h.getSurface());}
            else JREUtils.setupBridgeWindow(h.getSurface());
        }
    }
    public void surfaceDestroyed(SurfaceHolder h){if(attached&&!sdl)JREUtils.releaseBridgeWindow();}
    public void surfaceChanged(SurfaceHolder h,int fmt,int w,int height){
        Log.i("Boat_H2SO4Display","surface="+w+"x"+height);
        if(w==W&&height==H)begin(h.getSurface());
    }
    // 切后台或重建窗口都可能再次触发 Surface 回调。每个游戏进程只启动一次 JVM，后续只重新绑定窗口。
    void begin(Surface screen){
        if(started)return;
        started=true;
        if(sdl){
            org.libsdl.app.SDL.initialize();
            org.libsdl.app.SDL.setContext(this);
            org.libsdl.app.SDLActivity.externalInitialize(new org.libsdl.app.SDLSurface(this),findViewById(android.R.id.content),screen);
        }
        new Thread(()->{
            try{
                prepareRuntime();
                List<String> cp=prepareGame();
                start(screen,cp);
            }catch(Throwable e){
                Reports.exception(true,e);
                runOnUiThread(this::finish);
            }
        },"MenuBoot").start();
    }
    void done(){setResult(RESULT_OK);finish();}
    public void onBackPressed(){
        back(false);
    }
    void back(boolean escapeKey){
        if(pad==null||loading.getVisibility()==View.VISIBLE)return;
        // 系统返回先收起软键盘，虚拟 Esc 则必须同时送达游戏，避免聊天或搜索框吞掉返回操作。
        keyboard.cancelCommands();
        if(keyboard.dismiss()&&!escapeKey)return;
        if(!pad.titleScreen()){pad.escape();return;}
        pad.settings.confirmExit(this,this::done);
    }
    protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request==CursorArt.REQUEST&&pad!=null)
            pad.art.result(result==RESULT_OK&&data!=null?data.getData():null);
    }
    protected void onPause(){
        if(pad==null){super.onPause();return;}
        keyboard.cancelCommands();
        pad.releaseAll();
        keyboard.reset();
        if(pad.playing)pad.escape();
        super.onPause();
    }
    public void onDestroy(){
        if(sdl&&game!=null)try{Resolution.restore(new File(game,"options.txt"),spec);}
        catch(IOException ex){Log.w(TAG,"Deferred resolution restore");}
        // 这里只结束独立的 :game 进程，让下一次启动能重新加载 JVM 和本地库。不要移到首页进程执行。
        super.onDestroy();android.os.Process.killProcess(android.os.Process.myPid());
    }

    void prepareRuntime() throws Exception {
        status(Language.get("msg_verifying_java")+jdk+Language.get("msg_and_graphics_components"));
        modernJars=RuntimeDepot.javaFiles(this,jdk);
    }
    List<String> prepareGame() throws Exception {
        status(Language.get("msg_preparing_launch_arguments"));
        List<String> cp=new ArrayList<>();
        // 先放启动桥接包和安卓适配的 LWJGL，再追加加载器及游戏依赖。调整类路径顺序可能让桌面版库抢先加载。
        File bridge=new File(home,"session-entry.jar");
        try(InputStream entry=getAssets().open("session-entry.jar")){
            Files.copy(entry,bridge.toPath(),StandardCopyOption.REPLACE_EXISTING);
        }
        cp.add(bridge.toString());
        if(modern){
            if(modernJars.isEmpty())throw new IOException(Language.get("msg_lwjgl_components_missing"));
            cp.addAll(modernJars);
        }else cp.add(rt+"/lwjgl-glfw-classes.jar");
        // Only the secondary button opts out for this launch. Runtime integrity
        // and the trusted version recipe remain independent of the game file scan.
        boolean skip=getIntent().getBooleanExtra("skipGameCheck",false);
        Reports.log("MC "+version+" · "+pack.main+" · Java "+jdk+" · "+VersionSpec.RENDER[renderer]+
            " · SDK "+android.os.Build.VERSION.SDK_INT+" · page "+Os.sysconf(android.system.OsConstants._SC_PAGESIZE));
        pack.stage(game);
        ActivePack.prepareLegacySplash(game,instance,renderer);
        pack.append("cp",cp);
        if(pack.main.startsWith("net.fabricmc.loader."))
            Reports.log("Fabric staging complete · "+instance.title()+" · libraries="+(cp.size()-(modern?modernJars.size():1)-1));
        for(VerifiedFiles.Item item:plan.core.values()){
            if(item.name.equals("assets/log_configs/"+logfile))
                verifiedLog=VerifiedFiles.valid(VerifiedFiles.child(home,item.name),item.hash);
            if(!item.name.endsWith(".jar"))continue;
            File f=VerifiedFiles.child(home,item.name);
            if(skip||VerifiedFiles.valid(f,item.hash))cp.add(f.getAbsolutePath());
        }
        File options=new File(game,"options.txt");
        if(!options.exists())Resolution.write(options,spec,null,SystemLanguages.forFirstWrite(this,instance,spec,options));
        if(renderer==0&&version.equals("1.7.2"))Resolution.legacyFramebuffer(options);
        // SDL maps mouse events to the requested window but clamps them to the
        // swapchain. Use matching sizes while playing, then restore the two fields.
        // SDL 的输入坐标受交换链尺寸限制。运行期间让窗口与缓冲区一致，退出时恢复玩家设置。
        if(sdl)Resolution.prepareSdl(options,spec,new Resolution(W,H));
        return cp;
    }
    static void env(String key,String val)throws Exception{Os.setenv(key,val,true);}
    boolean load(String path){return sdl?fcl.dlopen(path)!=0:JREUtils.dlopen(path);}
    void start(Surface surface,List<String> cp)throws Exception{
        status(Language.get("msg_starting_java")+jdk+"  ·  "+(sdl?"SDL3 / Vulkan":VersionSpec.RENDER[renderer]));
        // 在加载本地库前确定 Java、渲染器和依赖目录。Java 8 的 ARM64 库比新版多一层 aarch64。
        String nat=getApplicationInfo().nativeLibraryDir, jre=rt+"/jre", lib=jre+(jdk==8?"/lib/aarch64":"/lib");
        String gfx=RuntimeDepot.graphics(this,renderer);
        String gfxPath=nat.equals(gfx)?"":":"+gfx;
        String natives=(sdl?rt+"/sdl:":"")+(modern?rt+"/modern:":"")+nat+gfxPath;
        String jnaPath=jna.isEmpty()?nat:rt+"/jna/"+jna;
        String tmp=getCacheDir().getAbsolutePath();
        String path=lib+"/jli:"+lib+":/system/lib64:/vendor/lib64:/vendor/lib64/hw:"+nat+gfxPath;
        env("LD_LIBRARY_PATH",path);env("POJAV_NATIVEDIR",nat);
        env("JAVA_HOME",jre);env("HOME",home.toString());env("TMPDIR",tmp);
        env("PATH",jre+"/bin:"+Os.getenv("PATH"));
        env("FORCE_VSYNC","false");
        env("LIBGL_ES","3");env("POJAV_RENDERER",renderer==1?"opengles3_ltw":"opengles3");
        if(renderer==1)env("POJAVEXEC_EGL","libltw.so");
        env("LIBGL_MIPMAP","3");env("LIBGL_NOERROR","1");env("LIBGL_NOINTOVLHACK","1");env("LIBGL_NORMALIZE","1");
        env("AWTSTUB_WIDTH",""+W);env("AWTSTUB_HEIGHT",""+H);
        try(FileOutputStream log=new FileOutputStream(new File(game,"boot.log"))){log.flush();}
        if(sdl){
            if(renderer==2){
                env("POJAV_RENDERER","opengles3_mobileglues");
                env("LIBGL_EGL","libmobileglues.so");
                env("POJAVEXEC_EGL","libmobileglues.so");
                env("SDL_EGL_LIBRARY",gfx+"/libmobileglues.so");
                env("SDL_OPENGL_LIBRARY",gfx+"/libmobileglues.so");
            }
            env("VULKAN_DRIVER_SYSTEM","1");
            env("SDL_VIDEO_DRIVER","android");
            System.loadLibrary("fcl");
            System.load(rt+"/sdl/libpojavexec.so");
            System.loadLibrary("SDL3");
            fcl=new com.tungsten.fclauncher.bridge.FCLBridge();
            fcl.setLdLibraryPath(lib+"/server:"+path);
            fcl.redirectStdio(game+"/boot.log");
            fcl.chdir(game.toString());
            CallbackBridge.setupBridgeWindow(surface);
        }else{
            JREUtils.setLdLibraryPath(lib+"/server:"+path);
            Logger.begin(game+"/boot.log");
            JREUtils.chdir(game.toString());
            JREUtils.setupBridgeWindow(surface);
        }
        attached=true;
        CallbackBridge.nativeSetUseInputStackQueue(spec.inputQueue);
        CallbackBridge.nativeSendScreenSize(W,H);
        String gl=new String[]{"libgl4es_114.so","libltw.so","libmobileglues.so"}[renderer];
        if(!load(gfx+"/"+gl))throw new IOException(gl);
        for(String name:new String[]{"jli","server/libjvm","verify","java","net","nio","awt","awt_headless","freetype","fontmanager"}){
            String so=lib+(jdk==8&&name.equals("jli")?"/jli/":"/")+(name.contains("/")?name:"lib"+name)+".so";
            if(!load(so))Log.w(TAG,"load "+so);
        }
        for(File f:new File(lib).listFiles())if(f.getName().endsWith(".so"))load(f.getAbsolutePath());
        load(nat+"/libopenal.so");
        if(sdl){
            fcl.setupExitTrap(fcl);
            com.tungsten.fclauncher.bridge.FCLBridge.initializeHooks();
        }else{
            JREUtils.setupExitMethod(getApplicationContext());
            JREUtils.initializeHooks();
        }
        int manualMb=getIntent().getIntExtra(MemorySettings.EXTRA,0);
        HeapPolicy memory=MemorySettings.sample(this,spec);
        String[] heap=memory.flags(manualMb);
        Log.i("Boat_H2SO4Heap",(manualMb>0?"manual":"auto")+" "+heap[0]+" "+heap[1]+
            " available="+memory.available+" recommended="+memory.recommended);
        ArrayList<String> args=new ArrayList<>(Arrays.asList("java",heap[0],heap[1],"-XX:ActiveProcessorCount=6",
            "-Dminecraft.launcher.brand=Boat","-Dminecraft.launcher.version="+AppVersion.name.replace(" ",""),
            "-Djava.home="+jre,"-Djava.io.tmpdir="+tmp,"-Duser.home="+home,"-Duser.language=en","-Dos.name=Linux",
            "-Dos.version=Android-"+android.os.Build.VERSION.RELEASE,"-Djava.library.path="+natives+":"+lib,
            "-Djna.boot.library.path="+jnaPath,"-Dpojav.path.minecraft="+game,"-Dpojav.path.private.account="+home+"/empty",
            "-Dorg.lwjgl.opengl.libname="+gl,"-Dorg.lwjgl.freetype.libname="+(modern?rt+"/modern":nat)+"/libfreetype.so",
            "-Dorg.lwjgl.vulkan.libname=libvulkan.so","-Dglfwstub.windowWidth="+W,"-Dglfwstub.windowHeight="+H,
            "-Dglfwstub.initEgl=false",
            "-Djava.awt.headless=false","-Dcacio.managed.screensize="+W+"x"+H,
            "-Dcacio.font.fontmanager=sun.awt.X11FontManager","-Dcacio.font.fontscaler=sun.font.FreetypeFontScaler",
            "-Dlog4j2.formatMsgNoLookups=true"));
        if(verifiedLog)args.add("-Dlog4j.configurationFile="+home+"/assets/log_configs/"+logfile);
        if(jdk==8){
            Collections.addAll(args,"-Dawt.toolkit=net.java.openjdk.cacio.ctc.CTCToolkit",
                "-Djava.awt.graphicsenv=net.java.openjdk.cacio.ctc.CTCGraphicsEnvironment",
                "-Xbootclasspath/p:"+rt+"/cacio-shared-1.10-SNAPSHOT.jar:"+rt+"/cacio-androidnw-1.10-SNAPSHOT.jar:"+rt+"/ResConfHack.jar");
        }else{
        // LaunchWrapper and transformer libraries access the app class loader reflectively.
        if(!instance.parts.isEmpty()){
            for(String pkg:new String[]{"java.lang","java.io","java.nio","java.util.jar","java.util.zip","jdk.internal.loader"})
                args.add("--add-opens=java.base/"+pkg+"=ALL-UNNAMED");
        }
        if(jdk>=21)args.add("--enable-native-access=ALL-UNNAMED");
        if(jdk>=25)args.add("--sun-misc-unsafe-memory-access=allow");
        String cacio=jdk==25?"1.19.1":"1.18";
        Collections.addAll(args,"-Dawt.toolkit=com.github.caciocavallosilano.cacio.ctc.CTCToolkit",
            "-Djava.awt.graphicsenv=com.github.caciocavallosilano.cacio.ctc.CTCGraphicsEnvironment",
            "-Djava.system.class.loader=com.github.caciocavallosilano.cacio.ctc.CTCPreloadClassLoader",
            "-Xbootclasspath/a:"+rt+"/cacio-shared-"+cacio+"-SNAPSHOT.jar:"+rt+"/cacio-tta-"+cacio+"-SNAPSHOT.jar");
        for(String s:"java.awt java.awt.peer sun.awt.image sun.java2d java.awt.dnd.peer sun.awt sun.awt.event sun.awt.datatransfer sun.font".split(" "))
            args.add("--add-exports=java.desktop/"+s+"=ALL-UNNAMED");
        if(jdk<25)args.add("--add-exports=java.base/sun.security.action=ALL-UNNAMED");
        for(String s:"java.base/java.util java.desktop/java.awt java.desktop/sun.font java.desktop/sun.java2d java.base/java.lang.reflect java.base/java.net".split(" "))
            args.add("--add-opens="+s+"=ALL-UNNAMED");
        }
        if(pack.main.startsWith("net.fabricmc.loader.")){
            args.add("-Dfabric.gameJarPath.client="+VerifiedFiles.child(home,plan.client.name));
            if("release".equals(spec.type))args.add("-Dfabric.gameVersion="+version);
        }
        pack.append("jvm",args);
        // JVM 参数必须放在入口类之前，游戏参数放在入口类之后。两类参数混用会交给错误的解析器。
        List<String> extraJvm=instance.extras.jvmArgs(),extraGame=instance.extras.gameArgs();
        args.addAll(extraJvm);
        boolean sodium=getIntent().getBooleanExtra("sodiumEnabled",false);
        if(sodium&&!sdl)args.add("-Dorg.mcpel.launcher.h2so4.boot.nativeRenderer=true");
        if(ActivePack.sodiumCompatibility(args,version,sodium)){
            Log.i(TAG,"Sodium: Android LWJGL compatibility for "+version);
        }
        if(modern&&!sdl&&pack.main.startsWith("net.fabricmc.loader.")){
            // Keep this bootstrap out of the user's mods directory. It must run in
            // the same class loader as the game's native GLFW bindings.
            File init=new File(getCacheDir(),"boat-glfw-init.jar");
            try(InputStream stream=getAssets().open(init.getName())){
                Files.copy(stream,init.toPath(),StandardCopyOption.REPLACE_EXISTING);
            }
            String property="-Dfabric.addMods=",existing="";
            for(String arg:args)if(arg.startsWith(property))existing=arg.substring(property.length());
            args.add(property+init+(existing.isEmpty()?"":File.pathSeparator+existing));
        }
        File channel=new File(getCacheDir(),"boat-crosshair");
        if(pad.connect(channel))args.add("-Dboat.touch.channel="+channel);
        if(modern)args.add("-Dorg.mcpel.launcher.h2so4.boot.modEntry="+pack.main);
        Bundle session=null;
        if(profile!=null){
            session=getContentResolver().call(AccountProvider.URI,"play",profile,null);
            if(session==null)throw new IOException(Language.get("msg_session_expired_sign_in_again_398"));
        }
        // 通过管道把会话凭据交给 SessionStart，命令行只传描述符和占位符。不要把凭据写入日志。
        android.os.ParcelFileDescriptor[] pipe=android.os.ParcelFileDescriptor.createPipe();
        final String ticket=session==null?"0":session.getString("access");
        Thread writer=new Thread(()->{
            try(DataOutputStream out=new DataOutputStream(new android.os.ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]))){
                out.writeUTF(ticket);
            }catch(IOException ignored){}
        },"SessionPipe");
        writer.setDaemon(true);writer.start();
        // Bootstrap launchers use the unmodified version as a library lookup key.
        // 部分加载器用版本字符串定位依赖，带加载器时必须保留原始版本号。
        String displayVersion=instance.parts.isEmpty()?"Boat "+version:version;
        String entry=instance.parts.isEmpty()?plan.main:pack.main;
        String player=session==null?localName:session.getString("name");
        String uuid=session==null?UUID.nameUUIDFromBytes(("OfflinePlayer:"+localName).getBytes("UTF-8")).toString().replace("-",""):profile;
        Collections.addAll(args,"-Dorg.mcpel.launcher.h2so4.boot.fd="+pipe[0].getFd(),"-Dorg.mcpel.launcher.h2so4.boot.entry="+(modern?"org.mcpel.launcher.h2so4.boot.Start":entry),
            "-cp",String.join(":",cp),"org.mcpel.launcher.h2so4.boot.SessionStart");
        if(plan.virtual){
            File assets=new GameStore(home,n->getAssets().open(n)).legacyAssets(plan,game);
            if(plan.positional)Collections.addAll(args,player,"via-pipe");
            else Collections.addAll(args,"--username",player,"--version",displayVersion);
            if(plan.session)Collections.addAll(args,"--session","via-pipe");
            else if(!plan.positional)Collections.addAll(args,"--uuid",uuid,"--accessToken","via-pipe");
            if(!entry.equals("com.mojang.rubydung.RubyDung"))
                Collections.addAll(args,"--gameDir",game.toString(),"--assetsDir",assets.toString());
            if(plan.alpha)Collections.addAll(args,"--tweakClass","net.minecraft.launchwrapper.AlphaVanillaTweaker");
            // 1.6～1.7 早期版本仍用旧资源目录，但已可从启动参数设置窗口尺寸。
            if(!plan.positional&&"net.minecraft.client.main.Main".equals(plan.main))
                Collections.addAll(args,"--width",String.valueOf(W),"--height",String.valueOf(H));
        }else{
        Collections.addAll(args,"--username",player,"--version",displayVersion,"--gameDir",game.toString(),"--assetsDir",home+"/assets",
            "--assetIndex",index,"--uuid",uuid,
            "--accessToken","via-pipe","--width",""+(sdl?W:requested.w),"--height",""+(sdl?H:requested.h));
        if(session!=null&&spec.clientId){
            Collections.addAll(args,"--clientId",session.getString("client"));
            if(!session.getString("xuid","").isEmpty())Collections.addAll(args,"--xuid",session.getString("xuid"));
        }
        if(spec.userType)Collections.addAll(args,"--userType",session==null?"mojang":"msa");
        if(spec.legacy)Collections.addAll(args,"--userProperties","{}");
        else Collections.addAll(args,"--versionType","Boat");
        }
        pack.append("game",args);
        if(session==null)extraGame.removeIf(a->a.equalsIgnoreCase("--disableMultiplayer")||a.equalsIgnoreCase("--disableMultiplayer=true"));
        args.addAll(extraGame);
        String world=getIntent().getStringExtra("quickWorld");
        if(world!=null)org.mcpel.launcher.h2so4.content.WorldLaunch.append(args,game,spec.quickPlay,world);
        Log.i(TAG,"Extra arguments JVM="+extraJvm.size()+" game="+extraGame.size());
        Log.i(TAG,"Starting Minecraft "+entry);
        Reports.log("JVM start · "+entry+" · "+heap[1]+" · available="+memory.available+" MiB");
        runOnUiThread(loading::watch);
        args.add(1,"-Dorg.mcpel.launcher.h2so4.boot.normal="+Reports.f("game-exit").getAbsolutePath());
        int exit;
        try{exit=VMLauncher.launchJVM(args.toArray(new String[0]));}
        finally{pipe[0].close();}
        // 旧版启动包装器有时会吞掉异常并返回 0，需要结合启动日志判断是否真正正常退出。
        if(exit==0&&plan.virtual){
            String tail=ReportText.tail(new File(game,"boot.log"),24576);
            if(ReportText.wrapperFailed(tail))exit=1;
        }
        Reports.nativeExit(exit);
        if(exit==0)runOnUiThread(this::done);
        else runOnUiThread(this::finish);
    }
}

