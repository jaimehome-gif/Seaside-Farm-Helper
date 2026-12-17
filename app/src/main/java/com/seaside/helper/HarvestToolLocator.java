package com.seaside.helper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * Conservative, image-only detection of a newly revealed farming tool after
 * selecting a still-ripe wheat plot. Source is three independent normalized
 * screenshots: before selection and two afterwards.
 *
 * This does not identify a sickle by itself. It authorizes only a SINGLE
 * candidate for the caller to verify against a still-ripe wheat plot and
 * all existing game-window, OCR, safety, geometry and gesture checks.
 */
final class HarvestToolLocator {
    private static final int CELL=4;
    private HarvestToolLocator(){}

    static final class Candidate {
        final int x,y,w,h;
        final int changedCells;
        Candidate(int x,int y,int w,int h,int changedCells){
            this.x=x;this.y=y;this.w=w;this.h=h;this.changedCells=changedCells;
        }
        int cx(){return x+w/2;}
        int cy(){return y+h/2;}
        boolean agrees(Candidate b){
            return b!=null&&Math.abs(cx()-b.cx())<=4&&Math.abs(cy()-b.cy())<=4
                &&Math.abs(w-b.w)<=8&&Math.abs(h-b.h)<=8;
        }
        String report(){return "One stable tool-shaped change at ("+cx()+","+cy()+"), "+w+"x"+h+"; appearance is not a verified sickle.";}
    }

    static Candidate locate(int[] before,int[] first,int[] second,
                            int width,int height,int tx,int ty,int tw,int th){
        if(!valid(before,width,height)||!valid(first,width,height)||!valid(second,width,height)
            ||width<240||height<120||tw<8||th<8||tx<0||ty<0
            ||tx+tw>width||ty+th>height)return null;
        if(outsideSceneChanged(before,first,width,height,tx,ty,tw,th)
            ||outsideSceneChanged(before,second,width,height,tx,ty,tw,th))return null;
        Candidate a=locateOne(before,first,width,height,tx,ty,tw,th);
        Candidate b=locateOne(before,second,width,height,tx,ty,tw,th);
        if(a==null||!a.agrees(b)||!stable(first,second,width,height,b)||!textured(second,width,b)||!metalAndHandlePalette(second,width,b))return null;
        return b;
    }

    private static boolean valid(int[] pixels,int width,int height){
        return pixels!=null&&width>0&&height>0&&pixels.length==(long)width*height;
    }
    private static int distance(int a,int b){
        return Math.abs(((a>>16)&255)-((b>>16)&255))
             +Math.abs(((a>>8)&255)-((b>>8)&255))
             +Math.abs((a&255)-(b&255));
    }
    private static boolean outsideSceneChanged(int[] before,int[] after,
                               int w,int h,int tx,int ty,int tw,int th){
        int samples=0,changed=0;
        int r=Math.max(65,w*65/480);
        int rx0=tx-r,ry0=ty-r,rx1=tx+tw+r,ry1=ty+th+r;
        for(int y=h/7;y<h-h/9;y+=8)for(int x=w/10;x<w-w/10;x+=8){
            if(x>=rx0&&x<=rx1&&y>=ry0&&y<=ry1)continue;
            samples++;
            if(distance(before[y*w+x],after[y*w+x])>110)changed++;
        }
        // A scrolling map or a modal can look like a new icon. Never infer a
        // tool from globally different screenshots.
        return samples<40||changed*100>samples*9;
    }

