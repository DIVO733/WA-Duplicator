package ua.waduplicator;

import java.util.List;
import java.util.Locale;

/** MIME selection is kept independent of Android so it can be tested on the JVM. */
final class ShareRules {
    static final String GENERIC="application/octet-stream";
    private ShareRules(){}
    static String normalize(String mime) {
        if(mime==null)return GENERIC;
        String value=mime.trim().toLowerCase(Locale.ROOT);
        int semicolon=value.indexOf(';');if(semicolon>=0)value=value.substring(0,semicolon).trim();
        if(!value.matches("[a-z0-9!#$&^_.+\\-]+/([a-z0-9!#$&^_.+\\-]+|\\*)"))return GENERIC;
        return value;
    }
    static String combinedMime(List<String> types) {
        if(types.isEmpty())return "text/plain";
        String first=normalize(types.get(0));
        if(types.size()==1)return first;
        String major=first.substring(0,first.indexOf('/'));
        boolean exact=true;
        for(String t:types) {
            String mime=normalize(t);
            if(!first.equals(mime))exact=false;
            if(!mime.startsWith(major+"/"))return null;
        }
        if(exact)return first;
        if(major.equals("image")||major.equals("video")||major.equals("audio"))return major+"/*";
        return null;
    }
}
