package org.mcpel.launcher.h2so4.game;

/** 简介的输入提示、保存和分享文件校验共用一套计数规则。 */
final class PlanDescription {
    static final int LIMIT=100;
    static String clean(String text){
        int start=0,end=text.length();
        while(start<end&&blank(text.charAt(start)))start++;
        while(end>start&&blank(text.charAt(end-1)))end--;
        return text.substring(start,end);
    }
    private static boolean blank(int c){
        return Character.isWhitespace(c)||Character.isSpaceChar(c)||Character.getType(c)==Character.FORMAT;
    }
    private static boolean word(int c){
        if(!Character.isLetterOrDigit(c))return false;
        switch(Character.UnicodeScript.of(c)){
            case HAN:case HIRAGANA:case KATAKANA:case HANGUL:case BOPOMOFO:return false;
            default:return true;
        }
    }
    static int count(String text){
        int n=0;
        boolean inWord=false,join=false,flag=false;
        for(int i=0;i<text.length();){
            int c=text.codePointAt(i);
            i+=Character.charCount(c);
            // 连写的拉丁字母和数字算一个词，汉字及标点逐个计数。组合音标和常见复合表情不拆开。
            int type=Character.getType(c);
            if(type==Character.NON_SPACING_MARK||type==Character.COMBINING_SPACING_MARK||
                type==Character.ENCLOSING_MARK||c>=0x1f3fb&&c<=0x1f3ff)continue;
            if(c==0x200d){join=n>0&&!inWord&&!flag;continue;}
            if(blank(c)){inWord=join=flag=false;continue;}
            if(inWord&&(c=='\''||c==0x2019)&&i<text.length()&&word(text.codePointAt(i)))continue;
            boolean next=word(c),regional=c>=0x1f1e6&&c<=0x1f1ff;
            if(!(next&&inWord||regional&&flag||join&&c>=0x2300&&type==Character.OTHER_SYMBOL))n++;
            inWord=next;flag=regional&&!flag;join=false;
        }
        return n;
    }
}
