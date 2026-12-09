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
        }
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
        System.out.println("Screenshot replay passed through clarity and crop matching for ripe crops, unchanged crops, a shifted view and the coast. Blurred scenery rejected.");
    }
}
