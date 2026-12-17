package com.seaside.helper;
public final class VisualGestureBudgetTest {
    private static int checks;
    private static void check(boolean value,String why){checks++;if(!value)throw new AssertionError(why);}
    public static void main(String[] args){
        VisualGestureBudget b=new VisualGestureBudget();
        check(b.used()==0&&b.remaining()==5,"Initial five real gestures available");
        check(!b.reserveToolDrag(1),"Sickle drag without crop selection rejected");
        check(b.reserveSelection(1),"First crop tap reserved");
        check(!b.reserveSelection(1),"Duplicate selection rejected");
        check(b.reserveToolDrag(1),"First crop's tool drag counts separately");
        check(!b.reserveToolDrag(1),"Second drag on the same crop rejected");
        check(b.reserveSelection(2),"Second crop tap");
        check(b.reserveToolDrag(2),"Second crop's drag");
        check(b.reserveSelection(3),"Third crop tap");
        check(b.used()==5&&b.exhausted()&&b.remaining()==0,"Two drags plus three taps consume entire session");
        check(!b.reserveToolDrag(3),"No sixth physical gesture");
        check(!b.reserveSelection(4),"No fourth crop tap");
        check(!b.reserveSelection(-1),"Invalid ordinal cannot tap");
        check(b.cropsSelected()==3&&b.toolDrags()==2,"Separate gesture categories preserved");
        VisualGestureBudget a=new VisualGestureBudget();
        for(int i=1;i<=5;i++)check(a.reserveSelection(i),"Five distinct tap-only crops accepted");
        check(a.exhausted()&&!a.reserveToolDrag(5),"No drag after five taps");
        VisualGestureBudget c=new VisualGestureBudget();
        check(c.reserveSelection(1),"One reserved attempt");
        check(!c.reserveToolDrag(2),"Cannot drag unselected target");
        check(c.used()==1,"Invalid drag did not consume another action");
        System.out.println(checks+" physical farm gesture-budget assertions passed");
    }
}
