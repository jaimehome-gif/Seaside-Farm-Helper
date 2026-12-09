package com.seaside.helper;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.*;
import javax.imageio.ImageIO;

/** Run from repository root. Fixtures contain only cropped game scenery. */
public final class FarmReplayTest {
    static int[] pixels(String name,int dx,int dy) throws Exception {
        BufferedImage crop=ImageIO.read(new File("tests/fixtures/"+name+".png"));
        int w=480,h=221;
        int[] pixels=new int[w*h];
        crop.getRGB(0,0,crop.getWidth(),crop.getHeight(),pixels,dy*w+dx,w);
        return pixels;
    }
    static FarmObjects.Result scene(String name,int dx,int dy) throws Exception {
        int[] pixels=pixels(name,dx,dy);
        // Exercise the same clarity gate as FarmTapService before matching crops.
        if(!VisualFarm.inspect(pixels,480,221).clear)
            throw new AssertionError("clear screenshot crop rejected: "+name);
        return FarmObjects.inspect(pixels,480,221);
    }
    static void authoredStageNegatives(FarmObjects.Result reference) throws Exception {
        // Composed tests from genuine game-authored textures, not captured game
        // transitions or a claim about the runtime meaning of every numbered stage.
        FarmObjects.Match wheat=reference.get("wheat");
        BufferedImage soil=ImageIO.read(new File("tests/fixtures/crop-stages/soil.png"));
        for(String name:Arrays.asList("wheat-seeds","wheat-sprouts","wheat-green-ears")){
            BufferedImage stage=ImageIO.read(new File("tests/fixtures/crop-stages/"+name+".png"));
            for(int percent:new int[]{80,100,120}){
                BufferedImage field=new BufferedImage(480,221,BufferedImage.TYPE_INT_RGB);
                field.setRGB(0,0,480,221,pixels("farm",120,64),0,480);
                java.awt.Graphics2D g=field.createGraphics();
                g.setColor(new java.awt.Color(0x85bc34));g.fillRect(wheat.x-8,wheat.y-8,wheat.w+16,wheat.h+20);
                g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                int cw=Math.round(stage.getWidth()*percent/100f),ch=Math.round(stage.getHeight()*percent/100f);
                int sw=Math.round(soil.getWidth()*percent/100f),sh=Math.round(soil.getHeight()*percent/100f);
                int soilY=wheat.y+wheat.h-3;
                g.drawImage(soil,wheat.cx()-sw/2,soilY-sh/2,sw,sh,null);
                g.drawImage(stage,wheat.cx()-cw/2,soilY-Math.round(ch*.87f),cw,ch,null);g.dispose();
                int[] composed=field.getRGB(0,0,480,221,null,0,480);
                FarmObjects.Result current=FarmObjects.inspect(composed,480,221);
                if(!current.farm()||FarmObjects.harvestReady(current,wheat)||
                        FarmObjects.recheck(composed,480,221,reference,wheat).ready)
                    throw new AssertionError("non-ready authored crop accepted: "+name+" "+percent+"%");
                for(FarmObjects.Match candidate:current.matches("wheat"))if(FarmObjects.harvestReady(current,candidate))
                    throw new AssertionError("authored crop generated a ready wheat candidate: "+name+" "+percent+"%");
            }
        }
    }
    public static void main(String[] args) throws Exception {
        FarmObjects.Result farm=scene("farm",120,64);
        FarmObjects.Result shifted=scene("farm",142,72);
        FarmObjects.Result coast=scene("coast",120,64);
        for(String name:Arrays.asList("wheat","apple tree","pear tree")){
            FarmObjects.Match m=farm.get(name);
            if(m==null||!FarmObjects.harvestReady(farm,m)||FarmObjects.harvestChanged(farm,farm,m)
                    ||FarmObjects.harvestChanged(farm,shifted,m)||FarmObjects.harvestChanged(farm,coast,m))
                throw new AssertionError(name);
            if(FarmObjects.harvestOutcome(farm,farm,m)!=FarmObjects.HarvestOutcome.CROP_UNCHANGED||
                    FarmObjects.harvestOutcome(farm,shifted,m)!=FarmObjects.HarvestOutcome.SCENE_CHANGED||
                    FarmObjects.harvestOutcome(farm,coast,m)!=FarmObjects.HarvestOutcome.SCENE_CHANGED)
                throw new AssertionError("unchanged/shifted/coast outcome: "+name);
            if(FarmObjects.harvestReady(coast,m))throw new AssertionError("stale crop accepted on coast: "+name);
            FarmObjects.Recheck fresh=FarmObjects.recheck(pixels("farm",120,64),480,221,farm,m);
            if(!fresh.ready||fresh.scene==farm||!fresh.scene.farm()||!m.same(fresh.target)||
                    !FarmObjects.harvestReady(fresh.scene,fresh.target)||fresh.stableLandmarks<2||
                    FarmObjects.stableAnchors(fresh.scene,farm,fresh.target)<2)
                throw new AssertionError("current local reference: "+name+" / "+fresh.message);
            if(FarmObjects.recheck(pixels("farm",142,72),480,221,farm,m).ready||
                    FarmObjects.recheck(pixels("coast",120,64),480,221,farm,m).ready)
                throw new AssertionError("local check accepted a changed scene: "+name);
        }
        FarmObjects.Match wheat=farm.get("wheat");
        // Fresh coordinates, within the existing three-pixel tolerance, are retained.
        FarmObjects.Recheck offset=FarmObjects.recheck(pixels("farm",122,66),480,221,farm,wheat);
        if(!offset.ready||offset.target.x!=wheat.x+2||offset.target.y!=wheat.y+2)
            throw new AssertionError("local check lost current crop coordinates");
        if(FarmObjects.recheck(null,480,221,farm,wheat).ready||
                FarmObjects.recheck(new int[10],480,221,farm,wheat).ready||
                FarmObjects.recheck(pixels("farm",120,64),480,222,farm,wheat).ready||
                FarmObjects.recheck(pixels("farm",120,64),480,221,null,wheat).ready||
                FarmObjects.recheck(pixels("farm",120,64),480,221,farm,null).ready)
            throw new AssertionError("local check accepted an invalid frame/reference");
        // These simulate a newly occluding/dimming panel, not every possible dialog.
        int[] covered=pixels("farm",120,64);
        for(int y=60;y<180;y++)Arrays.fill(covered,y*480+160,y*480+320,0xffeadac8);
        if(FarmObjects.recheck(covered,480,221,farm,wheat).ready)
            throw new AssertionError("local check accepted a panel over the crop");
        int[] dimmed=pixels("farm",120,64);
        for(int i=0;i<dimmed.length;i++){
            int v=dimmed[i];dimmed[i]=(((v>>16)&255)*3/5<<16)|(((v>>8)&255)*3/5<<8)|((v&255)*3/5);
        }
        if(FarmObjects.recheck(dimmed,480,221,farm,wheat).ready)
            throw new AssertionError("local check accepted a dimmed farm");
        // Same real crop pixels rendered larger, with the centre unchanged: the
        // size check must reject this even though the old location is still nearby.
        BufferedImage cropImage=new BufferedImage(wheat.w,wheat.h,BufferedImage.TYPE_INT_RGB);
        cropImage.setRGB(0,0,wheat.w,wheat.h,pixels("farm",120,64),wheat.y*480+wheat.x,480);
        int zoomW=Math.round(wheat.w*1.2f),zoomH=Math.round(wheat.h*1.2f);
        BufferedImage scaledCrop=new BufferedImage(zoomW,zoomH,BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D scaleGraphics=scaledCrop.createGraphics();
        scaleGraphics.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        scaleGraphics.drawImage(cropImage,0,0,zoomW,zoomH,null);scaleGraphics.dispose();
        int[] zoomed=pixels("farm",120,64);
        scaledCrop.getRGB(0,0,zoomW,zoomH,zoomed,(wheat.cy()-zoomH/2)*480+wheat.cx()-zoomW/2,480);
        if(FarmObjects.recheck(zoomed,480,221,farm,wheat).ready)
            throw new AssertionError("local check accepted a changed crop size");
        int[] live=pixels("farm",120,64);int changed=wheat.y*480+wheat.x;
        live[changed]^=1;
        FarmObjects.Recheck retained=FarmObjects.recheck(live,480,221,farm,wheat);
        if(!retained.ready)throw new AssertionError("local check rejected one-pixel sample change");
        int[] pair=FarmObjects.harvestPair(farm,retained.scene,retained.target);
        if(pair==null||pair[retained.target.w]!=(live[changed]))throw new AssertionError("fresh crop pixels were not retained");
        live[changed]=0;
        if(FarmObjects.harvestPair(farm,retained.scene,retained.target)[retained.target.w]!=pair[retained.target.w])
            throw new AssertionError("fresh crop pixels alias the capture buffer");
        if(FarmObjects.nextHarvest(farm,Collections.emptyList())==null
                ||FarmObjects.nextHarvest(coast,Collections.emptyList())!=null)
            throw new AssertionError("farm/coast selection");
        if(FarmObjects.previewTargets(farm).isEmpty()||!FarmObjects.previewTargets(coast).isEmpty())throw new AssertionError("preview farm/coast candidates");
        if(!FarmObjects.previewTargets(null).isEmpty())throw new AssertionError("missing preview scene");
        if(!FarmObjects.selectionReport(farm,Collections.emptyList(),m->false).contains("eligible 0"))throw new AssertionError("blocked crop report");
        if(!FarmObjects.selectionReport(coast,Collections.emptyList(),m->true).contains("not confirmed"))throw new AssertionError("coast rejection report");
        if(!FarmObjects.selectionReport(null,Collections.emptyList(),m->true).contains("No visual"))throw new AssertionError("missing scan report");
        // A strongly blurred version of the actual scenery must still be rejected.
        BufferedImage source=new BufferedImage(480,221,BufferedImage.TYPE_INT_RGB);
        source.setRGB(0,0,480,221,pixels("farm",120,64),0,480);
        float[] weights=new float[41*41];Arrays.fill(weights,1f/weights.length);
        BufferedImage blurred=new java.awt.image.ConvolveOp(new java.awt.image.Kernel(41,41,weights)).filter(source,null);
        int[] blurredPixels=blurred.getRGB(0,0,480,221,null,0,480);
        if(VisualFarm.clear(blurredPixels,480,221))throw new AssertionError("blurred scenery accepted");
        authoredStageNegatives(farm);
        System.out.println("Screenshot replay passed clarity, full matching and current local checks; changed scenes, missing frames, occluding/dimmed panels and blur rejected.");
    }
}
