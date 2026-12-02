package com.seaside.helper;
import java.util.*;
public final class ProductIconsTest {
    static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    static int[] image(int a,int b){int[] x=new int[64];for(int i=0;i<64;i++)x[i]=i%2==0?a:b;return x;}
    public static void main(String[] args){
        int[] milk=image(0xffffff,0x555555),corn=image(0xf0d000,0x177020),flat=image(0xffffff,0xffffff);
        ProductIcons.Sample m=new ProductIcons.Sample("Milk",milk),c=new ProductIcons.Sample("Corn",corn);
        check(ProductIcons.useful(milk)&&!ProductIcons.useful(flat),"texture");
        check(ProductIcons.distance(milk,milk)==0,"identical");
        check("Milk".equals(ProductIcons.identify(Arrays.asList(m,c),Collections.singletonList(milk))),"milk");
        check("Corn".equals(ProductIcons.identify(Arrays.asList(m,c),Collections.singletonList(corn))),"corn");
        check(ProductIcons.identify(Arrays.asList(m,c),Arrays.asList(milk,corn))==null,"ambiguous nearby icons");
        check(ProductIcons.identify(Arrays.asList(m,new ProductIcons.Sample("Cream",milk)),Collections.singletonList(milk))==null,"similar names");
        check(ProductIcons.identify(Arrays.asList(m,c),Collections.singletonList(flat))==null,"flat rejected");
        check(ProductIcons.identify(Arrays.asList(m),Collections.singletonList(corn))==null,"unknown");
        check(!ProductIcons.validName("RC")&&!ProductIcons.validName("Buy coins"),"currency rejected");
        check("Milk".equals(ProductIcons.identify(Arrays.asList(m,m),Collections.singletonList(milk))),"same-name examples");
        System.out.println("10 product-icon matcher assertions passed (synthetic pixel patterns).");
    }
}
