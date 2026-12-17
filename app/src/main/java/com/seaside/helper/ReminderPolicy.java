package com.seaside.helper;

/** A reminder remains saved until Android accepts its notification submission. */
final class ReminderPolicy {
    private ReminderPolicy(){}
    static boolean isDue(long due,long now){return due>0&&due<=now;}
    static boolean canNotify(boolean permissionGranted,boolean notificationsEnabled,boolean channelEnabled){
        return permissionGranted&&notificationsEnabled&&channelEnabled;
    }
    static boolean removeAfterAttempt(boolean due,boolean notificationsAvailable,boolean submitted){
        return due&&notificationsAvailable&&submitted;
    }
}
