package com.seaside.helper;
import java.util.*;
/** Templates sampled from the supplied farm screenshot, not proof of readiness. */
final class FarmObjects {
    static final class Template {
        final String name;final int w,h;final int[] p=new int[64];
        Template(String name,int w,int h,String hex){this.name=name;this.w=w;this.h=h;for(int i=0;i<64;i++)p[i]=Integer.parseInt(hex.substring(i*6,i*6+6),16);}
    }
    static final Template[] T={new Template("wheat",24,23,"af992ac47d3dd0914cd2924eb27b33af912f888f1586a112a59343bc8740c5823fbf7f46bd7b3fc08640788018b49d2cb6743fa8602db97440a8592fcd814fae5e298f65229b7828ab6031a75c33b36e41c0733dbc7642ac6334a8632d6b641fa06833a162339c562ab56d399d4f28ae6834a46a2c3e4a11ad7d2b9c61348c4f22a462388b441fa4643592642280a826cf8728874b1f9757239a5627874a1c8b4d258d601f8d8121937428613d12834c1c804718885a1e825222d0a24ecdcb5e"),
        new Template("empty soil",24,11,"8cc7378ac4358eb23062431074431384861f8ac52f8dc7378bc63785bc2f75651c884a1c5a2b0c7b4c1691b3278fc93387b72f79641c773f16703a1382451969361179501491a428825f18622d0e7e431783471a632f0d884c1d68320e764312744a128a4a1a62300e8a4c1b743e146b3711894a1c63330f707e17774f14894b196d38127d4516763f156b39107d6c1b86bd2a758d1e72510f9152206835117e44167453167da22088c2367eb9267d981c694e127d451672541479961e7faa26"),
        new Template("pear tree",38,30,"5cad0f91df176dd7104fb30c80e3116fd40f3aa00828680952b0097bc7146ccb113ca50b50aa0b8ebc132389084f9b1749ae0b65b10d89bc1540a009379e0b3d9a0c45a10e5bbe0e47900b339b0a3ea1087ad5128be82278dd1b52ae0d4fb1092c920b327e0a4aa5087cc6106bc71168c71356aa112180075ed51568ba143fac0b91bd1188d0186fc10f67981120830b46af0e3da70a23890736bb0a30b0094da10d2a890932a10a478411105e0715750515840731990b1b740b1d700d408c0f"),
        new Template("apple tree",36,33,"ddb39cbe925146810d5bae154d8111494d084a670c3a620c9b6dca858a605490157cd32673c12375921d56ae1c326d0f9b8da179804189d32a93d72992bf2c73c32360b6194f9f169e8b304f961965ad1f94bf229c6a116ab6228c6e124f830e62981f5c81138e8d1f549e184ea01958ae1868a1134a9a117a620d6fb8197fdb256ac419727d0f858c1756ad1263901052931471c61d629e12828d13649c104b850d6ac61765ad12447d1065a51771ab1592931460b012528410609f174f9c10"),
        new Template("grapes",28,25,"7f9324547b1d27670c2968144b7c1d207015436214878b226fa62058771c1b5511226a29159e2f255e1e4f5e1577902222a82c28842e1d80324a553b405a434e56302273225f84251eaf33238c3e1575382e7740666347106728119a351a7e2e739f457a396746484e1ab74b1288350e89335362546b4d4e87b038844171583d5833854c38573f39604d7c3c71765f526d7e13794425542c18743858863f75542c4863362976612296b21391a70f7886167148287b3f486f551a73851c809523"),
        new Template("machine",25,21,"73b41e95c147f2d4b0fdf2cdfef8d3fbdcb8e2bf988ec63c8bc6388fc33dd1b382efdec2f5eed3f0d7bbccbf828bc5398bc7388bc63aa18439d06f33aa6955e2852f8f8c458dc23893c44eb8c4a1c8bcb7b07e60b6643ab78a78bab3b0afb085bfc7accec6cacbc5c6c5c0bbd4d3d2d9d8d1a59b9ec1b5b5a7ac9f7d7a8289868dc8c2bcd5cdc4ccc3c1989093bcb4b88d928d827e874b495466656daba7abc4bbc1b6b1b5beb7bc7d836a8e8a94b1adb4b7b2b9c5bfc5c4bdc3afabb1aba6ad"),
        new Template("cow",26,24,"79b8257bac34706c47707b406f67327646326d58298bb83986ba3a7c6f557e655a6953496a54496d554953392d483f267da23b7f64585d4a3e5b473d685148342922362c2431231a7b9e3d533f382b211b54423b342a2227211d27211d362b267f795a362d1f663b2b211a163125216b4236534b464a5a3e645e38525a24a55c3064332b4f352f3f28205c3e336f7e28695b2e4f2d1bab6733764b2d271f1d2014133c3812588d18b3a76d918f6380857d784e2c2a25216b614f3965128f690f")};
    static final class Match {
        final String name;final int x,y,w,h,error;
        Match(String name,int x,int y,int w,int h,int error){this.name=name;this.x=x;this.y=y;this.w=w;this.h=h;this.error=error;}
        int cx(){return x+w/2;}int cy(){return y+h/2;}
        boolean same(Match b){return b!=null&&name.equals(b.name)&&Math.abs(w-b.w)<=1&&Math.abs(h-b.h)<=1&&Math.abs(cx()-b.cx())<=3&&Math.abs(cy()-b.cy())<=3;}
    }
    static final class Result {
        final List<Match> found=new ArrayList<>();final List<Match> wheatPlots=new ArrayList<>();final int width,height;
        private int[] red,green,blue,pixels;
        final Map<String,List<Match>> candidates=new LinkedHashMap<>();
        Result(int w,int h){width=w;height=h;}
        Match get(String name){for(Match m:found)if(m.name.equals(name))return m;return null;}
        boolean farm(){return found.size()>=3&&(get("wheat")!=null||get("empty soil")!=null||get("apple tree")!=null||get("pear tree")!=null||get("grapes")!=null)&&(get("empty soil")!=null||get("apple tree")!=null||get("pear tree")!=null||get("grapes")!=null);}
        List<Match> matches(String name){return candidates.getOrDefault(name,Collections.emptyList());}
        Match nearby(String name,int cx,int cy,int radius,int limit){
            if(red==null)return null;
            for(Template t:T)if(t.name.equals(name))return search(t,width,height,red,green,blue,cx,cy,radius,limit);
            return null;
        }
        // Keep the strongest local scale as evidence: a better differently sized
        // match can indicate zoom and must not be hidden by a weaker saved-size fit.
        Match matching(Match expected,int limit){
            if(!validBox(this,expected)||red==null||expected.error<0)return null;
            for(Template t:T)if(t.name.equals(expected.name)){
                Match best=search(t,width,height,red,green,blue,expected.cx(),expected.cy(),3,limit);
                return expected.same(best)?best:null;
            }
            return null;
        }
        String message(){ArrayList<String> names=new ArrayList<>();for(Match m:found)names.add(m.name+" ("+Math.max(1,matches(m.name).size())+")");return names.isEmpty()?"No farm reference matched.":"Visual matches: "+String.join(", ",names)+" | "+wheatPlots.size()+" wheat candidates";}
    }
    private static int sum(int[] a,int s,int x,int y,int x2,int y2){return a[y2*s+x2]-a[y*s+x2]-a[y2*s+x]+a[y*s+x];}
    private static Result image(int[] p,int w,int h){
        Result out=new Result(w,h);
        if(p==null||w!=480||h<180||h>280||p.length!=w*h)return out;
        int s=w+1,n=s*(h+1);int[] R=new int[n],G=new int[n],B=new int[n];
        for(int y=0;y<h;y++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            int r=0,g=0,b=0;for(int x=0;x<w;x++){int v=p[y*w+x],i=(y+1)*s+x+1;r+=(v>>16)&255;g+=(v>>8)&255;b+=v&255;R[i]=R[i-s]+r;G[i]=G[i-s]+g;B[i]=B[i-s]+b;}}
        out.red=R;out.green=G;out.blue=B;out.pixels=p.clone();
        return out;
    }
    static Result inspect(int[] p,int w,int h){
        Result out=image(p,w,h);
        if(!hasImage(out))return out;
        for(Template t:T){
            int strict=192*(harvestType(t.name)?6:8);
            List<Match> hits=new ArrayList<>();
            Match best=search(t,w,h,out.red,out.green,out.blue,-1,-1,-1,192*12,hits,strict);
            if(best==null)continue;
            out.found.add(best);
            List<Match> matches=new ArrayList<>();
            out.candidates.put(t.name,matches);
            // Stable sort preserves the scale/row/column order for equal scores.
            hits.sort(Comparator.comparingInt(m->m.error));
            int cap=t.name.equals("wheat")?6:3;
            for(Match hit:hits){
                boolean overlaps=false;
                for(Match m:matches){
                    if(Math.abs(hit.cx()-m.cx())<Math.max(hit.w,m.w)*0.7 &&
                            Math.abs(hit.cy()-m.cy())<Math.max(hit.h,m.h)*0.7){overlaps=true;break;}
                }
                if(!overlaps)matches.add(hit);
                if(matches.size()==cap)break;
            }
            if(t.name.equals("wheat"))out.wheatPlots.addAll(matches);
        }
        return out;
    }
    private static Match search(Template t,int w,int h,int[] R,int[] G,int[] B,int cx,int cy,int radius,int limit){
        return search(t,w,h,R,G,B,cx,cy,radius,limit,null,0);
    }
    private static Match search(Template t,int w,int h,int[] R,int[] G,int[] B,int cx,int cy,int radius,int limit,List<Match> hits,int strict){
        Match best=null;int bound=limit,s=w+1;
        // A wider but still bounded camera-zoom range. Each candidate keeps the
        // existing strict per-pixel acceptance threshold and independent anchors.
        for(int pct:new int[]{70,80,90,100,110,120,130}){
            int a=Math.round(t.w*pct/100f),b=Math.round(t.h*pct/100f);
            int left=w/10,right=w-w/20-a,top=h/6,bottom=h-h/12-b;
            if(radius>=0){
                left=Math.max(left,cx-radius-a/2);right=Math.min(right,cx+radius-a/2);
                top=Math.max(top,cy-radius-b/2);bottom=Math.min(bottom,cy+radius-b/2);
            }
            for(int y=top;y<=bottom;y++)for(int x=left;x<=right;x++){
                if(x==left&&Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
                int error=0,cutoff=Math.max(bound,strict);
                for(int k=0;k<64&&error<cutoff;k++){
                    int i=k%8,j=k/8,x0=x+i*a/8,x1=x+(i+1)*a/8,y0=y+j*b/8,y1=y+(j+1)*b/8,area=(x1-x0)*(y1-y0),v=t.p[k];
                    error+=Math.abs(sum(R,s,x0,y0,x1,y1)/area-((v>>16)&255))+Math.abs(sum(G,s,x0,y0,x1,y1)/area-((v>>8)&255))+Math.abs(sum(B,s,x0,y0,x1,y1)/area-(v&255));
                }
                if(error<bound || error<strict){
                    Match m=new Match(t.name,x,y,a,b,error);
                    if(error<bound){bound=error;best=m;}
                    if(error<strict)hits.add(m);
                }
            }
        }
        return best;
    }
    static final class Recheck {
        final boolean ready;
        final Result scene;
        final Match target;
        final int stableLandmarks;
        final String message;
        private Recheck(boolean ready,Result scene,Match target,int stableLandmarks,String message){
            this.ready=ready;this.scene=scene;this.target=target;this.stableLandmarks=stableLandmarks;this.message=message;
        }
    }
    /**
     * Checks a new frame at previously observed locations, without a full-screen scan.
     * The caller still checks screenshot age, foreground, display and modal state.
     * scene contains actual new pixels and only locally reverified objects, so it can
     * serve as the immediate before-tap baseline. This method never authorizes a tap.
     */
    static Recheck recheck(int[] pixels,int width,int height,Result reference,Match target){
        if(!hasImage(reference)||!reference.farm()||!harvestReady(reference,target))
            return new Recheck(false,null,null,0,"The selected crop has no verified farm reference.");
        if(width!=reference.width||height!=reference.height)
            return new Recheck(false,null,null,0,"Farm image size changed before the action.");
        Result current=image(pixels,width,height);
        if(!hasImage(current))return new Recheck(false,current,null,0,"No current farm image is available.");
        Match crop=current.matching(target,192*6);
        if(!target.same(crop)||!harvestReady(current,crop))
            return new Recheck(false,current,null,0,"The selected ready crop changed before the action.");
        addMatch(current,crop);
        List<Match> anchors=matchingAnchors(reference,current,target);
        for(Match anchor:anchors)addMatch(current,anchor);
        if(anchors.size()<2)
            return new Recheck(false,current,crop,anchors.size(),"Two stationary landmarks were not retained before the action.");
        // Another tree of the crop's own kind can be a valid separate landmark.
        // Reacquire other known object kinds too, retaining the existing farm rule.
        for(Match previous:reference.found)if(current.get(previous.name)==null){
            Match again=current.matching(previous,192*12);
            if(previous.same(again))addMatch(current,again);
        }
        if(!current.farm())
            return new Recheck(false,current,crop,anchors.size(),"The current frame no longer confirms the farm scene.");
        return new Recheck(true,current,crop,anchors.size(),"The ready crop and stationary landmarks match the current frame.");
    }
    private static void addMatch(Result scene,Match match){
        if(scene.get(match.name)==null)scene.found.add(match);
        List<Match> matches=scene.candidates.computeIfAbsent(match.name,k->new ArrayList<>());
        for(Match old:matches)if(old.same(match))return;
        matches.add(match);
        if(match.name.equals("wheat"))scene.wheatPlots.add(match);
    }
    static Match nextWheat(Result scene,List<Match> attempted){
        if(scene==null||!scene.farm())return null;
        for(Match m:scene.wheatPlots){
            if(!harvestReady(scene,m)||stableAnchors(scene,scene,m)<2)continue;
            // Reject a different candidate at a plot already attempted in this session.
            boolean used=false;
            for(Match old:attempted)if(Math.abs(old.cx()-m.cx())<=12&&Math.abs(old.cy()-m.cy())<=12){used=true;break;}
            if(!used)return m;
        }
        return null;
    }
    static boolean harvestType(String name){
        return "wheat".equals(name)||"apple tree".equals(name)||"pear tree".equals(name)||"grapes".equals(name);
    }
    static Match nextHarvest(Result scene,List<Match> attempted){
        return nextHarvest(scene,attempted,Collections.emptyList(),m->true);
    }
    static Match nextHarvest(Result scene,List<Match> attempted,List<MissionGoal> goals,java.util.function.Predicate<Match> eligible){
        if(scene==null||!scene.farm())return null;
        List<Match> jobs=new ArrayList<>();
        for(String name:new String[]{"wheat","apple tree","pear tree","grapes"}){
            for(Match m:scene.matches(name)){
                if(m.error>=192*6)continue;
                boolean used=false;
                for(Match old:attempted)if(Math.abs(old.cx()-m.cx())<=14&&Math.abs(old.cy()-m.cy())<=14){used=true;break;}
                if(!used)jobs.add(m);
            }
        }
        jobs.sort(Comparator.comparingInt((Match m)->missionPriority(m,goals)).thenComparingInt(m->m.name.equals("wheat")?0:1).thenComparingInt(m->m.error));
        for(Match job:jobs){
            if(eligible.test(job)&&harvestReady(scene,job)&&stableAnchors(scene,scene,job)>=2)return job;
        }
        return null;
    }
    // Read-only candidate listing for the visual preview; never authorizes an action.
    static List<Match> previewTargets(Result scene){
        List<Match> out=new ArrayList<>();
        if(scene==null||!scene.farm())return out;
        for(String name:new String[]{"wheat","apple tree","pear tree","grapes"})out.addAll(scene.matches(name));
        out.sort(Comparator.comparingInt(m->m.error));
        return out;
    }
    static String selectionReport(Result scene,List<Match> attempted,java.util.function.Predicate<Match> eligible){
        if(scene==null)return "No visual farm scan available.";
        if(!scene.farm())return "Farm scene not confirmed; "+scene.found.size()+" object types detected.";
        int total=0,used=0,blocked=0,notReady=0,anchors=0,ready=0;
        for(String name:new String[]{"wheat","apple tree","pear tree","grapes"})for(Match m:scene.matches(name)){
            total++;
            boolean repeat=false;
            for(Match old:attempted)if(Math.abs(old.cx()-m.cx())<=14&&Math.abs(old.cy()-m.cy())<=14){repeat=true;break;}
            if(repeat){used++;continue;}
            if(!eligible.test(m)){blocked++;continue;}
            if(!harvestReady(scene,m)){notReady++;continue;}
            if(stableAnchors(scene,scene,m)<2){anchors++;continue;}
            ready++;
        }
        return "Crop candidates "+total+"; eligible "+ready+"; overlay/geometry "+blocked+"; readiness "+notReady+"; landmarks "+anchors+"; already attempted "+used+".";
    }
    static int missionPriority(Match m,List<MissionGoal> goals){
        if(goals==null)return 1;
        for(MissionGoal g:goals){
            if(g==null||g.remaining()==0||(g.action!=0&&g.action!=2))continue;
            String item=g.itemKey();
            if(m.name.equals("wheat")&&item.equals("wheat")||
               m.name.equals("apple tree")&&(item.equals("apple")||item.equals("apples"))||
               m.name.equals("pear tree")&&(item.equals("pear")||item.equals("pears"))||
               m.name.equals("grapes")&&(item.equals("grape")||item.equals("grapes")))return 0;
        }
        return 1;
    }
    private static boolean fruitPixel(String name,int p){
        int r=(p>>16)&255,g=(p>>8)&255,b=p&255;
        switch(name){
            case "apple tree":return r>100&&r*4>g*5&&r*20>b*27;
            case "pear tree":return r>=110&&g>=130&&r*100>=g*65&&r*100<=g*105&&b*2<g;
            case "grapes":return r>=50&&b>=45&&r*10>g*12&&b*10>g*11;
            default:return false;
        }
    }
    private static boolean leaf(int p){
        int r=(p>>16)&255,g=(p>>8)&255,b=p&255;
        return g>65&&g*10>r*11&&g*10>b*13;
    }
    private static boolean hasImage(Result scene){
        return scene!=null&&scene.width>0&&scene.height>0&&scene.pixels!=null&&
                (long)scene.width*scene.height==scene.pixels.length;
    }
    private static boolean validBox(Result scene,Match m){
        return hasImage(scene)&&m!=null&&m.w>=8&&m.h>=8&&m.w<=64&&m.h<=64&&
                m.x>=0&&m.y>=0&&m.x<=scene.width-m.w&&m.y<=scene.height-m.h;
    }
    private static boolean currentCropMatches(Result scene,Match m){
        if(!validBox(scene,m)||scene.red==null||m.error<0)return false;
        for(Template t:T)if(t.name.equals(m.name)){
            int error=0,s=scene.width+1;
            for(int k=0;k<64;k++){
                int i=k%8,j=k/8,x0=m.x+i*m.w/8,x1=m.x+(i+1)*m.w/8;
                int y0=m.y+j*m.h/8,y1=m.y+(j+1)*m.h/8,area=(x1-x0)*(y1-y0),v=t.p[k];
                error+=Math.abs(sum(scene.red,s,x0,y0,x1,y1)/area-((v>>16)&255))+
                        Math.abs(sum(scene.green,s,x0,y0,x1,y1)/area-((v>>8)&255))+
                        Math.abs(sum(scene.blue,s,x0,y0,x1,y1)/area-(v&255));
                if(error>=192*6)return false;
            }
            return true;
        }
        return false;
    }
    private static int fruitCount(Result scene,Match m){
        if(!validBox(scene,m))return -1;
        int n=0;
        for(int y=m.y;y<m.y+m.h;y++)for(int x=m.x;x<m.x+m.w;x++)if(fruitPixel(m.name,scene.pixels[y*scene.width+x]))n++;
        return n;
    }
    static boolean appleReady(Result scene,Match m){return m!=null&&m.name.equals("apple tree")&&harvestReady(scene,m);}
    static boolean harvestReady(Result scene,Match m){
        // A Match can come from an older frame. Its cached score cannot establish
        // readiness in this frame, particularly when neither wheat nor soil remains.
        if(m==null||!harvestType(m.name)||m.error>=192*6||!currentCropMatches(scene,m))return false;
        if(m.name.equals("wheat")){
            // This plot cannot later prove a new soil transition if soil already matches.
            return scene.nearby("empty soil",m.cx(),m.y+m.h-3,7,192*8)==null;
        }
        return fruitCount(scene,m)>=Math.max(12,m.w*m.h/35);
    }
    // Hypothesized visual state change, not proof of an actual inventory increase.
    static boolean fruitCollected(Result before,Result after,Match target){
        if(target==null||target.name.equals("wheat")||!harvestReady(before,target)||after==null||after.pixels==null||stableAnchors(before,after,target)<2)return false;
        int old=fruitCount(before,target),now=fruitCount(after,target);
        if(now<0||now*2>old||old-now<12)return false;
        int leaves=0,retained=0,fruitToLeaf=0;
        for(int y=target.y;y<target.y+target.h;y++)for(int x=target.x;x<target.x+target.w;x++){
            int i=y*before.width+x,a=before.pixels[i],b=after.pixels[i];
            if(fruitPixel(target.name,a)){
                if(leaf(b)&&!fruitPixel(target.name,b))fruitToLeaf++;
                continue;
            }
            if(!leaf(a))continue;
            leaves++;
            int diff=Math.abs(((a>>16)&255)-((b>>16)&255))+Math.abs(((a>>8)&255)-((b>>8)&255))+Math.abs((a&255)-(b&255));
            if(leaf(b)&&diff<105)retained++;
        }
        return fruitToLeaf*2>=old && leaves>=target.w*target.h/3&&retained*4>=leaves*3;
    }
    // Both halves use the tapped rectangle in normalized screen coordinates.
    static int[] harvestPair(Result before,Result after,Match target){
        if(target==null||!harvestType(target.name)||before==null||after==null||
                before.pixels==null||after.pixels==null||before.width!=after.width||before.height!=after.height||
                target.w<=0||target.h<=0||target.w>64||target.h>64||
                target.x<0||target.y<0||target.x>before.width-target.w||target.y>before.height-target.h)return null;
        int[] pair=new int[2*target.w*target.h];
        for(int row=0;row<target.h;row++){
            int source=(target.y+row)*before.width+target.x;
            int destination=row*2*target.w;
            System.arraycopy(before.pixels,source,pair,destination,target.w);
            System.arraycopy(after.pixels,source,pair,destination+target.w,target.w);
        }
        return pair;
    }
    enum HarvestOutcome {
        NO_FRAME(false,"No comparable farm images are available."),
        NOT_READY(false,"The original crop was not verified ready in the before image."),
        SCENE_CHANGED(false,"Farm size or stationary landmarks no longer match."),
        SOIL_APPEARED(true,"New bare soil matches at the tapped crop; inventory is not checked."),
        FRUIT_REDUCED(true,"Fruit reduced while the surrounding canopy stayed stable; inventory is not checked."),
        CROP_UNCHANGED(false,"The ready crop reference still matches at the tapped position."),
        UNKNOWN(false,"The tapped area does not match a known harvested state.");
        final boolean changed;final String message;
        HarvestOutcome(boolean changed,String message){this.changed=changed;this.message=message;}
    }
    // Describes only the states supported by the existing references. In particular,
    // unknown pixels cannot establish growing, planted, or a successful inventory change.
    static HarvestOutcome harvestOutcome(Result before,Result after,Match target){
        if(!hasImage(before)||!hasImage(after))return HarvestOutcome.NO_FRAME;
        if(!harvestReady(before,target))return HarvestOutcome.NOT_READY;
        if(stableAnchors(before,after,target)<2)return HarvestOutcome.SCENE_CHANGED;
        if((target.name.equals("wheat")||target.name.equals("grapes"))&&changedToSoil(before,after,target))
            return HarvestOutcome.SOIL_APPEARED;
        if(!target.name.equals("wheat")&&fruitCollected(before,after,target))return HarvestOutcome.FRUIT_REDUCED;
        Match remains=after.matching(target,192*6);
        return target.same(remains)&&harvestReady(after,remains)?HarvestOutcome.CROP_UNCHANGED:HarvestOutcome.UNKNOWN;
    }
    static boolean harvestChanged(Result before,Result after,Match target){
        return harvestOutcome(before,after,target).changed;
    }
    static int stableAnchors(Result before,Result after,Match target){
        return matchingAnchors(before,after,target).size();
    }
    private static List<Match> matchingAnchors(Result before,Result after,Match target){
        List<Match> matched=new ArrayList<>(),used=new ArrayList<>();
        if(before==null||after==null||target==null||before.width!=after.width||before.height!=after.height)return matched;
        for(Match best:before.found){
            if(best.name.equals("wheat")||best.name.equals("empty soil")||best.error>=192*10)continue;
            List<Match> landmarks=before.matches(best.name);
            if(landmarks.isEmpty())landmarks=Collections.singletonList(best);
            for(Match landmark:landmarks){
                if(overlaps(landmark,target,3))continue;
                if(Math.hypot(landmark.cx()-target.cx(),landmark.cy()-target.cy())<Math.max(landmark.w,landmark.h)/2.0+14)continue;
                boolean occupied=false;
                for(Match other:used)if(overlaps(landmark,other,0)){occupied=true;break;}
                if(occupied)continue;
                Match again=before==after?landmark:after.matching(landmark,192*10);
                if(!landmark.same(again))continue;
                used.add(landmark);
                matched.add(again);
                break; // Each kind of landmark contributes at most once.
            }
        }
        return matched;
    }
    private static boolean overlaps(Match a,Match b,int margin){
        return a.x<b.x+b.w+margin&&b.x<a.x+a.w+margin&&
                a.y<b.y+b.h+margin&&b.y<a.y+a.h+margin;
    }
    // Visual evidence only, not confirmation of server-side inventory or reward.
    static boolean changedToSoil(Result before,Result after,Match target){
        if(!harvestReady(before,target)||stableAnchors(before,after,target)<2)return false;
        if(!target.name.equals("wheat")&&!target.name.equals("grapes"))return false;
        if(after.nearby(target.name,target.cx(),target.cy(),7,192*12)!=null)return false;
        int soilY=target.y+target.h-3;
        Match oldSoil=before.nearby("empty soil",target.cx(),soilY,7,192*8);
        Match newSoil=after.nearby("empty soil",target.cx(),soilY,7,192*8);
        return newSoil!=null&&oldSoil==null;
    }
}
