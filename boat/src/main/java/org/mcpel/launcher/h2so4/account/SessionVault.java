package org.mcpel.launcher.h2so4.account;

import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Only the MS refresh grant and its client/profile binding are persisted. */
public final class SessionVault {
    private static final String ALIAS="boat.login.v1";
    private static final String DATA="session";
    private static final byte[] AAD=ALIAS.getBytes(StandardCharsets.US_ASCII);
    private final SharedPreferences prefs;
    public SessionVault(Context c){prefs=c.getSharedPreferences("local-session",Context.MODE_PRIVATE);}
    public boolean has(){return prefs.contains(DATA);}
    static String builtIn(Context c){
        try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open("client-id.txt"),"UTF-8"))){
            String id=r.readLine();return AuthFlow.clientOK(id)?id:"";
        }catch(IOException ignored){return "";}
    }
    private static KeyStore androidStore()throws Exception{
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        return store;
    }
    private static synchronized SecretKey key(boolean create)throws Exception{
        KeyStore store=androidStore();
        SecretKey existing=(SecretKey)store.getKey(ALIAS,null);
        if(existing!=null)return existing;
        if(!create)throw new KeyStoreException();
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return g.generateKey();
    }
    private static String seal(byte[] bytes)throws Exception{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE,key(true));
        c.updateAAD(AAD);
        byte[] iv=c.getIV();
        if(iv.length!=12)throw new GeneralSecurityException();
        ByteArrayOutputStream packed=new ByteArrayOutputStream();
        packed.write(iv);packed.write(c.doFinal(bytes));
        return Base64.encodeToString(packed.toByteArray(),Base64.NO_WRAP);
    }
    private static byte[] open(String encoded)throws Exception{
        byte[] data=Base64.decode(encoded,Base64.NO_WRAP);
        if(data.length<28)throw new IOException();
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,data,0,12));
        c.updateAAD(AAD);
        return c.doFinal(data,12,data.length-12);
    }
    static boolean selfCheck(){
        try{
            byte[] sample=new byte[32];new SecureRandom().nextBytes(sample);
            return java.util.Arrays.equals(sample,open(seal(sample)));
        }catch(Exception e){return false;}
    }
    static String prepare(AuthFlow.Saved saved)throws Exception{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        try(DataOutputStream out=new DataOutputStream(buf)){
            out.writeUTF(saved.client);out.writeUTF(saved.id);out.writeUTF(saved.refresh);
        }
        return seal(buf.toByteArray());
    }
    boolean save(String encrypted){return prefs.edit().putString(DATA,encrypted).commit();}
    AuthFlow.Saved load()throws Exception{
        String encoded=prefs.getString(DATA,null);
        if(encoded==null)throw new IOException();
        try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(open(encoded)))){
            return new AuthFlow.Saved(in.readUTF(),in.readUTF(),in.readUTF());
        }
    }
    boolean clear(){
        boolean removed=prefs.edit().remove(DATA).commit();
        try{androidStore().deleteEntry(ALIAS);return true;}
        catch(Exception ignored){return removed;}
    }
}
