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
        boolean same(Match b){return b!=null&&name.equals(b.name)&&Math.abs(cx()-b.cx())<=3&&Math.abs(cy()-b.cy())<=3;}
    }
    static final class Result {
        final List<Match> found=new ArrayList<>();
        final List<Match> strictSoil=new ArrayList<>();
        final int width,height;
        private int[] pixels;
        private static boolean fruit(String name,int color){
            int red=(color>>16)&255,green=(color>>8)&255,blue=color&255;
            if(name.equals("grapes"))return red>=85 && blue>=75 && Math.min(red,blue)>green+30;
            if(name.equals("pear tree"))return red>=160 && green>=red && green-red<42 && blue<65;
            return name.equals("apple tree") && red>=105 && red>green*1.55 && green>blue*1.25;
        }
        private static boolean leaf(int color){
            int red=(color>>16)&255,green=(color>>8)&255,blue=color&255;
            return green>=65 && green>red*1.2 && green>blue*1.5;
        }
        private boolean contains(Match m){
            return pixels!=null && m!=null && m.x>=0 && m.y>=0 && m.x+m.w<=width && m.y+m.h<=height;
        }
        boolean hasFruit(Match tree){
            if(!contains(tree)||tree.error>192*6)return false;
            int[] quadrants=new int[4];
            int leaves=0;
            for(int y=1;y<tree.h-1;y++)for(int x=1;x<tree.w-1;x++){
                int color=pixels[(tree.y+y)*width+tree.x+x];
                if(leaf(color))leaves++;
                if(fruit(tree.name,color))quadrants[(y>=tree.h/2?2:0)+(x>=tree.w/2?1:0)]++;
            }
            int clusters=0;
            for(int count:quadrants)if(count>=4)clusters++;
            return clusters>=3 && leaves>tree.w*tree.h/3;
        }
        boolean fruitCleared(Result after,Match tree){
            if(!hasFruit(tree)||after==null||width!=after.width||height!=after.height||!after.contains(tree))return false;
            int fruit=0,turnedGreen=0,foliage=0,stableLeaves=0,remaining=0;
            for(int y=1;y<tree.h-1;y++)for(int x=1;x<tree.w-1;x++){
                int i=(tree.y+y)*width+tree.x+x;
                int before=pixels[i],now=after.pixels[i];
                if(fruit(tree.name,now))remaining++;
                if(fruit(tree.name,before)){fruit++;if(leaf(now))turnedGreen++;}
                if(leaf(before)&&!fruit(tree.name,before)){
                    foliage++;
                    int drift=Math.abs(((before>>16)&255)-((now>>16)&255))
                            +Math.abs(((before>>8)&255)-((now>>8)&255))+Math.abs((before&255)-(now&255));
                    if(leaf(now)&&drift<=50)stableLeaves++;
                }
            }
            return remaining*4<=fruit && turnedGreen*4>=fruit*3 && stableLeaves*5>=foliage*4;
        }
        Match harvestTarget(List<Match> skipped){
            for(String name:Arrays.asList("wheat","apple tree","pear tree","grapes")){
                Match target=get(name);
                if(found.size()<3||target==null||skipped.stream().anyMatch(target::same))continue;
                if(name.equals("wheat")){
                    if(farm() && target.error<=192*6 && !soilAt(target))return target;
                }else if(hasFruit(target))return target;
            }
            return null;
        }
        boolean soilAt(Match wheat){
            for(Match soil:strictSoil){
                if(Math.abs(soil.cx()-wheat.cx())<=wheat.w/3 &&
                   Math.abs(soil.cy()-(wheat.y+wheat.h-soil.h/2))<=soil.h/2)return true;
            }
            return false;
        }
        Result(int w,int h){width=w;height=h;}
        Match get(String name){for(Match m:found)if(m.name.equals(name))return m;return null;}
        boolean farm(){return found.size()>=3&&get("wheat")!=null&&(get("empty soil")!=null||get("apple tree")!=null||get("pear tree")!=null);}
        String message(){ArrayList<String> names=new ArrayList<>();for(Match m:found)names.add(m.name);return names.isEmpty()?"No farm reference matched.":"Visual matches: "+String.join(", ",names);}
    }
    private static int sum(int[] a,int s,int x,int y,int x2,int y2){return a[y2*s+x2]-a[y*s+x2]-a[y2*s+x]+a[y*s+x];}
    static Result inspect(int[] p,int w,int h){
        Result out=new Result(w,h);
        if(p==null||w!=480||h<180||h>280||p.length!=w*h)return out;
        out.pixels=p;
        int s=w+1,n=s*(h+1);int[] R=new int[n],G=new int[n],B=new int[n];
        for(int y=0;y<h;y++){int r=0,g=0,b=0;for(int x=0;x<w;x++){int v=p[y*w+x],i=(y+1)*s+x+1;r+=(v>>16)&255;g+=(v>>8)&255;b+=v&255;R[i]=R[i-s]+r;G[i]=G[i-s]+g;B[i]=B[i-s]+b;}}
        for(Template t:T){Match best=null;int bound=192*12;
            for(int pct:new int[]{90,100,110}){
                int a=Math.round(t.w*pct/100f),b=Math.round(t.h*pct/100f);
                for(int y=h/6;y+b<h-h/12;y++)for(int x=w/10;x+a<w-w/20;x++){
                    int error=0;
                    int limit=t.name.equals("empty soil")?Math.max(bound,192*6+1):bound;
                    for(int k=0;k<64&&error<limit;k++){
                        int i=k%8,j=k/8,x0=x+i*a/8,x1=x+(i+1)*a/8,y0=y+j*b/8,y1=y+(j+1)*b/8,area=(x1-x0)*(y1-y0),v=t.p[k];
                        error+=Math.abs(sum(R,s,x0,y0,x1,y1)/area-((v>>16)&255))+Math.abs(sum(G,s,x0,y0,x1,y1)/area-((v>>8)&255))+Math.abs(sum(B,s,x0,y0,x1,y1)/area-(v&255));
                    }
                    if(t.name.equals("empty soil")&&error<=192*6)
                        out.strictSoil.add(new Match(t.name,x,y,a,b,error));
                    if(error<bound){bound=error;best=new Match(t.name,x,y,a,b,error);}
                }
            }
            if(best!=null)out.found.add(best);
        }
        return out;
    }
}
