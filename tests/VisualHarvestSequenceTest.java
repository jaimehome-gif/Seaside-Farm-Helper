package com.seaside.helper;

public final class VisualHarvestSequenceTest {
    private static int count;
    private static void ok(boolean value,String why){count++;if(!value)throw new AssertionError(why);}
    private static final FarmObjects.HarvestOutcome
        READY=FarmObjects.HarvestOutcome.CROP_UNCHANGED,
        SOIL=FarmObjects.HarvestOutcome.SOIL_APPEARED,
        FRUIT=FarmObjects.HarvestOutcome.FRUIT_REDUCED,
        UNKNOWN=FarmObjects.HarvestOutcome.UNKNOWN;
    private static void decision(VisualHarvestSequence v, FarmObjects.HarvestOutcome state,
                                 long frame,long now,VisualHarvestSequence.Decision expected,String why){
        VisualHarvestSequence.Decision result=v.observe(state,frame,now);
        ok(result==expected,why+" ("+result+" vs "+expected+")");
    }
    public static void main(String[] args){
        VisualHarvestSequence wheat=new VisualHarvestSequence(100);
        decision(wheat,SOIL,200,210,VisualHarvestSequence.Decision.READ_AGAIN,"First bare soil is not yet verified");
        decision(wheat,SOIL,300,320,VisualHarvestSequence.Decision.VERIFIED_CHANGE,"Two independent soil checks confirm local change");
        ok(wheat.reads()==2&&wheat.reason().contains("inventory still unverified"),"No invented inventory evidence");
        decision(wheat,READY,400,410,VisualHarvestSequence.Decision.VERIFIED_CHANGE,"No late callback can undo completion");

        VisualHarvestSequence tool=new VisualHarvestSequence(100);
        decision(tool,READY,200,210,VisualHarvestSequence.Decision.READ_AGAIN,"First unchanged crop isn't a confirmed tool");
        decision(tool,READY,300,310,VisualHarvestSequence.Decision.STILL_RIPE,"Two reads still show ripe crop");
        ok(tool.reason().contains("may have opened"),"Tool is a possibility, not a proven sickle");

        VisualHarvestSequence fruit=new VisualHarvestSequence(100);
        decision(fruit,FRUIT,200,230,VisualHarvestSequence.Decision.READ_AGAIN,"First fruit reduction may be animation");
        decision(fruit,FRUIT,320,350,VisualHarvestSequence.Decision.VERIFIED_CHANGE,"Stable fruit reduction accepted");

        VisualHarvestSequence slow=new VisualHarvestSequence(100);
        decision(slow,READY,200,210,VisualHarvestSequence.Decision.READ_AGAIN,"Initially unchanged after slow animation");
        decision(slow,SOIL,300,350,VisualHarvestSequence.Decision.READ_AGAIN,"Later soil needs second independent confirmation");
        decision(slow,SOIL,400,410,VisualHarvestSequence.Decision.VERIFIED_CHANGE,"Third read confirms slow harvest");

        VisualHarvestSequence ambiguous=new VisualHarvestSequence(100);
        decision(ambiguous,SOIL,200,210,VisualHarvestSequence.Decision.READ_AGAIN,"Potential transition");
        decision(ambiguous,READY,300,310,VisualHarvestSequence.Decision.UNCERTAIN,"Animation reverting to crop isn't a harvest");

        VisualHarvestSequence wrongKind=new VisualHarvestSequence(100);
        decision(wrongKind,SOIL,200,210,VisualHarvestSequence.Decision.READ_AGAIN,"Potential soil");
        decision(wrongKind,FRUIT,300,310,VisualHarvestSequence.Decision.READ_AGAIN,"Different changed outcome isn't confirmation");
        decision(wrongKind,UNKNOWN,400,410,VisualHarvestSequence.Decision.UNCERTAIN,"Third conflicting state stops");
        ok(!wrongKind.reason().contains("inventory"),"No fictional progress");

        VisualHarvestSequence noFrame=new VisualHarvestSequence(100);
        decision(noFrame,FarmObjects.HarvestOutcome.NO_FRAME,200,210,VisualHarvestSequence.Decision.UNCERTAIN,"No pixels");
        VisualHarvestSequence changedScene=new VisualHarvestSequence(100);
        decision(changedScene,FarmObjects.HarvestOutcome.SCENE_CHANGED,200,210,VisualHarvestSequence.Decision.UNCERTAIN,"Camera moved");
        VisualHarvestSequence unready=new VisualHarvestSequence(100);
        decision(unready,FarmObjects.HarvestOutcome.NOT_READY,200,210,VisualHarvestSequence.Decision.UNCERTAIN,"Original crop invalid");

        VisualHarvestSequence stale=new VisualHarvestSequence(100);
        decision(stale,SOIL,100,210,VisualHarvestSequence.Decision.UNCERTAIN,"Pre-gesture frame rejected");
        VisualHarvestSequence duplicate=new VisualHarvestSequence(100);
        decision(duplicate,SOIL,200,220,VisualHarvestSequence.Decision.READ_AGAIN,"First read");
        decision(duplicate,SOIL,200,230,VisualHarvestSequence.Decision.UNCERTAIN,"Reused image rejected");
        VisualHarvestSequence old=new VisualHarvestSequence(100);
        decision(old,SOIL,101,6000,VisualHarvestSequence.Decision.UNCERTAIN,"Old screenshot rejected");
        VisualHarvestSequence future=new VisualHarvestSequence(100);
        decision(future,SOIL,300,200,VisualHarvestSequence.Decision.UNCERTAIN,"Future screenshot rejected");
        VisualHarvestSequence unknown=new VisualHarvestSequence(100);
        decision(unknown,UNKNOWN,200,210,VisualHarvestSequence.Decision.READ_AGAIN,"First unknown can get another look");
        decision(unknown,SOIL,300,310,VisualHarvestSequence.Decision.READ_AGAIN,"First known changed still not verified");
        decision(unknown,SOIL,400,410,VisualHarvestSequence.Decision.VERIFIED_CHANGE,"Third confirms known changed");
        VisualHarvestSequence allUnknown=new VisualHarvestSequence(100);
        decision(allUnknown,UNKNOWN,200,210,VisualHarvestSequence.Decision.READ_AGAIN,"Unknown 1");
        decision(allUnknown,UNKNOWN,300,310,VisualHarvestSequence.Decision.READ_AGAIN,"Unknown 2");
        decision(allUnknown,UNKNOWN,400,410,VisualHarvestSequence.Decision.UNCERTAIN,"Third unknown is terminal");
        VisualHarvestSequence cancel=new VisualHarvestSequence(100);
        cancel.cancel();
        decision(cancel,SOIL,200,210,VisualHarvestSequence.Decision.UNCERTAIN,"STOP invalidates result");
        boolean invalid=false;
        try{new VisualHarvestSequence(-1);}catch(IllegalArgumentException expected){invalid=true;}
        ok(invalid,"Reject invalid gesture time");
        System.out.println(count+" visual harvest multi-frame verification assertions passed");
    }
}
