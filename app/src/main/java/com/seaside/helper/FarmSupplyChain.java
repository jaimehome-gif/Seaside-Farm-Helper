package com.seaside.helper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Conservative recipe dependencies recovered from the user's Family Farm
 * Seaside assets and its own tutorials. This is a planning aid, NOT a game
 * inventory reader, spend authorization or proof a current machine is ready.
 */
final class FarmSupplyChain {
    enum Verb { PLANT, HARVEST, FEED, RESTOCK, COLLECT }
    static final class Step {
        final Verb verb;
        final String item,location;
        final boolean spendsCoinsOrNeedsApproval;
        Step(Verb verb,String item,String location,boolean cost){
            this.verb=verb;this.item=item;this.location=location;spendsCoinsOrNeedsApproval=cost;
        }
        String description(){
            switch(verb){
                case PLANT:return "If empty: plant "+item+" on a plot (seed costs must be checked)";
                case HARVEST:return "Harvest ripe "+item+" (after growth)";
                case FEED:return "Feed "+location+" with owned "+item;
                case RESTOCK:return "Fill "+location+" with stocked "+item;
                default:return "Collect "+item+" from "+location;
            }
        }
    }
    private static final class Recipe {
        final String item,input,station;
        final Verb restock;
        Recipe(String item,String input,String station,Verb restock){
            this.item=item;this.input=input;this.station=station;this.restock=restock;
        }
    }
    private static final Map<String,Recipe> RECIPES;
    static{
        Map<String,Recipe> recipes=new LinkedHashMap<>();
        recipes.put("milk",new Recipe("milk","clover","cow",Verb.FEED));
        recipes.put("flour",new Recipe("flour","wheat","Dutch Mill",Verb.RESTOCK));
        recipes.put("egg",new Recipe("egg","corn","chickens",Verb.FEED));
        recipes.put("cheese",new Recipe("cheese","milk","cheese maker",Verb.RESTOCK));
        RECIPES=Collections.unmodifiableMap(recipes);
    }

    static List<Step> steps(String product){
        String item=normalise(product);
        if(item.isEmpty()||!RECIPES.containsKey(item)&&!isCrop(item))return Collections.emptyList();
        List<Step> out=new ArrayList<>();
        expand(item,out,0);
        return Collections.unmodifiableList(out);
    }

    private static void expand(String item,List<Step> result,int depth){
        if(depth>4||result.size()>10)throw new IllegalArgumentException("Unsupported supply chain");
        if(isCrop(item)){
            result.add(new Step(Verb.PLANT,item,"empty plot",true));
            result.add(new Step(Verb.HARVEST,item,"farm crop",false));
            return;
        }
        Recipe recipe=RECIPES.get(item);
        if(recipe==null)return;
        expand(recipe.input,result,depth+1);
        result.add(new Step(recipe.restock,recipe.input,recipe.station,false));
        result.add(new Step(Verb.COLLECT,recipe.item,recipe.station,false));
    }

    private static boolean isCrop(String item){
        return item.equals("wheat")||item.equals("clover")||item.equals("corn");
    }

    static String summary(String product){
        List<Step> plan=steps(product);
        if(plan.isEmpty())return "";
        StringBuilder text=new StringBuilder("Possible production chain for ")
            .append(normalise(product)).append(" (read-only, not current stock):");
        for(Step step:plan)text.append("\n• ").append(step.description());
        text.append("\nOnly use actions whose live game state is independently verified.");
        return text.toString();
    }

    static String normalise(String item){
        if(item==null)return "";
        String key=item.toLowerCase(Locale.ROOT).trim().replaceAll("\\s+"," ");
        if(key.equals("cheddar")||key.equals("cheddar cheese"))return "cheese";
        if(key.equals("eggs"))return "egg";
        if(key.equals("tomato sauce")||key.equals("ranch cash")||key.length()>64)return "";
        return key;
    }

    /**
     * Official game automation uses one OP per ingredient inserted and one
     * per collected output. This estimates the game's built-in automation,
     * NOT the helper's ordinary tap cost. It never spends currency.
     */
    static long estimateNativeAutomationOP(long ingredients,long collected){
        if(ingredients<0||collected<0||ingredients>1_000_000||collected>1_000_000)
            throw new IllegalArgumentException("Unverified or excessive automation quantities");
        return ingredients+collected;
    }
}
