package org.mcpel.launcher.h2so4.content;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ModPack;
import static org.mcpel.launcher.h2so4.content.LocalContentTests.*;

public final class WorldStoreTests {
    static byte[] nbt(String name,boolean finish)throws Exception{
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(new GZIPOutputStream(bytes))){
            out.writeByte(10);out.writeUTF("");
            out.writeByte(10);out.writeUTF("Data");
            out.writeByte(8);out.writeUTF("LevelName");out.writeUTF(name);
            out.writeByte(10);out.writeUTF("Version");out.writeByte(8);out.writeUTF("Name");out.writeUTF("1.20.1");out.writeByte(0);
            out.writeByte(4);out.writeUTF("LastPlayed");out.writeLong(1700000000000L);
            out.writeByte(9);out.writeUTF("List");out.writeByte(11);out.writeInt(1);out.writeInt(3);
            out.writeInt(1);out.writeInt(2);out.writeInt(3);
            if(finish){out.writeByte(0);out.writeByte(0);}
        }
        return bytes.toByteArray();
    }
    static void zip(File f,boolean corrupt,Object... entries)throws Exception{
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){
            for(int i=0;i<entries.length;i+=2){
                byte[] data=(byte[])entries[i+1];
                CRC32 crc=new CRC32();crc.update(data);
                ZipEntry e=new ZipEntry((String)entries[i]);
                e.setSize(data.length);e.setCrc(crc.getValue());e.setMethod(ZipEntry.STORED);
                z.putNextEntry(e);z.write(data);z.closeEntry();
            }
        }
        if(corrupt){
            byte[] bytes=Files.readAllBytes(f.toPath());
            for(int i=1;i<bytes.length-4;i++)if(bytes[i]==80&&bytes[i+1]==75&&bytes[i+2]==1&&bytes[i+3]==2){
                bytes[i-1]^=1;break;
            }
            Files.write(f.toPath(),bytes);
        }
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-saves-").toFile();
        try{
            Profiles db=new Profiles(new GameStore(root,null));db.open();
            Profiles.Profile p=db.commit(null,"One","1.20.1","",Collections.emptyList());
            Profiles.Profile other=db.commit(null,"Two","1.20.1","",Collections.emptyList());
            WorldStore s=new WorldStore(db,p,A),alt=new WorldStore(db,p,B),second=new WorldStore(db,other,A);
            byte[] data=nbt("测试世界",true),region={1,2,3,4};
            File original=s.add("岛屿",true,folder->{
                Files.write(new File(folder,"level.dat").toPath(),data);
                GameStore.save(new File(folder,"session.lock"),"old");
                GameStore.save(new File(folder,"region/r.0.0.mca"),"original");
            });
            expect(s.list(false).size()==1&&!new File(original,"session.lock").exists());
            expect(alt.list(false).isEmpty()&&second.list(false).isEmpty());
            WorldStore.Entry e=s.list(false).get(0);
            List<String> args119=new ArrayList<>();
            WorldLaunch.append(args119,s.game,true,original.getName());
            expect(args119.equals(Arrays.asList("--quickPlaySingleplayer",original.getName())));
            reject(()->WorldLaunch.append(args119,s.game,true,original.getName()));
            reject(()->WorldLaunch.append(new ArrayList<>(),s.game,false,original.getName()));
            reject(()->WorldLaunch.append(new ArrayList<>(),alt.game,true,original.getName()));
            reject(()->WorldLaunch.append(new ArrayList<>(),s.game,true,"../"+original.getName()));
            expect(e.icon()==null);
            Path icon=original.toPath().resolve("icon.png");
            Files.write(icon,new byte[1024*1024+1]);
            expect(e.icon()==null);
            Files.write(icon,region);
            expect(Arrays.equals(e.icon(),region));
            expect(e.title().equals("测试世界")&&e.data.version.equals("1.20.1")&&e.time()==1700000000000L);
            reject(()->second.delete(e));reject(()->alt.backup(e));
            File lock=new File(original,"session.lock");GameStore.save(lock,"temp");
            try(RandomAccessFile handle=new RandomAccessFile(lock,"rw");java.nio.channels.FileLock held=handle.getChannel().lock()){
                reject(()->s.backup(e));reject(()->s.delete(e));
            }
            File backup=s.backup(e);
            expect(backup.getParentFile().equals(new File(s.game,"backups"))&&backup.getName().endsWith("_岛屿.zip"));
            try(ZipFile z=new ZipFile(backup)){
                expect(z.getEntry("岛屿/session.lock")==null&&z.getEntry("岛屿/level.dat")!=null&&z.getEntry("岛屿/region/r.0.0.mca")!=null);
            }
            GameStore.save(new File(original,"region/r.0.0.mca"),"changed");
            WorldStore.Entry saved=s.list(true).get(0);
            expect(Arrays.equals(saved.icon(),region));
            File recovered=s.restore(saved);
            expect(recovered.getName().equals("岛屿 (1)")&&backup.exists());
            expect(GameStore.read(new File(original,"region/r.0.0.mca")).equals("changed"));
            expect(GameStore.read(new File(recovered,"region/r.0.0.mca")).equals("original"));
            reject(()->alt.restore(saved));reject(()->s.restore(e));
            File rootZip=s.add("Plain.ZIP",false,f->zip(f,false,"level.dat",data,"session.lock",region));
            expect(rootZip.getName().equals("Plain")&&!new File(rootZip,"session.lock").exists());
            reject(()->s.add("no.zip",false,f->zip(f,false,"data",data)));
            reject(()->s.add("bad",true,f->Files.write(f.toPath().resolve("level.dat"),nbt("bad",false))));
            reject(()->s.add("bad.zip",false,f->zip(f,false,"level.dat",region)));
            reject(()->s.add("multi.zip",false,f->zip(f,false,"a/level.dat",data,"b/level.dat",data)));
            reject(()->s.add("bad.zip",false,f->zip(f,false,"level.dat",data,"../out",region)));
            reject(()->s.add("bad.zip",false,f->zip(f,false,"world/level.dat",data,"other/foreign",region)));
            reject(()->s.add("bad.zip",false,f->zip(f,true,"world/level.dat",data,"world/region/a",region)));
            File broken=new File(s.backups,"game.zip");
            zip(broken,true,"Official/level.dat",data,"Official/region/r.0.0.mca",region);
            reject(()->s.restore(new WorldStore.Entry(broken,true,null)));
            expect(s.saves.list().length==3&&!new File(s.game,"out").exists()&&s.game.list().length==2);
            zip(broken,false,"Official/level.dat",data,"Official/region/r.0.0.mca",region);
            expect(s.restore(new WorldStore.Entry(broken,true,null)).getName().equals("Official"));
            reject(()->s.deleteAll(Arrays.asList(e,saved),false));
            expect(original.exists()&&backup.exists());
            s.deleteAll(s.list(true),true);expect(s.list(true).isEmpty()&&s.list(false).size()==4);
            s.deleteAll(s.list(false),false);expect(s.list(false).isEmpty());
            LocalContent mods=new LocalContent(db,p,A,true),packs=new LocalContent(db,p,A,false);
            reject(()->mods.add("mod.jar",false,f->zip(f,true,"fabric.mod.json",FAB.getBytes(),"other",region)));
            reject(()->packs.add("p.zip",false,f->zip(f,true,"pack.mcmeta",PACK.getBytes(),"assets/demo/test",region)));
            reject(()->packs.add("p.zip",false,f->zip(f,false,"pack.mcmeta",PACK.getBytes(),"../test",region)));
            for(int i=0;i<2;i++){
                mods.add("A"+i+".jar",false,f->archive(f,"fabric.mod.json",FAB));
                packs.add("B"+i+".zip",false,f->archive(f,"pack.mcmeta",PACK));
            }
            mods.toggle(mods.list().get(0));
            reject(()->mods.deleteAll(Arrays.asList(mods.list().get(0),packs.list().get(0))));
            expect(mods.list().size()==2&&packs.list().size()==2);
            mods.deleteAll(mods.list());packs.deleteAll(packs.list());
            expect(mods.list().isEmpty()&&packs.list().isEmpty());
            System.out.println("PASS world import, vanilla backups, restore, isolation, CRC, batch delete: "+checks);
        }finally{ModPack.remove(root);}
    }
}
