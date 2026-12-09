package com.seaside.helper;

public final class FarmOverlayTest {
    private static void check(boolean value,String message){if(!value)throw new AssertionError(message);}

    public static void main(String[] args){
        check(FarmOverlay.insideFarm(120,220,1000,1000),"lower farm boundary is inclusive");
        check(FarmOverlay.insideFarm(880,860,1000,1000),"upper farm boundary is inclusive");
        check(!FarmOverlay.insideFarm(119,500,1000,1000),"left HUD is outside farm");
        check(!FarmOverlay.insideFarm(881,500,1000,1000),"right HUD is outside farm");
        check(!FarmOverlay.insideFarm(500,219,1000,1000),"top HUD is outside farm");
        check(!FarmOverlay.insideFarm(500,861,1000,1000),"bottom HUD is outside farm");
        check(!FarmOverlay.insideFarm(Float.NaN,500,1000,1000),"NaN cannot authorize movement");
        check(!FarmOverlay.insideFarm(500,Float.POSITIVE_INFINITY,1000,1000),"infinity cannot authorize movement");
        check(!FarmOverlay.insideFarm(500,500,0,1000),"missing screen width rejected");
        check(!FarmOverlay.insideFarm(500,500,1000,-1),"invalid screen height rejected");

        check(FarmOverlay.blocked(90,190,100,200,300,400,10),"expanded top-left boundary blocked");
        check(FarmOverlay.blocked(310,410,100,200,300,400,10),"expanded bottom-right boundary blocked");
        check(!FarmOverlay.blocked(89,250,100,200,300,400,10),"outside horizontal expansion clear");
        check(!FarmOverlay.blocked(200,411,100,200,300,400,10),"outside vertical expansion clear");
        check(FarmOverlay.blocked(Float.NaN,250,100,200,300,400,10),"invalid point blocks");
        check(FarmOverlay.blocked(200,250,300,200,100,400,10),"reversed bounds block");
        check(FarmOverlay.blocked(200,250,100,200,100,400,10),"empty bounds block");
        check(FarmOverlay.blocked(200,250,100,200,300,400,-1),"negative radius blocks");
        check(FarmOverlay.blocked(2_000_000_000f,250,100,200,300,400,Integer.MAX_VALUE),"large radius cannot overflow");

        check(FarmOverlay.canMoveToOppositeSide(2000,600,2400,1080,640,700,false,48),"right crop cleared by left panel");
        check(FarmOverlay.canMoveToOppositeSide(400,600,2400,1080,640,700,true,48),"left crop cleared by right panel");
        check(!FarmOverlay.canMoveToOppositeSide(1200,600,2400,1080,1400,700,false,48),"wide opposite panel still covers central crop");
        check(!FarmOverlay.canMoveToOppositeSide(688,600,2400,1080,640,700,false,48),"opposite panel margin remains blocked");
        check(FarmOverlay.canMoveToOppositeSide(689,600,2400,1080,640,700,false,48),"point beyond opposite margin clears");
        check(!FarmOverlay.canMoveToOppositeSide(100,600,2400,1080,640,700,true,48),"moving cannot authorize HUD target");
        check(!FarmOverlay.canMoveToOppositeSide(2000,100,2400,1080,640,700,false,48),"moving cannot authorize top controls");
        check(!FarmOverlay.canMoveToOppositeSide(2000,600,2400,1080,0,700,false,48),"unmeasured panel rejected");
        check(!FarmOverlay.canMoveToOppositeSide(2000,600,2400,1080,2401,700,false,48),"oversized panel rejected");
        check(!FarmOverlay.canMoveToOppositeSide(2000,600,2400,1080,640,1081,false,48),"panel taller than screen rejected");
        check(!FarmOverlay.canMoveToOppositeSide(2000,600,2400,1080,640,700,false,-1),"negative radius cannot authorize movement");
        check(!FarmOverlay.canMoveToOppositeSide(2000,600,2400,1080,640,700,false,Integer.MAX_VALUE),"huge radius blocks both sides");
        check(!FarmOverlay.canMoveToOppositeSide(1_000_000_000f,1_073_741_824f,Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE-1,700,false,48),"extreme valid dimensions do not wrap");
        System.out.println("Farm overlay geometry and relocation checks passed");
    }
}
