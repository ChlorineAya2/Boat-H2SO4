package org.mcpel.launcher.h2so4.game;

import android.app.*;
import android.content.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.Consumer;
import org.mcpel.launcher.h2so4.app.*;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.instance.Profiles;
import static org.mcpel.launcher.h2so4.app.Language.get;

final class QuickCommands {
    final Activity host;
    final TouchPad pad;
    final CommandBook book;
    final SharedPreferences prefs;
    final BoatColors colors;
    QuickCommands(Activity host,TouchPad pad){
        this.host=host;this.pad=pad;colors=new BoatColors(host);
        prefs=host.getSharedPreferences("boat-command-book",Context.MODE_MULTI_PROCESS);
        String base="";
        if(host instanceof Menu)base=((Menu)host).version;
        else try{base=new Profiles(new GameStore(host.getFilesDir(),null)).get(pad.layouts.key).base;}
        catch(Exception ignored){}
        book=new CommandBook(base==null?"":base,prefs.getString("user","[]"));
    }
    String label(String id){
        CommandBook.Entry e=book.entries.get(id);
        return e==null?get(id.isEmpty()?"quick_none":"quick_missing"):e.name;
    }
    void toast(String id){Toast.makeText(host,get(id),Toast.LENGTH_LONG).show();}
    void choose(Consumer<String> set){list(set,null);}
    void open(Runnable close){list(null,close);}
    private void list(Consumer<String> set,Runnable close){
        List<CommandBook.Entry> items=new ArrayList<>(book.entries.values());
        String[] rows=new String[items.size()];
        for(int i=0;i<rows.length;i++){
            CommandBook.Entry e=items.get(i);
            rows[i]=e.name+"  ·  "+e.command+(e.needsInput()?" …":"");
        }
        // 用自定义标题保留可滚动的命令列表和正确的条目索引，权限提示不占用命令数量。
        LinearLayout heading=body();
        TextView title=new TextView(host);title.setText(get("quick_title")+" · "+rows.length+"/"+CommandBook.MAX);
        title.setTextSize(19);title.setTextColor(colors.FG);heading.addView(title,-1,-2);
        TextView reminder=new TextView(host);reminder.setText(get("quick_permissions"));
        reminder.setTextSize(13);reminder.setTextColor(colors.MUTED);
        int gap=Math.round(6*host.getResources().getDisplayMetrics().density);
        title.setPadding(0,gap*2,0,gap);reminder.setPadding(0,0,0,gap);heading.addView(reminder,-1,-2);
        AlertDialog.Builder b=BoatDialogs.builder(host).setCustomTitle(heading)
            .setItems(rows,(d,n)->{
                CommandBook.Entry e=items.get(n);
                if(set!=null)set.accept(e.id);
                else if(e.preset)trigger(e.id,close);
                else BoatDialogs.builder(host).setTitle(e.name).setMessage(e.command)
                    .setNegativeButton(get("msg_cancel"),null)
                    .setNeutralButton(get("quick_edit"),(a,i)->edit(e,set,close))
                    .setPositiveButton(get("quick_run"),(a,i)->trigger(e.id,close)).show();
            })
            .setPositiveButton(get("quick_add"),(d,n)->{
                if(book.full()){toast("quick_limit");return;}
                edit(null,set,close);
            }).setNegativeButton(get("msg_cancel"),null);
        if(set!=null)b.setNeutralButton(get("quick_none"),(d,n)->set.accept(""));
        AlertDialog dialog=b.show();
        dialog.getListView().setOnItemLongClickListener((v,item,n,id)->{
            CommandBook.Entry e=items.get(n);
            if(e.preset)return false;
            dialog.dismiss();edit(e,set,close);return true;
        });
    }
    private LinearLayout body(){
        LinearLayout root=new LinearLayout(host);root.setOrientation(LinearLayout.VERTICAL);
        int p=Math.round(22*host.getResources().getDisplayMetrics().density);root.setPadding(p,0,p,0);return root;
    }
    private EditText input(LinearLayout layout,String hint,String value,int max){
        EditText t=new EditText(host);t.setSingleLine();t.setHint(hint);t.setText(value);
        t.setTextSize(16);t.setTextColor(colors.FG);t.setHintTextColor(colors.MUTED);
        t.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(max)});
        t.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        layout.addView(t,-1,-2);return t;
    }
    private void save(){
        try{prefs.edit().putString("user",book.save()).apply();}
        catch(org.json.JSONException bad){toast("layout_error");}
    }
    private void edit(CommandBook.Entry old,Consumer<String> set,Runnable close){
        LinearLayout layout=body();
        EditText title=input(layout,get("quick_name"),old==null?"":old.name,40);
        EditText value=input(layout,get("quick_content"),old==null?"/":old.command,256);
        AlertDialog.Builder b=BoatDialogs.builder(host).setTitle(get(old==null?"quick_add":"quick_edit"))
            .setView(DialogScroll.wrap(layout)).setNegativeButton(get("msg_cancel"),null).setPositiveButton(get("msg_save"),null);
        if(old!=null)b.setNeutralButton(get("delete14"),(d,n)->BoatDialogs.builder(host)
            .setTitle(get("quick_delete")).setMessage(old.name+"\n"+old.command)
            .setNegativeButton(get("msg_cancel"),null).setPositiveButton(get("delete14"),(a,i)->{
                book.entries.remove(old.id);save();list(set,close);
            }).show());
        AlertDialog dialog=b.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!book.put(old==null?null:old.id,title.getText().toString(),value.getText().toString())){
                toast("quick_invalid");return;
            }
            save();dialog.dismiss();list(set,close);
        });
    }
    void trigger(String id,Runnable close){
        resolve(Collections.singletonList(id),new ArrayList<>(),close);
    }
    void triggerAll(List<String> ids){
        if(ids.isEmpty()||ids.size()>CustomKey.COMMAND_LIMIT||pad.keyboard.busy())return;
        resolve(ids,new ArrayList<>(),()->{});
    }
    // 按绑定顺序先收集定位、传送等命令所需的参数，中途取消则整轮不发送。
    private void resolve(List<String> ids,List<String> lines,Runnable close){
        if(lines.size()==ids.size()){
            if(!pad.playing&&lines.size()>1){
                if(!pad.commandsVisible()){toast("quick_failed");return;}
                BoatDialogs.builder(host).setTitle(get("quick_title")).setMessage(get("quick_leave_input"))
                    .setNegativeButton(get("msg_cancel"),null)
                    .setPositiveButton(get("quick_run"),(d,n)->{close.run();pad.keyboard.commands(lines);}).show();
            }else{close.run();pad.keyboard.commands(lines);}
            return;
        }
        String id=ids.get(lines.size());
        CommandBook.Entry e=book.entries.get(id);
        if(e==null){toast("quick_missing");return;}
        Consumer<String> next=line->{
            if(!CommandBook.valid(line)||!line.startsWith("/")){toast("quick_invalid");return;}
            lines.add(line);resolve(ids,lines,close);
        };
        if(!e.needsInput()){next.accept(e.command);return;}
        if(!id.equals("tp")){parameter(e,-1,next);return;}
        BoatDialogs.builder(host).setTitle(e.name)
            .setItems(new String[]{get("tp_to"),get("tp_here"),get("tp_other"),get("tp_xyz")},(d,n)->parameter(e,n,next))
            .setNegativeButton(get("msg_cancel"),null).show();
    }
    private void parameter(CommandBook.Entry e,int mode,Consumer<String> next){
        LinearLayout layout=body();
        EditText first=input(layout,mode<0?book.example(e.id):get(mode==3?"tp_position":"tp_player"),"",120);
        EditText second=mode==2?input(layout,get("tp_dest"),"",120):null;
        AlertDialog d=BoatDialogs.builder(host).setTitle(e.name+" · "+e.command)
            .setView(DialogScroll.wrap(layout)).setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("quick_run"),null).show();
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String a=first.getText().toString().trim(),b=second==null?"":second.getText().toString().trim();
            String line=mode<0?e.command+" "+a:book.teleport(mode,a,mode==3?a:b,((Menu)host).localName);
            if(!CommandBook.valid(a)||!CommandBook.valid(line)){toast("quick_invalid");return;}
            d.dismiss();next.accept(line);
        });
    }
}
