package com.seaside.helper;
import java.util.*;
/** Fair, bounded ordering of already approved and visually trained job candidates.
 * Readiness is only an initial hint; the service rechecks each target before tapping.
 */
final class FarmQueue {
    static List<Integer> select(List<Integer> actions,List<Boolean> ready,int cap) {
        ArrayList<Integer> out=new ArrayList<>();
        if(actions==null||ready==null||actions.size()!=ready.size()||cap<=0)return out;
        LinkedHashMap<Integer,ArrayDeque<Integer>> groups=new LinkedHashMap<>();
        for(Integer a:actions)if(a!=null)groups.computeIfAbsent(a,k->new ArrayDeque<>());
        for(boolean priority:new boolean[]{true,false})for(int i=0;i<actions.size();i++){
            Integer action=actions.get(i);
            if(action!=null&&Boolean.TRUE.equals(ready.get(i))==priority)groups.get(action).add(i);
        }
        boolean added=true;
        while(added&&out.size()<cap){
            added=false;
            for(ArrayDeque<Integer> group:groups.values()){
                if(!group.isEmpty()){out.add(group.remove());added=true;if(out.size()>=cap)break;}
            }
        }
        return out;
    }
}