    private static Candidate locateOne(int[] before,int[] after,int w,int h,
                                       int tx,int ty,int tw,int th){
        int radiusX=Math.max(70,w*70/480);
        int radiusY=Math.max(58,h*58/221);
        int x0=Math.max((int)(w*.12),tx-radiusX);
        int x1=Math.min((int)(w*.88),tx+tw+radiusX);
        int y0=Math.max((int)(h*.18),ty-radiusY);
        int y1=Math.min((int)(h*.88),ty+th+radiusY);
        int nx=(x1-x0)/CELL,ny=(y1-y0)/CELL;
        if(nx<4||ny<4)return null;
        boolean[] grid=new boolean[nx*ny];
        int pad=Math.max(4,w*5/480);
        for(int gy=0;gy<ny;gy++)for(int gx=0;gx<nx;gx++){
            int x=x0+gx*CELL,y=y0+gy*CELL,changed=0;
            if(x<tx+tw+pad&&x+CELL>tx-pad&&y<ty+th+pad&&y+CELL>ty-pad)continue;
            for(int yy=0;yy<CELL;yy++)for(int xx=0;xx<CELL;xx++)
                if(distance(before[(y+yy)*w+x+xx],after[(y+yy)*w+x+xx])>105)changed++;
            grid[gy*nx+gx]=changed>=7;
        }
        boolean[] visited=new boolean[grid.length];
        List<Candidate> possible=new ArrayList<>();
        int substantial=0;
        for(int gy=0;gy<ny;gy++)for(int gx=0;gx<nx;gx++){
            int index=gy*nx+gx;
            if(!grid[index]||visited[index])continue;
            ArrayDeque<Integer> queue=new ArrayDeque<>();queue.add(index);visited[index]=true;
            int left=gx,right=gx,top=gy,bottom=gy,count=0;
            while(!queue.isEmpty()){
                int cell=queue.removeFirst(),cy=cell/nx,cx=cell%nx;count++;
                left=Math.min(left,cx);right=Math.max(right,cx);
                top=Math.min(top,cy);bottom=Math.max(bottom,cy);
                for(int dy=-1;dy<=1;dy++)for(int dx=-1;dx<=1;dx++){
                    if(dx==0&&dy==0)continue;
                    int yy=cy+dy,xx=cx+dx;
                    if(xx<0||xx>=nx||yy<0||yy>=ny)continue;
                    int other=yy*nx+xx;
                    if(grid[other]&&!visited[other]){visited[other]=true;queue.add(other);}
                }
            }
            if(count>=8)substantial++;
            int cw=(right-left+1)*CELL,ch=(bottom-top+1)*CELL;
            if(count<10||cw<12||ch<16||cw>56||ch>62
                ||cw*100<ch*58||cw*100>ch*142
                ||count*100<(right-left+1)*(bottom-top+1)*28)continue;
            Candidate candidate=new Candidate(x0+left*CELL,y0+top*CELL,cw,ch,count);
            if(candidate.cx()<w*.12||candidate.cx()>w*.88
                ||candidate.cy()<h*.20||candidate.cy()>h*.86)continue;
            possible.add(candidate);
        }
        // Even if another apparent tool shape is outside the preferred size
        // range, multiple substantial changes make the action ambiguous.
        return substantial==1&&possible.size()==1?possible.get(0):null;
    }

    private static boolean stable(int[] first,int[] second,int w,int h,Candidate c){
        int good=0,total=0;
        for(int y=c.y;y<c.y+c.h;y+=2)for(int x=c.x;x<c.x+c.w;x+=2){
            if(x<0||x>=w||y<0||y>=h)return false;
            total++;if(distance(first[y*w+x],second[y*w+x])<=65)good++;
        }
        return total>24&&good*100>=total*89;
    }

    /**
     * Game artwork depicts a metal sickle blade and a brown/yellow handle.
     * Reject a single coloured fertilizer/shop control even if its geometry
     * resembles the new tool. This is a conservative appearance heuristic,
     * not definitive recognition of a particular sprite.
     */
    private static boolean metalAndHandlePalette(int[] pixels,int width,Candidate c){
        int metal=0,handle=0,n=0;
        for(int y=c.y;y<c.y+c.h;y+=2)for(int x=c.x;x<c.x+c.w;x+=2){
            int p=pixels[y*width+x],r=(p>>16)&255,g=(p>>8)&255,b=p&255;
            int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b));
            if(max-min<=44&&r>=85&&r<=238)metal++;
            if(r>=95&&r>g+22&&g>=b-8&&r>b+45)handle++;
            n++;
        }
        return n>=28&&metal*100>=n*9&&handle*100>=n*9;
    }

    private static boolean textured(int[] frame,int width,Candidate c){
        long rs=0,gs=0,bs=0,count=0;
        for(int y=c.y;y<c.y+c.h;y+=2)for(int x=c.x;x<c.x+c.w;x+=2){
            int pixel=frame[y*width+x];rs+=(pixel>>16)&255;gs+=(pixel>>8)&255;bs+=pixel&255;count++;
        }
        if(count==0)return false;
        long r=rs/count,g=gs/count,b=bs/count,deviation=0;
        for(int y=c.y;y<c.y+c.h;y+=2)for(int x=c.x;x<c.x+c.w;x+=2){
            int p=frame[y*width+x];
            deviation+=Math.abs(((p>>16)&255)-r)
                +Math.abs(((p>>8)&255)-g)+Math.abs((p&255)-b);
        }
        return deviation>=count*45;
    }
}
