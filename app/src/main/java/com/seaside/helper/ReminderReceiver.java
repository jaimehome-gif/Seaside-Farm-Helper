package com.seaside.helper;
import android.app.*;
import android.content.*;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;

public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL="farm-reminders", ACTION="com.seaside.helper.REMINDER";
    static final class Entry {
        final int id; final String name; final long due;
        Entry(int id,String name,long due){this.id=id;this.name=name;this.due=due;}
    }
    private static SharedPreferences store(Context c){return c.getSharedPreferences("farm-reminders-v2",Context.MODE_PRIVATE);}
    static ArrayList<Entry> entries(Context c){
        ArrayList<Entry> list=new ArrayList<>();
        for(Map.Entry<String,?> item:store(c).getAll().entrySet()){
            try{int id=Integer.parseInt(item.getKey());JSONObject o=new JSONObject((String)item.getValue());String name=o.getString("name");long due=o.getLong("due");if(id>0&&!name.trim().isEmpty()&&name.length()<=100&&due>0)list.add(new Entry(id,name,due));}catch(Exception ignored){}
        }
        Collections.sort(list,(a,b)->Long.compare(a.due,b.due));return list;
    }
    private static PendingIntent pending(Context c,int id,int flags){
        return PendingIntent.getBroadcast(c,id,new Intent(c,ReminderReceiver.class).setAction(ACTION).putExtra("id",id),PendingIntent.FLAG_IMMUTABLE|flags);
    }
    private static void arm(Context c,Entry e){
        AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);
        if(am==null)throw new IllegalStateException("Alarm service unavailable");
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,Math.max(System.currentTimeMillis()+1000,e.due),pending(c,e.id,PendingIntent.FLAG_UPDATE_CURRENT));
    }
    static void create(Context c,String name,int minutes)throws Exception{
        if(name==null||name.trim().isEmpty()||name.length()>100||minutes<1||minutes>10080)throw new IllegalArgumentException();
        if(entries(c).size()>=100)throw new IllegalStateException("Remove an old reminder first");
        int id=(int)(System.currentTimeMillis()&0x7fffffff);if(id==0)id=1;
        while(store(c).contains(String.valueOf(id)))id=id==Integer.MAX_VALUE?1:id+1;
        Entry e=new Entry(id,name,System.currentTimeMillis()+minutes*60000L);
        if(!store(c).edit().putString(String.valueOf(id),new JSONObject().put("name",name).put("due",e.due).toString()).commit())throw new IllegalStateException("Reminder storage unavailable");
        try{arm(c,e);}catch(RuntimeException ex){store(c).edit().remove(String.valueOf(id)).apply();throw ex;}
    }
    static void cancel(Context c,int id){
        PendingIntent pi=pending(c,id,PendingIntent.FLAG_NO_CREATE);
        if(pi!=null){AlarmManager am=(AlarmManager)c.getSystemService(Context.ALARM_SERVICE);if(am!=null)am.cancel(pi);pi.cancel();}
        store(c).edit().remove(String.valueOf(id)).apply();
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);if(nm!=null)nm.cancel(id);
    }
    static boolean notificationsAvailable(Context c){
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return false;
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Farm reminders",NotificationManager.IMPORTANCE_DEFAULT));
            NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
            boolean permission=android.os.Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED;
            return ReminderPolicy.canNotify(permission,nm.areNotificationsEnabled(),channel!=null&&channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
        }catch(RuntimeException unavailable){return false;}
    }
    private static boolean submit(Context c,int id,String name,long due){
        if(!notificationsAvailable(c))return false;
        try{
            NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
            if(nm==null)return false;
            PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            Notification notice=new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Farm task ready")
                .setContentText(name==null?"Farm task":name).setWhen(due).setContentIntent(open).setAutoCancel(true).build();
            nm.notify(id,notice);return true;
        }catch(RuntimeException unavailable){return false;}
    }
    private static void deliver(Context c,Entry entry,long now){
        boolean due=ReminderPolicy.isDue(entry.due,now);
        if(!due)return;
        boolean submitted=submit(c,entry.id,entry.name,entry.due);
        // Recheck settings after submission: a blocked reminder must remain visible on reopening.
        if(ReminderPolicy.removeAfterAttempt(due,notificationsAvailable(c),submitted))store(c).edit().remove(String.valueOf(entry.id)).commit();
    }
    static void deliverDue(Context c){
        long now=System.currentTimeMillis();
        for(Entry entry:entries(c))if(ReminderPolicy.isDue(entry.due,now))deliver(c,entry,now);
    }
    @Override public void onReceive(Context c,Intent intent){
        if(intent==null)return;
        String action=intent.getAction();
        if(Intent.ACTION_BOOT_COMPLETED.equals(action)||Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)){
            long now=System.currentTimeMillis();
            for(Entry e:entries(c))if(ReminderPolicy.isDue(e.due,now))deliver(c,e,now);else try{arm(c,e);}catch(RuntimeException ignored){}return;
        }
        int id=intent.getIntExtra("id",0);
        if(ACTION.equals(action)){
            long now=System.currentTimeMillis();
            for(Entry e:entries(c))if(e.id==id){
                if(!ReminderPolicy.isDue(e.due,now)){try{arm(c,e);}catch(RuntimeException ignored){}return;}
                deliver(c,e,now);return;
            }
        }else if(action==null)submit(c,id,intent.getStringExtra("name"),System.currentTimeMillis());
    }
}
