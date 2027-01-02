package org.mcpel.launcher.h2so4.game;

import java.text.BreakIterator;
import java.util.Locale;
import java.util.function.Predicate;

/** 按键名按可见字符计数，和方案简介的单词计数分开。换行只控制分行。 */
final class KeyLabel {
    static final int LIMIT=20;
    static int count(String text){
        BreakIterator it=BreakIterator.getCharacterInstance(Locale.ROOT);
        it.setText(text);
        int n=0;
        for(int i=it.first();i!=BreakIterator.DONE&&i<text.length();i=it.next())
            if(text.charAt(i)!='\n')n++;
        return n;
    }
    // 只裁剪正在显示的这一行，保留原始名称，扩大按键后能重新显示全文。
    static String fit(String line,boolean more,Predicate<String> fits){
        if(!more&&fits.test(line))return line;
        BreakIterator it=BreakIterator.getCharacterInstance(Locale.ROOT);
        it.setText(line);
        for(int end=it.last();end>0;end=it.previous()){
            String part=line.substring(0,end)+"…";
            if(fits.test(part))return part;
        }
        return "…";
    }
}
