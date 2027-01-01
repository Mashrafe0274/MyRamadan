package com.mashrafe.myramadan;
import java.util.*;
// Prayer times: Karachi method (Fajr/Isha 18°), Hanafi Asr (factor 2). Offline solar calc.
public class Prayer {
    public static class Times { public double fajr,sunrise,dhuhr,asr,maghrib,isha; }
    static double dtr(double d){return d*Math.PI/180;} static double rtd(double r){return r*180/Math.PI;}
    static double fix(double a,double b){a=a-b*Math.floor(a/b);return a<0?a+b:a;}
    static double[] sunPos(double jd){
        double D=jd-2451545.0;
        double g=fix(357.529+0.98560028*D,360), q=fix(280.459+0.98564736*D,360);
        double L=fix(q+1.915*Math.sin(dtr(g))+0.020*Math.sin(dtr(2*g)),360);
        double e=23.439-0.00000036*D;
        double RA=fix(rtd(Math.atan2(Math.cos(dtr(e))*Math.sin(dtr(L)),Math.cos(dtr(L))))/15,24);
        double decl=rtd(Math.asin(Math.sin(dtr(e))*Math.sin(dtr(L))));
        double eqt=q/15-RA; if(eqt>12)eqt-=24; if(eqt<-12)eqt+=24;
        return new double[]{decl,eqt};
    }
    static double julian(int y,int m,int d){ if(m<=2){y--;m+=12;} int A=y/100,B=2-A+A/4;
        return Math.floor(365.25*(y+4716))+Math.floor(30.6001*(m+1))+d+B-1524.5; }
    static double hourAngle(double angle,double lat,double decl){
        double c=(-Math.sin(dtr(angle))-Math.sin(dtr(decl))*Math.sin(dtr(lat)))/(Math.cos(dtr(decl))*Math.cos(dtr(lat)));
        if(c<-1||c>1) return Double.NaN; return rtd(Math.acos(c))/15; }
    public static Times calc(Calendar cal,double lat,double lng,double tz){
        double jd=julian(cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1,cal.get(Calendar.DAY_OF_MONTH))-lng/(15*24);
        double[] sp=sunPos(jd); double decl=sp[0],eqt=sp[1];
        Times t=new Times(); double noon=12+tz-lng/15-eqt;
        t.dhuhr=noon+2.0/60; // safety
        t.sunrise=noon-hourAngle(0.833,lat,decl);
        t.maghrib=noon+hourAngle(0.833,lat,decl);
        t.fajr=noon-hourAngle(18,lat,decl);
        t.isha=noon+hourAngle(18,lat,decl);
        double asrAngle=rtd(Math.atan(1.0/(2+Math.tan(dtr(Math.abs(lat-decl))))));
        t.asr=noon+hourAngle(-asrAngle,lat,decl);
        return t;
    }
    public static String fmt(double h){
        if(Double.isNaN(h)) return "--:--";
        int mins=(int)Math.round(fix(h,24)*60)%1440; int hh=mins/60,mm=mins%60;
        String ap=hh<12?"am":"pm"; int h12=hh%12; if(h12==0)h12=12;
        return bn(h12)+":"+bn2(mm)+" "+ap;
    }
    public static String bn(int n){ String s=String.valueOf(n); StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()) b.append(c>='0'&&c<='9'?(char)('০'+c-'0'):c); return b.toString(); }
    public static String bn2(int n){ return bn(n<10?"0"+n:""+n); }
    public static String bn(String s){ StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()) b.append(c>='0'&&c<='9'?(char)('০'+c-'0'):c); return b.toString(); }
    static final String[] HIJRI_EN={"Muharram","Safar","Rabi al-Awwal","Rabi al-Thani","Jumada al-Awwal","Jumada al-Thani","Rajab","Shaban","Ramadan","Shawwal","Dhul-Qadah","Dhul-Hijjah"};
    static final String[] HIJRI={"মুহাররম","সফর","রবিউল আউয়াল","রবিউস সানি","জমাদিউল আউয়াল","জমাদিউস সানি","রজব","শাবান","রমজান","শাওয়াল","জিলকদ","জিলহজ"};
    public static int[] hijri(Calendar cal){
        try{ android.icu.util.IslamicCalendar ic=new android.icu.util.IslamicCalendar();
            ic.setTimeInMillis(cal.getTimeInMillis());
            return new int[]{ic.get(android.icu.util.Calendar.DAY_OF_MONTH),ic.get(android.icu.util.Calendar.MONTH),ic.get(android.icu.util.Calendar.YEAR)};
        }catch(Exception e){ return new int[]{1,8,1448}; }
    }
    static final String[] BN_MONTH={"বৈশাখ","জ্যৈষ্ঠ","আষাঢ়","শ্রাবণ","ভাদ্র","আশ্বিন","কার্তিক","অগ্রহায়ণ","পৌষ","মাঘ","ফাল্গুন","চৈত্র"};
    static final int[] BN_LEN={31,31,31,31,31,30,30,30,30,30,30,30}; // Falgun leap handled below approx
    public static String banglaDate(Calendar cal){
        int y=cal.get(Calendar.YEAR);
        Calendar start=Calendar.getInstance(); start.set(y,3,14,0,0,0); start.set(Calendar.MILLISECOND,0);
        Calendar c=(Calendar)cal.clone(); c.set(Calendar.HOUR_OF_DAY,12);
        int by; long diff;
        if(c.before(start)){ by=y-594; Calendar s2=Calendar.getInstance(); s2.set(y-1,3,14,12,0,0);
            diff=(c.getTimeInMillis()-s2.getTimeInMillis())/86400000L; }
        else { by=y-593; Calendar s2=Calendar.getInstance(); s2.set(y,3,14,12,0,0);
            diff=(c.getTimeInMillis()-s2.getTimeInMillis())/86400000L; }
        int d=(int)diff,m=0;
        while(m<12){ int len=BN_LEN[m]; if(m==10 && isLeap(by+594)) len=31;
            if(d<len) break; d-=len; m++; }
        if(m>11){m=11;d=29;}
        return bn(d+1)+" "+BN_MONTH[m]+" "+bn(by);
    }
    static boolean isLeap(int y){ return (y%4==0&&y%100!=0)||y%400==0; }
    public static double qibla(double lat,double lng){
        double mlat=21.4225,mlng=39.8262;
        double y=Math.sin(dtr(mlng-lng));
        double x=Math.cos(dtr(lat))*Math.tan(dtr(mlat))-Math.sin(dtr(lat))*Math.cos(dtr(mlng-lng));
        return fix(rtd(Math.atan2(y,x)),360);
    }
    public static double distKm(double lat,double lng){
        double mlat=21.4225,mlng=39.8262,R=6371;
        double a=Math.sin(dtr(mlat-lat)/2)*Math.sin(dtr(mlat-lat)/2)+
          Math.cos(dtr(lat))*Math.cos(dtr(mlat))*Math.sin(dtr(mlng-lng)/2)*Math.sin(dtr(mlng-lng)/2);
        return R*2*Math.atan2(Math.sqrt(a),Math.sqrt(1-a));
    }
}
