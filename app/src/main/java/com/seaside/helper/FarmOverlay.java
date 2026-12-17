package com.seaside.helper;

/** Geometry policy only. Moving controls still requires a fresh screen/action check. */
final class FarmOverlay {
    private FarmOverlay() {}

    static boolean insideFarm(float x,float y,int screenWidth,int screenHeight){
        return Float.isFinite(x)&&Float.isFinite(y)&&screenWidth>0&&screenHeight>0&&
                x>=screenWidth*.12f&&x<=screenWidth*.88f&&
                y>=screenHeight*.22f&&y<=screenHeight*.86f;
    }

    static boolean blocked(float x,float y,int left,int top,int right,int bottom,int radius){
        if(!Float.isFinite(x)||!Float.isFinite(y)||radius<0||right<=left||bottom<=top)return true;
        // Promote before expanding: a large radius must never wrap an edge inward.
        return x>=(double)left-radius&&x<=(double)right+radius&&
                y>=(double)top-radius&&y<=(double)bottom+radius;
    }

    static boolean canMoveToOppositeSide(float x,float y,int screenWidth,int screenHeight,
                                         int panelWidth,int panelHeight,boolean currentlyLeft,int radius){
        if(!insideFarm(x,y,screenWidth,screenHeight)||radius<0||
                panelWidth<=0||panelHeight<=0||panelWidth>screenWidth||panelHeight>screenHeight)return false;
        int left=currentlyLeft?screenWidth-panelWidth:0;
        int top=(screenHeight-panelHeight)/2;
        return !blocked(x,y,left,top,left+panelWidth,top+panelHeight,radius);
    }
}
