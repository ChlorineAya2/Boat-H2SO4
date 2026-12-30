package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.home.Home;

import android.app.AlertDialog;
import android.text.*;
import android.view.*;
import android.widget.*;

final class ArgumentEditor {
    final Home ui;
    final Instances owner;
    final String key;
    final LinearLayout list,body;
    final EditText jvm,game;
    final TextView error;
    final AlertDialog dialog;

    ArgumentEditor(Instances owner,LinearLayout list,String key){
        this.owner=owner;this.ui=owner.ui;this.key=key;this.list=list;
        LaunchExtras extras=owner.profile(key).extras;
        ScrollView scroll=new ScrollView(ui);
        body=ui.box(null,false,-1,-2);ui.pad(body,20,6,20,4);scroll.addView(body,-1,-2);
        jvm=field(Language.get("arg_jvm"),"-XX:+UseStringDeduplication",extras.jvm);
        game=field(Language.get("arg_game"),"--disableMultiplayer",extras.game);
        error=ui.text(body,"",13,30,ui.ERROR,false);error.setVisibility(View.GONE);
        ui.pad(ui.text(body,Language.get("arg_help"),13,44,ui.MUTED,false),1,10,1,4);
        dialog=owner.show(owner.dialog(Language.get("arg_title")).setView(scroll)
            .setPositiveButton(Language.get("msg_save"),null).setNegativeButton(Language.get("msg_cancel"),null)
            .setNeutralButton(Language.get("arg_clear"),null));
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        dialog.getButton(-3).setOnClickListener(v->{jvm.setText("");game.setText("");error.setVisibility(View.GONE);});
        dialog.getButton(-1).setOnClickListener(v->save());
    }
    EditText field(String label,String hint,String value){
        TextView title=ui.text(body,label,15,38,ui.ACC,true);
        EditText field=new EditText(ui);
        field.setId(View.generateViewId());title.setLabelFor(field.getId());
        field.setTextSize(14);field.setTextColor(ui.FG);field.setHintTextColor(ui.MUTED);
        field.setGravity(Gravity.TOP|Gravity.START);field.setBackground(ui.bg(ui.CARD,16));
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setMinLines(2);field.setMaxLines(5);field.setVerticalScrollBarEnabled(true);
        field.setHint(hint);field.setText(value);ui.pad(field,12,12,12,12);
        body.addView(field,-1,-2);return field;
    }
    void save(){
        LaunchExtras extras=new LaunchExtras(jvm.getText().toString().trim(),game.getText().toString().trim());
        EditText target=jvm;
        try{
            extras.jvmArgs();target=game;extras.gameArgs();
            owner.profiles.configure(key,extras);
            owner.dismiss();owner.renderDetail(list,key);
        }catch(IllegalArgumentException ex){
            target.requestFocus();
            error.setText((target==jvm?Language.get("arg_jvm"):Language.get("arg_game"))+" · "+ex.getMessage());
            error.setVisibility(View.VISIBLE);
        }catch(Exception ex){
            error.setText(Language.get("msg_cannot_save_file"));error.setVisibility(View.VISIBLE);
        }
    }
}
