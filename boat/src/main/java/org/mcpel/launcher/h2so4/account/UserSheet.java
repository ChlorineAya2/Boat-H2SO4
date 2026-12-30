package org.mcpel.launcher.h2so4.account;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.home.Glyph;
import org.mcpel.launcher.h2so4.home.Home;

import android.app.*;
import android.view.*;
import android.widget.*;
import android.text.*;

public final class UserSheet {
    static final int PAGE=10;
    final Home ui;
    final Players users;
    public UserSheet(Home h){
        ui=h;users=h.users;
        LinearLayout list=h.open(PAGE,Language.get("msg_accounts"));h.pad(list,18,0,18,16);
        h.instances.section(list,Language.get("msg_offline"));
        LinearLayout group=h.instances.group(list);
        for(String key:users.users.keySet()){
            String name=users.users.get(key);
            boolean current=!users.online&&key.equals(users.selected);
            LinearLayout row=h.box(group,true,-1,-2);h.pad(row,14,4,6,4);
            h.glyph(row,"user",current?h.ACC:h.MUTED,23);h.gap(row,12,0);
            h.weight(h.text(row,name,16,48,current?h.ACC:h.FG,true));
            if(current)h.glyph(row,"check",h.ACC,22);
            row.setBackground(h.ripple(current?h.TINT:0,22));
            h.press(row,name,()->{users.selected=key;users.online=false;save();});
            Glyph edit=h.glyph(row,"edit",h.ACC,48);edit.setBackground(h.ripple(0,24));
            h.press(edit,Language.get("msg_edit_username"),()->edit(key));
        }
        h.option(list,Language.get("msg_add_offline_player"),null,false,true,()->edit(null));
        if(!Players.MICROSOFT_ENABLED){
            h.pad(h.text(list,Language.get("offline_limits"),13,48,h.MUTED,false),12,2,12,8);
            return;
        }
        if(!users.online)h.pad(h.text(list,Language.get("realms14"),13,48,h.MUTED,false),12,2,12,8);
        h.gap(list,0,8);
        h.option(list,Language.get("msg_microsoft_account"),AccountProvider.current()!=null?AccountProvider.current().name:Language.get("msg_sign_in_or_manage_authorization"),users.online,true,()->{
            ui.close();
            if(AccountProvider.current()!=null||ui.vault.has()){users.online=true;ui.saveUser();}
            ui.accounts(null);
        }).setBackground(h.ripple(h.CARD,20));
    }
    void save(){ui.saveUser();ui.close();}
    void edit(String id){
        LinearLayout body=ui.box(null,false,-1,-2);ui.pad(body,22,10,22,0);
        EditText input=ui.instances.views.edit(body,Language.get("msg_username"));
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setSingleLine();
        if(id!=null){input.setText(users.users.get(id));input.selectAll();}
        TextView note=ui.text(body,Language.get("msg_use_3_16_letters_digits_or_underscores"),13,46,ui.MUTED,false);
        AlertDialog d=ui.instances.show(ui.instances.dialog(id==null?Language.get("msg_add_offline_player_456"):Language.get("msg_edit_username")).setView(body)
            .setNegativeButton(Language.get("msg_cancel"),null).setPositiveButton(Language.get("msg_save_and_switch"),null));
        d.getButton(-1).setOnClickListener(v->{
            String n=input.getText().toString().trim();
            if(!Players.valid(n)||users.taken(n,id)){
                note.setText(!Players.valid(n)?Language.get("msg_use_3_16_letters_digits_or_underscores"):Language.get("msg_username_already_exists_names_are_case_insensitive"));
                note.setTextColor(ui.ERROR);return;
            }
            users.put(id,n);d.dismiss();save();
        });
    }
}
