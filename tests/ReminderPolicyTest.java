package com.seaside.helper;

public final class ReminderPolicyTest {
    private static int checks;
    private static void check(boolean ok,String detail){checks++;if(!ok)throw new AssertionError(detail);}
    public static void main(String[] args){
        check(!ReminderPolicy.isDue(0,1000)&&!ReminderPolicy.isDue(-1,1000),"Invalid due times are not delivered");
        check(!ReminderPolicy.isDue(1001,1000),"Future reminders stay scheduled");
        check(ReminderPolicy.isDue(1000,1000)&&ReminderPolicy.isDue(1,1000),"Due and overdue reminders are eligible");
        check(!ReminderPolicy.isDue(Long.MAX_VALUE,1000),"No overflow makes a distant reminder due");
        for(int flags=0;flags<8;flags++){
            boolean permission=(flags&1)!=0,global=(flags&2)!=0,channel=(flags&4)!=0;
            boolean available=ReminderPolicy.canNotify(permission,global,channel);
            check(available==(flags==7),"Permission, global and channel settings are all required");
            check(!ReminderPolicy.removeAfterAttempt(true,available,false),"A failed notification must retain a due reminder");
            check(!ReminderPolicy.removeAfterAttempt(false,available,true),"A future reminder must remain saved");
            check(ReminderPolicy.removeAfterAttempt(true,available,true)==(flags==7),"Blocked reminders remain saved even after a stale successful result");
        }
        check(ReminderPolicy.removeAfterAttempt(true,true,true),"Successfully submitted due reminder can be removed");
        System.out.println("ReminderPolicyTest: "+checks+" checks passed");
    }
}
