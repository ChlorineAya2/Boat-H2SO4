package org.mcpel.launcher.h2so4.game;

import android.app.*;
import org.mcpel.launcher.h2so4.game.ControlLayout.Button;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.zip.*;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.app.*;
import static org.mcpel.launcher.h2so4.app.Language.get;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

/** A full-size preview. Drag events never enter the game's input bridge. */
public final class LayoutEditor extends Activity {
    private Session session;
    protected void attachBaseContext(Context base){super.attachBaseContext(BoatApp.local(base));}
    private static void fullscreen(Window window){
        WindowManager.LayoutParams attr=window.getAttributes();
        attr.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        window.setAttributes(attr);window.getDecorView().setSystemUiVisibility(5894);
    }
    public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused)fullscreen(getWindow());}
    public void onCreate(Bundle state){
        super.onCreate(state);setResult(RESULT_CANCELED,getIntent());fullscreen(getWindow());
        session=new Session(this,null);session.open(getIntent(),state);
    }
    protected void onSaveInstanceState(Bundle state){
        session.onSaveInstanceState(state);super.onSaveInstanceState(state);
    }
    public void onBackPressed(){session.onBackPressed();}

    // Outside Minecraft, use its local title panorama. Never store pictures of a player's world or chat.
    private static void preview(Activity host,FrameLayout root,String key){
        ImageView image=new ImageView(host);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setBackgroundColor(0xff25435a);root.addView(image,-1,-1);
        new Thread(()->{
            Bitmap bitmap=null;
            try{
                File files=host.getFilesDir();
                GameStore store=new GameStore(files,n->host.getAssets().open(n));
                String base=new Profiles(store).get(key).base;
                GameStore.Plan plan=store.plan(base);
                try{
                    File panorama=store.titlePanorama(plan);
                    if(panorama!=null){
                        BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
                        BitmapFactory.decodeFile(panorama.getPath(),opt);
                        if(previewSize(opt))bitmap=BitmapFactory.decodeFile(panorama.getPath(),opt);
                    }
                }catch(Exception ignored){}
                if(bitmap==null)try(ZipFile zip=new ZipFile(VerifiedFiles.child(files,plan.client.name))){
                    for(String path:new String[]{"assets/minecraft/textures/gui/title/background/panorama_0.png",
                            "title/bg/panorama0.png","title/bg/panorama_0.png"}){
                        ZipEntry e=zip.getEntry(path);
                        if(e==null||e.getSize()>8388608)continue;
                        BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
                        try(InputStream in=zip.getInputStream(e)){BitmapFactory.decodeStream(in,null,opt);}
                        if(!previewSize(opt))continue;
                        try(InputStream in=zip.getInputStream(e)){bitmap=BitmapFactory.decodeStream(in,null,opt);}
                        if(bitmap!=null)break;
                    }
                }
            }catch(Exception ignored){}
            boolean fallback=bitmap==null;
            if(fallback)try(InputStream in=host.getAssets().open(SkyPhase.now().island())){
                bitmap=BitmapFactory.decodeStream(in);
            }catch(IOException ignored){}
            Bitmap result=bitmap;
            host.runOnUiThread(()->{
                if(host.isDestroyed()||host.isFinishing())return;
                if(fallback)image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setImageBitmap(result);
            });
        },"LayoutPanorama").start();
    }
    private static boolean previewSize(BitmapFactory.Options opt){
        if(opt.outWidth<16||opt.outHeight<16||opt.outWidth>4096||opt.outHeight>4096)return false;
        opt.inJustDecodeBounds=false;opt.inSampleSize=1;
        while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>1024)opt.inSampleSize*=2;
        return true;
    }

    // An in-game editor must not start another activity or detach Minecraft's rendering surface.
    // 实例固定，编辑的场景可以独立切换。切换不会改变游戏本身的鼠标捕获状态。
    static void editLive(TouchPad pad,int plan,boolean game){
        pad.releaseAll();
        Intent args=new Intent().putExtra("instance",pad.layouts.key).putExtra("game",game)
            .putExtra("plan",plan).putExtra("width",pad.inputWidth).putExtra("height",pad.inputHeight)
            .putExtra("options",pad.options.getPath());
        new Session((Activity)pad.getContext(),pad).open(args,null);
    }
    private static final class Session {
        private EditorToolbar tools;
        private boolean batch;
        private boolean testing;
        private String fresh;
        private final java.util.Deque<String> outputs=new java.util.ArrayDeque<>();
        private TextView console;
        private int switchPlan=-1;
        private final java.util.Map<Integer,String> crossCopies=new java.util.LinkedHashMap<>();
        private final java.util.Set<String> selected=new java.util.LinkedHashSet<>();
        private Tool hand,handMode,batchCount;
        private boolean changed;
        private final java.util.Set<String> conflicts=new java.util.LinkedHashSet<>();
        private TouchLayouts data;
        private BoatColors colors;
        private Board board;

        final Activity host;
        final TouchPad live;
        Dialog overlay;
        boolean movedHandle;
        private Integer pendingTransparency;
        Session(Activity host,TouchPad live){this.host=host;this.live=live;}
        private int dp(int n){return Math.round(n*host.getResources().getDisplayMetrics().density);}
        void finish(){if(live==null)host.finish();else if(overlay!=null)overlay.dismiss();}
        void open(Intent i,Bundle state){
            boolean game=i.getBooleanExtra("game",false);
            try{
                data=new TouchLayouts(host.getFilesDir(),i.getStringExtra("instance"));
                int id=i.getIntExtra("plan",0);
                if(data.needsRecovery()||live!=null&&!data.ready())throw new IOException("Invalid layout");
                // 编辑会话持有独立的布局副本。默认方案只能复制后编辑，取消编辑时直接丢弃草稿。
                TouchLayouts.Plan draft=live!=null&&id==0?data.group(game).create():data.group(game).plans.get(id);
                if(draft==null||draft.id==TouchLayouts.DEFAULT)throw new IOException("Missing plan");
                if(state!=null&&state.containsKey("draft")){
                    draft.restore(new org.json.JSONObject(state.getString("draft")));changed=true;
                    draft.customName=state.getString("draftName",draft.customName);
                    draft.description=state.getString("draftDescription",draft.description);
                }
                if(state!=null&&state.containsKey("shortcut")){
                    data.handle.restore(new org.json.JSONObject(state.getString("shortcut")));movedHandle=true;
                }
                board=new Board(i,draft,game);
                fresh=host.getSharedPreferences("layout-highlights",0).getString(highlightKey(game,draft.id),null);
                if(state!=null&&state.containsKey("handleTransparency")){
                    pendingTransparency=state.getInt("handleTransparency");
                    board.settings.handleTransparency=pendingTransparency;
                }
            }catch(Exception e){Toast.makeText(host,get("layout_error"),Toast.LENGTH_LONG).show();finish();return;}
            colors=new BoatColors(host);
            FrameLayout root=new FrameLayout(host);
            if(live==null)preview(host,root,data.key);
            View shade=new View(host);shade.setBackgroundColor(0x75000000);
            root.addView(shade,-1,-1);
            root.addView(board,-1,-1);
            console=new TextView(host);console.setBackground(round(0xb0000000));console.setTextColor(Color.WHITE);
            console.setTextSize(13);console.setPadding(dp(14),dp(6),dp(14),dp(6));console.setVisibility(View.GONE);
            console.setMaxLines(5);console.setEllipsize(android.text.TextUtils.TruncateAt.END);
            root.addView(console,new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
            tools=new EditorToolbar(host,colors,board.keys().bar,()->changed=true);
            toolbar();
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.LEFT);
            lp.setMargins(dp(8),dp(8),dp(8),dp(8));
            root.addView(tools,lp);
            root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->tools.place());
            if(live==null)host.setContentView(root);
            else{
                overlay=new Dialog(host,colors.dark?android.R.style.Theme_Material_NoActionBar_Fullscreen:
                    android.R.style.Theme_Material_Light_NoActionBar_Fullscreen){
                    @Override public void onBackPressed(){Session.this.onBackPressed();}
                };
                overlay.setOwnerActivity(host);
                overlay.setCanceledOnTouchOutside(false);
                overlay.setContentView(root);
                Window window=overlay.getWindow();
                window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
                fullscreen(window);
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                overlay.setOnDismissListener(d->{live.setVisibility(View.VISIBLE);live.invalidate();});
                overlay.show();window.setLayout(-1,-1);
                live.setVisibility(View.INVISIBLE);
            }
            Toast.makeText(host,get("layout_drag"),Toast.LENGTH_SHORT).show();
        }
        protected void onSaveInstanceState(Bundle state){
            if(changed)try{
                state.putString("draft",board.editing.encode().toString());
                state.putString("draftName",board.editing.customName);
                state.putString("draftDescription",board.editing.description);
            }
            catch(org.json.JSONException ignored){}
            if(movedHandle)try{state.putString("shortcut",data.handle.encode().toString());}catch(org.json.JSONException ignored){}
            if(pendingTransparency!=null)state.putInt("handleTransparency",pendingTransparency);
        }
        GradientDrawable round(int color){
            GradientDrawable shape=new GradientDrawable();shape.setColor(color);shape.setCornerRadius(dp(28));return shape;
        }
        void toolbar(){
            tools.clearTools();
            if(testing){
                button("close",get("test_stop"),true,()->testMode(false));return;
            }
            button("close",get("msg_cancel"),false,this::onBackPressed);
            if(batch){
                batchCount=button("trash",get("layout_batch")+" (0)",true,()->{
                    if(!selected.isEmpty())confirm(new java.util.LinkedHashSet<>(selected),null);
                });
                batchCount.setEnabled(false);batchCount.setAlpha(.45f);
            }else{
                button("add",get("tool_add"),false,this::add);
                button("multi",get("tool_batch"),false,()->batch(true));
                button("edit",get("layout_rename"),false,this::editDetails);
                hand=button("eye","",false,()->{
                    board.previewLeft=!board.left();
                    handLabel();board.layoutButtons();board.invalidate();
                });
                handMode=button("reflect","",false,this::chooseHand);
                handLabel();
                button("reset",get("tool_reset"),false,()->{
                    board.editing.reset();board.previewLeft=null;handLabel();refresh();
                });
                button("check",get("msg_save"),true,this::save);
                button("play",get("test_start"),false,()->testMode(true));
                if(live!=null)button("game",get(board.playing?"layout_menu":"layout_game"),false,()->targetPlan(id->{
                    if(!changed){switchTo(id);return;}
                    BoatDialogs.builder(host).setTitle(get("scene_save"))
                        .setNegativeButton(get("msg_cancel"),null)
                        .setPositiveButton(get("msg_save"),(d,n)->{switchPlan=id;save();}).show();
                }));
            }
        }
        void switchTo(int id){
            finish();
            live.post(()->{if(live.isAttachedToWindow())editLive(live,id,!board.playing);});
        }
        void targetPlan(java.util.function.IntConsumer choose){
            TouchLayouts.Group group=data.group(!board.playing);
            java.util.List<Integer> ids=new java.util.ArrayList<>();
            java.util.List<String> names=new java.util.ArrayList<>();
            for(int id:group.plans.keySet())if(id!=TouchLayouts.DEFAULT){
                ids.add(id);names.add(LayoutPage.name(group,id));
            }
            if(!group.full()){ids.add(0);names.add("＋ "+get("layout_create"));}
            BoatDialogs.builder(host).setTitle(get(board.playing?"layout_menu":"layout_game"))
                .setItems(names.toArray(new String[0]),(d,i)->choose.accept(ids.get(i)))
                .setNegativeButton(get("msg_cancel"),null).show();
        }
        String highlightKey(boolean game,int plan){return data.key+"/"+game+"/"+plan;}
        void duplicate(String id,String action,boolean other){
            if(LayoutKeys.MOVE.equals(id))return;
            if(other){targetPlan(n->copyKey(id,action,n));return;}
            copyKey(id,action,-1);
        }
        void copyKey(String id,String action,int target){
            boolean other=target>=0;
            TouchLayouts.Group group=data.group(other?!board.playing:board.playing);
            TouchLayouts.Plan dest=!other?board.editing:target==0?group.create():group.plans.get(target);
            if(dest==null||dest.id==TouchLayouts.DEFAULT)return;
            String copy=dest.keys.duplicate(board.keys(),id,action,other?!board.playing:board.playing);
            if(copy==null){Toast.makeText(host,get("layout_key_limit"),Toast.LENGTH_SHORT).show();return;}
            for(Button b:board.buttons)if(b.id.equals(id)){
                float x=b.x;
                if(!other){
                    float shift=2*b.w+8;
                    x=ControlLayout.bound(b.x+shift+b.edgeX<board.width?b.x+shift:b.x-shift,board.width,b.edgeX);
                }
                dest.center(copy,100*x/board.width,b.y/6,other?dest.keys.hand.left(board.hotbar.leftHand):board.left());
                break;
            }
            if(other){
                crossCopies.put(dest.id,copy);
                CustomKey key=board.keys().custom.get(id);
                String note=board.playing&&key!=null&&key.repeat?get("copy_repeat_off"):get("copy_save_hint");
                Toast.makeText(host,LayoutPage.name(group,dest.id)+" · "+note,Toast.LENGTH_LONG).show();
            }else fresh=copy;
            refresh();
        }
        void testMode(boolean on){
            testing=on;outputs.clear();console.setText(get("test_tip"));
            console.setVisibility(on?View.VISIBLE:View.GONE);toolbar();board.invalidate();
        }
        void editDetails(){
            TouchLayouts.Group group=data.group(board.playing);
            int id=board.editing.id;
            String old=LayoutPage.name(group,id);
            LinearLayout body=new LinearLayout(host);
            body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(20),dp(2),dp(20),dp(6));
            EditText field=new EditText(host);field.setSingleLine();field.setTextSize(16);
            field.setHint(get("layout_name"));field.setContentDescription(get("layout_name"));
            field.setTextColor(colors.FG);field.setBackground(round(colors.CARD));
            field.setPadding(dp(16),0,dp(16),0);field.setText(old);field.selectAll();
            field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT|
                android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            body.addView(field,-1,dp(50));
            TextView hint=new TextView(host);hint.setText(get("layout_rename_hint"));
            hint.setTextColor(colors.MUTED);hint.setTextSize(13);hint.setPadding(dp(8),dp(10),dp(8),0);
            body.addView(hint,-1,-2);
            LinearLayout line=new LinearLayout(host);line.setGravity(Gravity.CENTER_VERTICAL);
            line.setPadding(dp(8),dp(14),dp(8),dp(6));body.addView(line,-1,-2);
            TextView caption=new TextView(host);caption.setText(get("layout_description"));
            caption.setTextSize(15);caption.setTextColor(colors.FG);
            line.addView(caption,new LinearLayout.LayoutParams(0,-2,1));
            TextView count=new TextView(host);count.setTextSize(13);line.addView(count,-2,-2);
            EditText note=new EditText(host);note.setTextSize(15);note.setTextColor(colors.FG);
            note.setBackground(round(colors.CARD));note.setPadding(dp(16),dp(10),dp(16),dp(10));
            note.setHint(get("layout_no_description"));note.setHintTextColor(colors.MUTED);
            note.setContentDescription(get("layout_description"));
            note.setSingleLine(false);note.setMinLines(2);note.setMaxLines(4);
            note.setGravity(Gravity.START|Gravity.TOP);
            note.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
            body.addView(note,-1,-2);
            TextView rule=new TextView(host);rule.setText(get("layout_description_rule"));
            rule.setTextSize(13);rule.setPadding(dp(8),dp(6),dp(8),0);body.addView(rule,-1,-2);
            TextView title=new TextView(host);title.setText(get("layout_details"));
            title.setTextColor(colors.FG);title.setTextSize(17);title.setIncludeFontPadding(false);
            title.setPadding(dp(24),dp(9),dp(24),dp(5));
            AlertDialog d=BoatDialogs.builder(host).setCustomTitle(title)
                .setView(DialogScroll.wrap(body)).setNegativeButton(get("msg_cancel"),null)
                .setPositiveButton(get("msg_done"),null).show();
            note.addTextChangedListener(new android.text.TextWatcher(){
                public void beforeTextChanged(CharSequence s,int start,int n,int after){}
                public void onTextChanged(CharSequence s,int start,int before,int n){}
                public void afterTextChanged(android.text.Editable s){
                    int n=PlanDescription.count(s.toString());
                    boolean valid=n<=PlanDescription.LIMIT;
                    count.setText(n+" / "+PlanDescription.LIMIT);
                    count.setTextColor(valid?colors.MUTED:colors.ERROR);
                    rule.setTextColor(valid?colors.MUTED:colors.ERROR);
                    d.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(valid);
                    d.getButton(AlertDialog.BUTTON_POSITIVE).setAlpha(valid?1f:.4f);
                }
            });
            note.setText(board.editing.description);
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                String requested=field.getText().toString().trim();
                if(requested.isEmpty()){field.setError(get("layout_name_empty"));return;}
                String text=PlanDescription.clean(note.getText().toString());
                if(PlanDescription.count(text)>PlanDescription.LIMIT)return;
                if(!text.equals(board.editing.description)){board.editing.description=text;changed=true;}
                if(!old.equals(requested)){
                    String actual=group.rename(id,requested);
                    changed=true;
                    Toast.makeText(host,get("layout_name")+" · "+actual,Toast.LENGTH_SHORT).show();
                }
                d.dismiss();
            });
        }
        void handLabel(){
            if(hand==null||handMode==null)return;
            hand.setText(get(board.left()?"preview_left":"preview_right"));
            handMode.setText(get(board.keys().hand.label));
            handMode.setContentDescription(get("layout_hand")+" · "+handMode.label.getText());
        }
        void chooseHand(){
            LayoutKeys.Hand[] modes=LayoutKeys.Hand.values();
            String[] names=new String[modes.length];
            for(int n=0;n<modes.length;n++)names[n]=get(modes[n].label);
            BoatDialogs.builder(host).setTitle(get("layout_hand"))
                .setSingleChoiceItems(names,board.keys().hand.ordinal(),(dialog,n)->{
                    board.keys().hand=modes[n];board.previewLeft=null;
                    handLabel();refresh();dialog.dismiss();
                }).setNegativeButton(get("msg_cancel"),null).show();
        }
        void batch(boolean on){
            batch=on;selected.clear();toolbar();board.invalidate();
        }
        void refresh(){changed=true;board.layoutButtons();board.invalidate();}
        void createCustom(){
            if(board.keys().added.size()>=100){Toast.makeText(host,get("layout_key_limit"),Toast.LENGTH_SHORT).show();return;}
            new KeyPicker(host,board,java.util.Collections.emptyList(),codes->{
                String label=codes.isEmpty()?get("new_key"):KeyPicker.shortName(codes.get(0));
                String id=board.keys().addCustom(CustomKey.draft(label,codes));
                if(id==null){Toast.makeText(host,get("layout_key_limit"),Toast.LENGTH_SHORT).show();return;}
                fresh=id;board.layoutButtons();board.invalidate();
                KeySheet.create(host,board,id,this::refresh);
            });
        }
        void add(){
            KeySheet.choose(host,board,this::createCustom,action->{
                String id=board.keys().add(action,board.playing,board.settings.grid,board.settings.swap);
                if(id==null){Toast.makeText(host,get("layout_key_limit"),Toast.LENGTH_SHORT).show();return;}
                fresh=id;
                if(id.startsWith("+")){
                    float r=ControlLayout.radius(action)+4;
                    float x=board.width/2,y=300;
                    // Place repeat actions in a free area instead of stacking them.
                    search:for(int ring=0;ring<10;ring++){
                        for(int row=-ring;row<=ring;row++)for(int col=-ring;col<=ring;col++){
                            if(Math.max(Math.abs(row),Math.abs(col))!=ring)continue;
                            float px=board.width/2+col*94,py=300+row*94;
                            if(px<r||px>board.width-r||py<r||py>600-r||board.occupied(px,py,r))continue;
                            x=px;y=py;break search;
                        }
                    }
                    board.editing.move(id,board.mirror(x),y,board.width,ControlLayout.radius(action)+(square(action)?3:2));
                }
                refresh();
            });
        }
        void confirm(java.util.Set<String> ids,Dialog sheet){
            BoatDialogs.builder(host).setTitle(get("layout_confirm_delete"))
                .setMessage(get("layout_delete_count")+" "+ids.size())
                .setNegativeButton(get("msg_cancel"),null)
                .setPositiveButton(get("delete14"),(d,n)->{
                    if(sheet!=null)sheet.dismiss();
                    for(String id:ids)board.editing.remove(id);
                    if(batch)batch(false);
                    refresh();
                }).show();
        }
        private final class Tool extends LinearLayout {
            final TextView label;
            Tool(String icon,String name,boolean filled,Runnable task){
                super(host);
                setOrientation(VERTICAL);setGravity(Gravity.CENTER);
                int ink=filled?colors.ON_ACC:colors.ACC;
                int side=EditorToolbar.ICON;
                addView(new org.mcpel.launcher.h2so4.home.Glyph(host,icon,ink,side),dp(side),dp(side));
                label=new TextView(host);label.setSingleLine();label.setGravity(Gravity.CENTER);
                label.setTextColor(ink);label.setIncludeFontPadding(false);label.setPadding(dp(9),0,dp(9),0);
                label.setHorizontallyScrolling(false);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
                label.setAutoSizeTextTypeUniformWithConfiguration(6,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                addView(label,-1,dp(21));setText(name);
                int bg=filled?colors.ACC:icon.equals("reflect")?colors.TINT:0;
                GradientDrawable surface=round(bg),mask=round(Color.WHITE);
                surface.setCornerRadius(dp(18));mask.setCornerRadius(dp(18));
                setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf(0x26000000),surface,mask));
                setOnClickListener(view->task.run());
            }
            void setText(String text){label.setText(text);setContentDescription(text);}
        }
        Tool button(String icon,String label,boolean filled,Runnable task){
            Tool tool=new Tool(icon,label,filled,task);
            tools.addTool(tool);return tool;
        }
        void save(){
            int target=switchPlan;switchPlan=-1;
            String names=board.findOverlaps();
            if(!names.isEmpty()){
                board.invalidate();
                BoatDialogs.builder(host).setTitle(get("key_overlaps"))
                    .setMessage(names+"\n\n"+get("key_adjust_hint"))
                    .setNegativeButton(get("key_adjust"),null)
                    .setPositiveButton(get("key_force"),(d,i)->write(target)).show();
                return;
            }
            write(target);
        }
        void write(int target){
            try{
                // 游戏内保存时立即选用编辑的方案。启动器中只保存修改，是否启用由玩家在列表里决定。
                if(live!=null)data.group(board.playing).select(board.editing.id);
                if(movedHandle)data.saveHandle();
                data.save();
                SharedPreferences.Editor marks=host.getSharedPreferences("layout-highlights",0).edit();
                crossCopies.forEach((id,key)->marks.putString(highlightKey(!board.playing,id),key));marks.apply();
                // 悬浮窗属于全局设置。只在保存布局成功后写入，并同步游戏中正在显示的悬浮窗。
                if(pendingTransparency!=null)
                    (live==null?board:live).settings.saveHandleTransparency(pendingTransparency);
                if(live==null)host.setResult(RESULT_OK,host.getIntent());
                else live.applyLayouts(data);
                if(target>=0&&live!=null)switchTo(target);else finish();
            }catch(IOException e){Toast.makeText(host,get("layout_error"),Toast.LENGTH_LONG).show();}
        }
        public void onBackPressed(){
            if(testing){testMode(false);return;}
            if(batch){batch(false);return;}
            if(!changed){finish();return;}
            BoatDialogs.builder(host).setTitle(get("layout_discard"))
                .setNegativeButton(get("msg_cancel"),null)
                .setPositiveButton(get("layout_leave"),(d,i)->finish()).show();
        }

        private final class Board extends TouchPad {
            int pointer=-1;
            String moving;
            float offsetX,offsetY,margin,marginY,fromX,fromY;
            boolean dragged;
            Board(Intent i,TouchLayouts.Plan draft,boolean game){
                super(host,i.getIntExtra("width",1280),i.getIntExtra("height",720),
                    new File(i.getStringExtra("options")),false,Session.this.data,draft,game);
            }
            protected void onAttachedToWindow(){
                super.onAttachedToWindow();
                if(live!=null){
                    offhand=live.offhand;
                    if(live.hotbar.applied>0)hotbar.layout(inputWidth,inputHeight,live.hotbar.applied);
                    layoutButtons();
                }
                handLabel();
            }
            boolean occupied(float x,float y,float r){
                if(Math.hypot(x-handleX,y-handleY)<37+r)return true;
                if(hasMove&&Math.abs(moveX-x)<moveEdge+r&&Math.abs(moveY-y)<moveEdge+r)return true;
                for(Button b:buttons)if(Math.hypot(b.x-x,b.y-y)<r+b.edge)return true;
                return false;
            }
            @Override void layoutButtons(){
                super.layoutButtons();
                // 尺寸、位置、镜像或 GUI 缩放更新后立即标红，无需先点保存。
                conflicts.clear();
                if(geometry!=null)conflicts.addAll(geometry.conflicts());
            }
            // 按实际控件轮廓查重叠，十字键或摇杆作为整体参与。标记冲突供玩家调整，仍允许强制保存。
            String findOverlaps(){
                conflicts.clear();
                if(geometry==null)return "";
                conflicts.addAll(geometry.conflicts());
                if(conflicts.isEmpty())return "";
                java.util.Map<String,String> names=new java.util.LinkedHashMap<>();
                names.put(SETTINGS,get("touch_title"));
                if(hasMove)names.put(MOVE,caption(MOVE));
                java.util.Map<String,Integer> counts=new java.util.HashMap<>();
                for(Button b:buttons){
                    String label=settings.labels.getOrDefault(b.action,caption(b.action)).replace('\n',' ');
                    if(b.action.startsWith("hotbar."))label=get("touch_slot")+" "+label;
                    int n=counts.merge(label,1,Integer::sum);
                    names.put(b.id,n>1?label+" #"+n:label);
                }
                java.util.List<String> labels=new java.util.ArrayList<>();
                for(String id:conflicts)labels.add(names.get(id));
                return String.join("  ·  ",labels);
            }
            protected void onDraw(Canvas c){
                super.onDraw(c);
                c.save();c.scale(scale,scale);
                if(hasMove&&(MOVE.equals(fresh)||MOVE.equals(moving)||selected.contains(MOVE))){
                    outline(true);paint.setColor(0xffabffda);paint.setStrokeWidth(4);
                    c.drawRoundRect(moveX-moveEdge-6,moveY-moveEdge-6,moveX+moveEdge+6,moveY+moveEdge+6,12,12,paint);
                }
                for(Button b:buttons)if(b.id.equals(fresh)||b.id.equals(moving)||selected.contains(b.id)){
                    outline(true);paint.setColor(0xffabffda);paint.setStrokeWidth(4);
                    c.drawRoundRect(b.x-b.w-8,b.y-b.h-8,b.x+b.w+8,b.y+b.h+8,12,12,paint);
                }
                if(!conflicts.isEmpty()){
                    paint.setStyle(Paint.Style.STROKE);paint.setColor(0xffffa7a4);paint.setStrokeWidth(4);
                    if(conflicts.contains(SETTINGS))c.drawRoundRect(handleX-33,handleY-33,handleX+33,handleY+33,18,18,paint);
                    if(conflicts.contains(MOVE))c.drawRoundRect(moveX-moveEdge,moveY-moveEdge,moveX+moveEdge,moveY+moveEdge,12,12,paint);
                    for(Button b:buttons)if(conflicts.contains(b.id)){
                        float r=b.r+3,k=r*b.style.round/100f;
                        c.drawRoundRect(b.x-b.w-3,b.y-b.h-3,b.x+b.w+3,b.y+b.h+3,k,k,paint);
                    }
                }
                c.restore();
            }
            void tapped(String id){
                if(SETTINGS.equals(id)){
                    if(!batch)KeySheet.editHandle(host,this,()->{
                        pendingTransparency=settings.handleTransparency;changed=true;
                    });
                    return;
                }
                if(batch){
                    if(!selected.add(id))selected.remove(id);
                    batchCount.setText(get("layout_batch")+" ("+selected.size()+")");
                    batchCount.setEnabled(!selected.isEmpty());batchCount.setAlpha(selected.isEmpty()?.45f:1f);invalidate();
                    return;
                }
                String action=actionOf(id);
                KeySheet.edit(host,this,id,action,Session.this::refresh,
                    sheet->confirm(java.util.Collections.singleton(id),sheet),other->duplicate(id,action,other));
            }
            String actionOf(String id){
                for(Button b:buttons)if(b.id.equals(id))return b.action;
                return id;
            }
            // 测试只解析绑定，不调用游戏输入桥，也不执行指令。固定五行，长按不会堆积历史。
            void test(float x,float y){
                String action=hit(x,y);
                if(action==null||LOOK.equals(action)||CLICK.equals(action))return;
                if(MOVE.equals(action)){
                    int mask=directions((x-moveX)/moveScale,(y-moveY)/moveScale,settings.grid,settings.deadZone*.6f);
                    if(settings.grid&&cell(x,y)==4)action=centerAction();
                    else{
                        java.util.List<String> out=new java.util.ArrayList<>();
                        for(int i=0;i<4;i++)if((mask&(1<<i))!=0)out.add(describe(DIRECTIONS[i]));
                        record(out.isEmpty()?get("stick_dead"):String.join(" + ",out));return;
                    }
                }
                record(describe(action));
            }
            String describe(String a){
                if(SETTINGS.equals(a))return get("touch_title");
                CustomKey key=keys().custom.get(a);
                if(key!=null){
                    String out=KeyPicker.summary(key.codes);
                    if(key.ime)out+="  "+get("key_ime");
                    if(!key.text.isEmpty())out+="  «"+key.text+"»";
                    if(!key.commands.isEmpty()){
                        QuickCommands book=new QuickCommands(host,this);
                        for(String command:key.commands)out+="  "+book.label(command);
                    }
                    return key.name.replace('\n',' ')+" → "+out+(key.repeat?" × "+key.ticks+" tick":"");
                }
                int code=bindings.getOrDefault(a,-1);
                return caption(a)+(wheelDirection(a)!=0?"": " → "+(code==256?"Esc":CustomKey.allowed(code)?KeyPicker.full(code):String.valueOf(code)));
            }
            void record(String line){
                if(outputs.size()==5)outputs.removeFirst();
                outputs.addLast(android.text.TextUtils.ellipsize(line,console.getPaint(),getWidth()*.8f,android.text.TextUtils.TruncateAt.END).toString());
                console.setText(String.join("\n",outputs));
            }
            void pick(float x,float y){
                fromX=x;fromY=y;dragged=false;moving=null;
                Button b=buttonAt(x,y);
                if(Math.max(Math.abs(x-handleX),Math.abs(y-handleY))<33){
                    if(!batch){moving=SETTINGS;offsetX=x-handleX;offsetY=y-handleY;margin=37;}
                }else if(b!=null){
                    moving=b.id;offsetX=x-b.x;offsetY=y-b.y;margin=b.edgeX;marginY=b.edgeY;
                }else if(inMove(x,y)){
                    moving=MOVE;offsetX=x-moveX;offsetY=y-moveY;margin=moveEdge;marginY=moveEdge;
                }
                invalidate();
            }
            public boolean onTouchEvent(MotionEvent e){
                if(scale<=0)return true;
                int action=e.getActionMasked();
                if(testing){
                    if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_POINTER_DOWN){
                        int index=e.getActionIndex();test(e.getX(index)/scale,e.getY(index)/scale);
                    }
                    return true;
                }
                if(action==MotionEvent.ACTION_DOWN){
                    if(fresh!=null){
                        fresh=null;host.getSharedPreferences("layout-highlights",0).edit().remove(highlightKey(playing,editing.id)).apply();
                    }
                    pointer=e.getPointerId(0);pick(e.getX()/scale,e.getY()/scale);return true;
                }
                if(pointer<0)return true;
                int n=e.findPointerIndex(pointer);
                if(n>=0&&(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_POINTER_UP)){
                    float x=e.getX(n)/scale,y=e.getY(n)/scale;
                    if(!dragged&&Math.hypot(x-fromX,y-fromY)>6){
                        dragged=true;
                        if(!batch&&moving!=null)tools.fade();
                    }
                    if(!batch&&dragged&&moving!=null){
                        if(SETTINGS.equals(moving)){layouts.moveHandle(x-offsetX,y-offsetY,width);movedHandle=true;}
                        else{
                            float px=x-offsetX,py=y-offsetY;
                            if(settings.snapEdge||settings.snapKey){
                                float unit=getResources().getDisplayMetrics().density/scale;
                                float[] v=geometry.snap(moving,px,py,settings.snapEdge,settings.snapKey,settings.snapGap*unit,10*unit);
                                px=v[0];py=v[1];
                            }
                            editing.center(moving,100*ControlLayout.bound(px,width,margin)/width,ControlLayout.bound(py,600,marginY)/6,left());
                        }
                        changed=true;layoutButtons();invalidate();
                    }
                }
                if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_UP||
                    action==MotionEvent.ACTION_POINTER_UP&&e.getActionIndex()==n){
                    String hit=moving;
                    pointer=-1;moving=null;invalidate();
                    if(!dragged&&action==MotionEvent.ACTION_UP&&hit!=null)tapped(hit);
                }
                return true;
            }
        }
    }
}
