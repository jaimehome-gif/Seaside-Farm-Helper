package com.seaside.helper;
import android.app.*;
import android.content.*;
import android.os.Build;

public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL="farm-reminders";
    @Override public void onReceive(Context context,Intent intent){
        NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(nm==null||!nm.areNotificationsEnabled())return;
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Farm reminders",NotificationManager.IMPORTANCE_DEFAULT));
        int id=intent.getIntExtra("id",0);
        String name=intent.getStringExtra("name");if(name==null)name="Farm task";
        PendingIntent open=PendingIntent.getActivity(context,0,new Intent(context,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notice=new Notification.Builder(context,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Farm task ready").setContentText(name).setContentIntent(open).setAutoCancel(true).build();
        try{nm.notify(id,notice);}catch(SecurityException ignored){}
    }
}
