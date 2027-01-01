package org.mcpel.launcher.h2so4.files;

import java.io.IOException;
import org.json.*;

/** Bound nesting before the recursive Android parser sees a shared file. */
public final class ExternalJson {
    private ExternalJson(){}
    public static JSONObject parse(String text)throws IOException,JSONException{
        int depth=0;boolean string=false;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(string&&c=='\\'){i++;continue;}
            if(c=='"')string=!string;
            if(string)continue;
            if(c=='{'||c=='[')depth++;
            if(c=='}'||c==']')depth--;
            if(depth<0||depth>32||c=='/'||c=='#'||c==39||c==0)throw new IOException("Invalid JSON");
        }
        if(string||depth!=0)throw new IOException("Incomplete JSON");
        JSONTokener parser=new JSONTokener(text);
        JSONObject result=new JSONObject(parser);
        if(parser.nextClean()!=0)throw new IOException("Trailing data");
        return result;
    }
}
