package org.mcpel.launcher.h2so4.account;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.home.Home;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;

public final class AccountPanel {
    final Home ui;
    final Dialog dialog;
    final LinearLayout root;
    final SharedPreferences prefs;
    volatile AuthFlow flow;
    Thread worker;
    TextView state,code,time,open;
    long until;
    String target;
    public boolean closed;
    final Runnable ticker=new Runnable(){
        public void run(){
            if(closed||target==null)return;
            long left=Math.max(0,(until-SystemClock.elapsedRealtime())/1000);
            time.setText(String.format(java.util.Locale.ROOT,Language.get("msg_02d_02d_left_verify_the_app_name"),left/60,left%60));
            if(left>0)time.postDelayed(this,1000);
        }
    };
    TextView label(String s,int font,int h,int color,boolean bold){
        TextView v=ui.text(root,s,font,h,color,bold);ui.pad(v,0,5,0,5);return v;
    }
    void button(LinearLayout row,String text,boolean accent,Runnable action){
        TextView v=ui.text(row,text,14,48,accent?ui.ON_ACC:ui.FG,true);
        v.setGravity(Gravity.CENTER);
        v.setBackground(ui.ripple(accent?ui.ACC:ui.CARD,26));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(ui.u(3),0,ui.u(3),0);v.setLayoutParams(lp);
        v.setOnClickListener(x->action.run());
    }
    final SessionVault vault;
    final Runnable after;
    boolean remember;
    String warning="";
    boolean live(){return !closed&&!ui.isFinishing()&&!ui.isDestroyed()&&dialog.isShowing();}
    public void destroy(){closed=true;cancel();dialog.dismiss();}
    public AccountPanel(Home parent,Runnable after){
        this.after=after;vault=parent.vault;
        ui=parent;prefs=ui.getSharedPreferences("account-config",0);
        dialog=new Dialog(ui,ui.dark?android.R.style.Theme_Material_Dialog_NoActionBar:android.R.style.Theme_Material_Light_Dialog_NoActionBar);
        dialog.setCanceledOnTouchOutside(false);
        Window w=dialog.getWindow();w.setBackgroundDrawable(ui.bg(ui.BG,28));
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        ScrollView scroll=new ScrollView(ui);
        root=new LinearLayout(ui);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(ui.u(18),ui.u(20),ui.u(18),ui.u(21));
        scroll.addView(root);dialog.setContentView(scroll);
        dialog.setOnDismissListener(d->{closed=true;cancel();ui.refresh();});
        if(AccountProvider.current()!=null||vault.has())profile();else setup("");
        dialog.show();w.setLayout(Math.min(ui.u(480),ui.getResources().getDisplayMetrics().widthPixels-ui.u(32)),-2);

        if(after!=null&&vault.has())begin("",true);
    }
    void cancel(){
        if(flow!=null)flow.stopped=true;
        if(worker!=null)worker.interrupt();
        flow=null;worker=null;target=null;
        if(time!=null)time.removeCallbacks(ticker);
    }
    void logout(){
        cancel();AccountProvider.active=null;ui.users.online=false;ui.saveUser();
        boolean erased=vault.clear();
        ui.refresh();
        if(erased)setup(Language.get("msg_signed_out_saved_authorization_removed"));
        else setup(Language.get("msg_could_not_remove_saved_authorization_try_signing"));
    }
    void profile(){
        cancel();root.removeAllViews();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        AuthFlow.Result a=AccountProvider.current();
        if(a==null&&!vault.has()){setup(Language.get("msg_session_expired_sign_in_again"));return;}
        label(Language.get("msg_minecraft_accounts"),14,30,ui.ACC,true);
        label(a==null?Language.get("msg_saved_microsoft_account"):a.name,24,47,ui.FG,true);
        label(a==null?Language.get("msg_ownership_and_profile_will_be_checked_on"):Language.get("msg_java_edition_verified_separate_game_folder"),15,32,ui.FG,false);
        label(!warning.isEmpty()?warning:vault.has()?Language.get("msg_authorization_is_encrypted_on_this_device_signing"):
            Language.get("msg_signed_in_for_this_session_only_sign"),14,62,warning.isEmpty()?ui.MUTED:ui.ERROR,false);
        LinearLayout row=ui.box(root,true,-1,-2);
        button(row,Language.get("msg_sign_out"),false,this::logout);
        if(vault.has())button(row,Language.get("msg_refresh"),false,()->begin("",true));
        button(row,Language.get("msg_done"),true,dialog::dismiss);
    }
    void setup(String msg){
        cancel();root.removeAllViews();
        dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        label("MICROSOFT    /    JAVA EDITION",13,23,ui.ACC,true);
        label(Language.get("msg_microsoft_sign_in"),22,38,ui.FG,true);
        label(Language.get("msg_authorize_on_the_microsoft_website_only_enter"),14,32,ui.MUTED,false);
        EditText input=new EditText(ui);
        input.setTextSize(15);input.setTextColor(ui.FG);
        input.setHintTextColor(ui.MUTED);input.setHint(Language.get("msg_application_client_id_guid"));
        input.setSingleLine(true);input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(64)});
        input.setText(prefs.getString("client",SessionVault.builtIn(ui)));input.setBackground(ui.bg(ui.CARD,9));
        input.setPadding(ui.u(12),0,ui.u(12),0);
        root.addView(input,new LinearLayout.LayoutParams(-1,ui.u(46)));
        CheckBox save=new CheckBox(ui);
        save.setText(Language.get("msg_remember_me_encrypt_locally_and_refresh_on"));
        save.setTextSize(14);save.setTextColor(ui.FG);save.setChecked(remember);
        save.setMinHeight(ui.u(48));save.setButtonTintList(android.content.res.ColorStateList.valueOf(ui.ACC));root.addView(save,new LinearLayout.LayoutParams(-1,-2));
        TextView tip=label(msg.isEmpty()?Language.get("msg_only_use_a_client_id_registered_for"):msg,
                14,54,msg.isEmpty()?ui.MUTED:ui.ERROR,false);
        save.setOnCheckedChangeListener((v,on)->{
            remember=on;
            if(!on){tip.setText(Language.get("msg_refresh_credentials_will_not_be_saved"));return;}
            tip.setText(Language.get("msg_checking_android_keystore"));
            new Thread(()->{
                boolean ok=SessionVault.selfCheck();
                ui.runOnUiThread(()->{
                    if(!live()||!save.isChecked()||!save.isAttachedToWindow())return;
                    if(!ok){save.setChecked(false);save.setEnabled(false);}
                    tip.setText(ok?Language.get("msg_keystore_verified_sign_out_to_remove_local"):Language.get("msg_keystore_unavailable_sign_in_will_last_for"));
                });
            },"VaultCheck").start();
        });
        LinearLayout row=ui.box(root,true,-1,-2);
        button(row,AccountProvider.active==null?Language.get("msg_back"):Language.get("msg_sign_out"),false,()->{
            if(AccountProvider.current()==null)AccountProvider.active=null;
            dialog.dismiss();
        });
        button(row,Language.get("msg_setup_guide"),false,()->{
            tip.setTextColor(ui.MUTED);
            tip.setText(Language.get("msg_register_a_microsoft_entra_app_for_personal"));
        });
        button(row,Language.get("msg_sign_in"),true,()->{
            String c=input.getText().toString().trim();
            if(!AuthFlow.clientOK(c)){
                tip.setTextColor(ui.ERROR);
                tip.setText(Language.get("msg_enter_an_application_id_in_8_4"));return;
            }
            prefs.edit().putString("client",c).apply();
            android.view.inputmethod.InputMethodManager im=(android.view.inputmethod.InputMethodManager)ui.getSystemService(Context.INPUT_METHOD_SERVICE);
            im.hideSoftInputFromWindow(input.getWindowToken(),0);begin(c,false);
        });
    }
    void begin(String client,boolean resume){
        cancel();warning="";
        if(!resume&&!ui.users.canAdd()&&AccountProvider.active==null&&!vault.has()){
            setup(Language.get("account_limit"));return;
        }
        root.removeAllViews();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        label(resume?Language.get("msg_microsoft_restore_session"):Language.get("msg_microsoft_device_sign_in"),14,32,ui.ACC,true);
        state=label(Language.get("msg_connecting_to_microsoft"),19,42,ui.FG,true);
        code=label("",29,53,ui.ACC,true);code.setGravity(Gravity.CENTER);
        time=label(resume?Language.get("msg_checking_saved_authorization"):Language.get("msg_the_code_is_displayed_on_this_device"),14,50,ui.MUTED,false);
        LinearLayout row=ui.box(root,true,-1,-2);
        button(row,Language.get("msg_cancel"),false,()->{
            cancel();
            if(resume)dialog.dismiss();else setup(Language.get("msg_sign_in_canceled"));
        });
        if(!resume){
            button(row,Language.get("msg_open_microsoft"),true,()->{
                if(target==null)return;
                try{ui.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(target)).addCategory(Intent.CATEGORY_BROWSABLE));}
                catch(ActivityNotFoundException e){time.setText(Language.get("msg_visit_microsoft_com_devicelogin_in_your_browser"));}
            });
            open=(TextView)row.getChildAt(1);open.setEnabled(false);open.setAlpha(.4f);
        }
        AuthFlow.Updates updates=new AuthFlow.Updates(){
            public void status(String s){
                final Thread src=Thread.currentThread();
                ui.runOnUiThread(()->{
                    if(worker!=src||!live())return;
                    state.setText(s+"…");
                    if(target!=null){
                        target=null;time.removeCallbacks(ticker);code.setText(Language.get("msg_authorized"));time.setText(Language.get("msg_checking_ownership_and_player_profile"));
                        open.setEnabled(false);open.setAlpha(.4f);
                    }
                });
            }
            public void code(String value,int seconds,String link){
                final Thread src=Thread.currentThread();
                ui.runOnUiThread(()->{
                    if(worker!=src||!live())return;
                    target=link;state.setText(Language.get("msg_enter_this_code_at_microsoft_com_devicelogin"));
                    code.setText(value);until=SystemClock.elapsedRealtime()+seconds*1000L;
                    open.setEnabled(true);open.setAlpha(1f);ticker.run();
                });
            }
        };
        final boolean persist=remember||resume;
        worker=new Thread(()->{
            Thread src=Thread.currentThread();
            AuthFlow task=null;
            try{
                AuthFlow.Saved old=null;
                if(resume){
                    try{old=vault.load();}
                    catch(Exception e){throw new AuthFlow.Failure(Language.get("msg_cannot_read_saved_authorization_sign_out_and"));}
                }
                task=new AuthFlow(resume?old.client:client,new AuthFlow.Http(),updates);
                if(Thread.currentThread().isInterrupted())return;
                flow=task;
                AuthFlow.Result result=resume?task.resume(old):task.run(persist);
                String encrypted=null;
                if(persist&&task.renewed!=null){
                    try{encrypted=SessionVault.prepare(task.renewed);}catch(Exception ignored){}
                }
                final String sealed=encrypted;
                ui.runOnUiThread(()->{
                    if(!live()||worker!=src)return;
                    if(!resume&&!ui.users.canAdd()&&AccountProvider.active==null&&!vault.has()){
                        cancel();setup(Language.get("account_limit"));return;
                    }
                    if(persist&&(sealed==null||!vault.save(sealed))){
                        vault.clear();
                        warning=Language.get("msg_signed_in_but_authorization_could_not_be");
                    }
                    AccountProvider.active=result;ui.users.online=true;cancel();ui.saveUser();
                    if(resume&&after!=null&&warning.isEmpty()){
                        dialog.dismiss();after.run();
                    }else profile();
                });
            }catch(InterruptedException ignored){}
            catch(Exception ex){
                String message=ex instanceof AuthFlow.Failure?ex.getMessage():
                        (task==null?Language.get("msg_sign_in_41"):task.step)+Language.get("msg_failed_check_the_network_and_app_configuration");
                ui.runOnUiThread(()->{
                    if(worker!=src||!live())return;
                    if(resume&&ex instanceof AuthFlow.Reauthorize){
                        AccountProvider.active=null;vault.clear();ui.refresh();setup(message);
                    }else if(resume){warning=message;profile();}
                    else setup(message);
                });
            }
        },"MicrosoftSignIn");
        worker.start();
    }
}
