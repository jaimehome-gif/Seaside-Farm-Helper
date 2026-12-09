package com.seaside.helper;

/** Local image matcher. Reference from the user's clear daily chest screenshot.
 * Diagnostic only: a visual resemblance is not authorization to tap.
 */
final class VisualFarm {
    private static final int[] CHEST={
        0xb4e6a0,0x5ed063,0xd9eeb9,0xfbf4d0,0xfdf7d3,0xd6edb6,0x59cf60,0xb5e6a0,
        0x60d064,0xf4dfb0,0xd7b17b,0xc08041,0xc68c5b,0xf3e4bf,0xf9f6d0,0x5fd162,
        0xdff0bc,0xeed7a9,0xd99951,0xf09a41,0xe1a664,0xb57d4b,0xb2845c,0xdbecb8,
        0xfef6d1,0xdbba8a,0xecbc84,0xf5c587,0xdcb07a,0x954617,0x7a300d,0xf2e6c2,
        0xfef7d3,0xdcb98b,0xdabea0,0xddbb91,0xac6834,0x7e300c,0x974f25,0xfdf5d1,
        0xe1f1bf,0xe8d2aa,0xd7aa7b,0xc89761,0x944818,0x82350e,0xa87652,0xdff0bd,
        0x64d268,0xf9f1cd,0xe0c196,0xcca26f,0x975225,0xaf8b6d,0xe7e0bd,0x62d166,
        0xa4e194,0x69d36b,0xe9f2c4,0xfcf4d0,0xf9efcc,0xe5f1c1,0x64d166,0xa6e195
    };
    static final class Result {
        final boolean clear, chest; final int x,y;
        Result(boolean clear,boolean chest,int x,int y){this.clear=clear;this.chest=chest;this.x=x;this.y=y;}
        String message(){return !clear?"Image too blurred or flat. Close phone/game overlays and read again.":chest?"Visual match: daily chest icon (review only).":"Image clear; no known chest icon matched.";}
    }
    private static int gray(int v){return (77*((v>>16)&255)+150*((v>>8)&255)+29*(v&255))>>8;}
    static boolean clear(int[] p,int w,int h){
        if(p==null||w<32||h<32||p.length!=w*h)return false;
        // Water or grass on the left does not make a detailed farm on the right blurry.
        // The helper hides itself before capture. Check separate interior regions,
        // retaining the existing edge threshold and requiring detail in two columns
        // so one small, sharp control cannot make an otherwise flat image pass.
        int detailedColumns=0;
        int left=w/10,right=w-w/10,top=h/8,bottom=h-h/8;
        for(int column=0;column<3;column++){
            boolean detailed=false;
            for(int row=0;row<2;row++){
                int x0=left+(right-left)*column/3,x1=left+(right-left)*(column+1)/3;
                int y0=top+(bottom-top)*row/2,y1=top+(bottom-top)*(row+1)/2;
                int total=0,edges=0;
                for(int y=y0;y<y1-1;y++)for(int x=x0;x<x1-1;x++){
                    int v=gray(p[y*w+x]);
                    if(Math.abs(v-gray(p[y*w+x+1]))>12)edges++;
                    if(Math.abs(v-gray(p[(y+1)*w+x]))>12)edges++;
                    total+=2;
                }
                if(total>0&&edges*100>=total*2)detailed=true;
            }
            if(detailed)detailedColumns++;
        }
        return detailedColumns>=2;
    }
    private static int sum(int[] a,int stride,int x,int y,int x2,int y2){return a[y2*stride+x2]-a[y*stride+x2]-a[y2*stride+x]+a[y*stride+x];}
    static Result inspect(int[] p,int w,int h){
        if(!clear(p,w,h))return new Result(false,false,-1,-1);
        if(w!=480||h<140||h>360)return new Result(true,false,-1,-1);
        int stride=w+1,n=stride*(h+1);
        int[] red=new int[n],green=new int[n],blue=new int[n];
        for(int y=0;y<h;y++){
            int rr=0,gg=0,bb=0;
            for(int x=0;x<w;x++){
                int v=p[y*w+x],i=(y+1)*stride+x+1;
                rr+=(v>>16)&255;gg+=(v>>8)&255;bb+=v&255;
                red[i]=red[i-stride]+rr;green[i]=green[i-stride]+gg;blue[i]=blue[i-stride]+bb;
            }
        }
        int bx=-1,by=-1,best=192*19;
        for(int side:new int[]{24,26,28,30})for(int y=h/10;y+side<h;y+=2)for(int x=0;x+side<w;x+=2){
            int error=0;
            for(int k=0;k<64&&error<best;k++){
                int x0=x+(k%8)*side/8,x1=x+(k%8+1)*side/8;
                int y0=y+(k/8)*side/8,y1=y+(k/8+1)*side/8;
                int area=(x1-x0)*(y1-y0),v=CHEST[k];
                error+=Math.abs(sum(red,stride,x0,y0,x1,y1)/area-((v>>16)&255));
                error+=Math.abs(sum(green,stride,x0,y0,x1,y1)/area-((v>>8)&255));
                error+=Math.abs(sum(blue,stride,x0,y0,x1,y1)/area-(v&255));
            }
            if(error<best){best=error;bx=x+side/2;by=y+side/2;}
        }
        return new Result(true,bx>=0,bx,by);
    }
    static int[] referenceForTest(){return CHEST.clone();}
}
