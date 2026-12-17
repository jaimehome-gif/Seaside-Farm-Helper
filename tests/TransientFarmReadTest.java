package com.seaside.helper;
public final class TransientFarmReadTest {
    private static int count;
    private static void ok(boolean v,String reason){count++;if(!v)throw new AssertionError(reason);}
    private static void expected(int n,String why,long now,long deadline,boolean game,boolean unsafe,
                                 TransientFarmRead.Decision decision,long delay){
        TransientFarmRead.Result r=TransientFarmRead.failure(n,why,now,deadline,game,unsafe);
        ok(r.decision==decision,"Read outcome "+n+" / "+why+" was "+r.decision);
        ok(r.delayMs==delay,"Delay for "+why+" should be "+delay);
    }
    public static void main(String[] args){
        expected(1,"Timed out during MATCHING",0,180000,true,false,TransientFarmRead.Decision.RETRY,900);
        expected(2,"Text recognizer failed: MLKit",2000,180000,true,false,TransientFarmRead.Decision.RETRY,1800);
        expected(3,"Timed out during TEXT",4000,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"Screenshot memory copy failed",0,180000,true,false,TransientFarmRead.Decision.RETRY,900);
        expected(1,"Screenshot unavailable",0,180000,true,false,TransientFarmRead.Decision.RETRY,900);
        expected(1,"Capture temporarily unavailable",0,180000,true,false,TransientFarmRead.Decision.RETRY,900);
        expected(1,"Game window unavailable after text recognition",0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"Display size or rotation changed during capture",0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"Read cancelled",0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"Warning dialog detected",0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"Timed out during matching",0,180000,false,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"Timed out during matching",0,180000,true,true,TransientFarmRead.Decision.STOP,0);
        expected(1,"Timed out during matching",180000,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"Timed out during matching",179500,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(2,"Timed out during matching",178500,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,"",0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(1,null,0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(0,"Timed out",0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        expected(5,"Timed out",0,180000,true,false,TransientFarmRead.Decision.STOP,0);
        ok(TransientFarmRead.MAX_RETRIES==2,"No unbounded OCR retry loop");
        StringBuilder longReason=new StringBuilder();
        for(int i=0;i<201;i++)longReason.append("x");
        ok(!TransientFarmRead.recoverable(longReason.toString()),"Long opaque error cannot authorize retry");
        System.out.println(count+" guarded transient read recovery assertions passed");
    }
}
