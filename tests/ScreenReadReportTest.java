package com.seaside.helper;
import java.util.*;
public final class ScreenReadReportTest {
    static void check(boolean b){if(!b)throw new AssertionError("Screen read diagnostic");}
    public static void main(String[] args){
        check(ScreenReadReport.captureError(3).contains("rate limited"));
        check(ScreenReadReport.captureError(6).contains("secure window"));
        check(ScreenReadReport.captureError(99).contains("99"));
        String empty=ScreenReadReport.summary(Collections.emptyList(),500,400,1,0);
        check(empty.contains("0 text lines")&&empty.contains("No exposed game buttons"));
        List<MissionRows.Line> lines=Arrays.asList(new MissionRows.Line("Harvest wheat",10,10,200,30),new MissionRows.Line("bad",0,0,900,400));
        String read=ScreenReadReport.summary(lines,500,400,3,1);
        check(read.contains("1 text lines")&&read.contains("Harvest wheat")&&!read.contains("bad"));
        System.out.println("5 screen read diagnostic assertions passed");
    }
}
