package com.seaside.helper;
import java.util.*;

/** Small local library of adult-labelled visual samples; candidates only. */
final class ProductIcons {
    static final class Sample {
        final String name;final int[] pixels;
        Sample(String name,int[] pixels){this.name=name;this.pixels=pixels==null?null:pixels.clone();}
    }
    static boolean validName(String name){
        return name!=null&&name.matches("[\\p{L}][\\p{L} '\\-]{0,59}")&&!name.toLowerCase(Locale.ROOT).matches(".*\\b(cash|coins|rc|buy|purchase|payment|money|gems|reward)\\b.*");
    }
    static boolean useful(int[] pixels){
        if(pixels==null||pixels.length!=64)return false;
        int r=0,g=0,b=0;for(int c:pixels){if(c<0||c>0xffffff)return false;r+=(c>>16)&255;g+=(c>>8)&255;b+=c&255;}
        r/=64;g/=64;b/=64;int spread=0;
        for(int c:pixels)spread+=Math.abs(((c>>16)&255)-r)+Math.abs(((c>>8)&255)-g)+Math.abs((c&255)-b);
        return spread>=64*45;
    }
    static int distance(int[] a,int[] b){
        if(!useful(a)||!useful(b))return Integer.MAX_VALUE;
        int sum=0;for(int i=0;i<64;i++)sum+=Math.abs(((a[i]>>16)&255)-((b[i]>>16)&255))+Math.abs(((a[i]>>8)&255)-((b[i]>>8)&255))+Math.abs((a[i]&255)-(b[i]&255));
        return sum;
    }
    /** Match the best name across several possible icon centres. Fail closed on ambiguity. */
    static String identify(List<Sample> library,List<int[]> candidates){
        if(library==null||candidates==null||library.size()>100||candidates.size()>30)return null;
        Map<String,Integer> scores=new HashMap<>();Map<String,String> display=new HashMap<>();
        for(Sample s:library){if(s==null||!validName(s.name)||!useful(s.pixels))continue;
            String key=s.name.toLowerCase(Locale.ROOT);int best=Integer.MAX_VALUE;
            for(int[] c:candidates)best=Math.min(best,distance(s.pixels,c));
            scores.merge(key,best,Math::min);display.put(key,s.name);
        }
        String winner=null;int best=Integer.MAX_VALUE,second=Integer.MAX_VALUE;
        for(Map.Entry<String,Integer> e:scores.entrySet()){int n=e.getValue();if(n<best){second=best;best=n;winner=e.getKey();}else second=Math.min(second,n);}
        if(winner==null||best>64*24||second!=Integer.MAX_VALUE&&second-best<64*10)return null;
        return display.get(winner);
    }
}
