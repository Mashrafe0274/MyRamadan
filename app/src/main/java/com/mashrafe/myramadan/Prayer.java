package com.mashrafe.myramadan;
import java.util.*;
// Prayer times: Karachi method (Fajr/Isha 18°), Hanafi Asr (factor 2). Offline solar calc.
public class Prayer {
    public static class Times { public double fajr,sunrise,dhuhr,asr,maghrib,isha; }

    // SharedPreferences key MainActivity should use for the Bangladesh
    // moon-sighting correction (see hijri(Calendar,int) below).
    public static final String PREF_HIJRI_OFFSET="hijri_offset";

    static double dtr(double d){return d*Math.PI/180;} static double rtd(double r){return r*180/Math.PI;}
    static double fix(double a,double b){a=a-b*Math.floor(a/b);return a<0?a+b:a;}
    static boolean finite(double v){return !Double.isNaN(v)&&!Double.isInfinite(v);}
    static double clamp(double v,double lo,double hi){return Math.max(lo,Math.min(hi,v));}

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
        double denom=Math.cos(dtr(decl))*Math.cos(dtr(lat));
        if(Math.abs(denom)<1e-12) return Double.NaN;
        double c=(-Math.sin(dtr(angle))-Math.sin(dtr(decl))*Math.sin(dtr(lat)))/denom;
        // NaN (sun never reaches this angle) or out of range: caller falls back.
        if(!(c>=-1&&c<=1)) return Double.NaN;
        return rtd(Math.acos(clamp(c,-1,1)))/15; }

    public static Times calc(Calendar cal,double lat,double lng,double tz){
        if(cal==null) cal=Calendar.getInstance();
        // Corrupt/missing location must never produce NaN times on screen:
        // fall back to Dhaka (the app default) and clamp to sane ranges.
        if(!finite(lat)) lat=23.8103;
        if(!finite(lng)) lng=90.4125;
        if(!finite(tz)) tz=cal.getTimeZone().getOffset(cal.getTimeInMillis())/3600000.0;
        lat=clamp(lat,-89.9,89.9);
        lng=fix(lng+180,360)-180;
        tz=clamp(tz,-12,14);

        double jd=julian(cal.get(Calendar.YEAR),cal.get(Calendar.MONTH)+1,cal.get(Calendar.DAY_OF_MONTH))-lng/(15*24);
        double[] sp=sunPos(jd); double decl=sp[0],eqt=sp[1];
        Times t=new Times(); double noon=12+tz-lng/15-eqt;
        t.dhuhr=noon+2.0/60; // safety

        // High latitude: in polar day/night the sun never crosses the
        // horizon, so sunrise/sunset have no solution. Use the
        // nearest-latitude method (cap at 48.5°) so every time stays finite
        // and ordered instead of showing --:-- / scheduling NaN alarms.
        double effLat=lat;
        double haSun=hourAngle(0.833,effLat,decl);
        if(Double.isNaN(haSun)){
            effLat=lat>=0?48.5:-48.5;
            haSun=hourAngle(0.833,effLat,decl);
        }
        t.sunrise=noon-haSun;
        t.maghrib=noon+haSun;

        double ha18=hourAngle(18,effLat,decl);
        if(!Double.isNaN(ha18)){
            t.fajr=noon-ha18;
            t.isha=noon+ha18;
        }else{
            // Twilight lasts all night (e.g. London/Scandinavia in summer):
            // angle-based portion-of-night rule (18/60 of the night),
            // the standard PrayTimes fallback.
            double night=24-(t.maghrib-t.sunrise);
            double portion=(18.0/60.0)*Math.max(0,night);
            t.fajr=t.sunrise-portion;
            t.isha=t.maghrib+portion;
        }

        double asrAngle=rtd(Math.atan(1.0/(2+Math.tan(dtr(Math.abs(effLat-decl))))));
        double haAsr=hourAngle(-asrAngle,effLat,decl);
        t.asr=Double.isNaN(haAsr)?(t.dhuhr+t.maghrib)/2:noon+haAsr;
        if(!(t.asr>t.dhuhr&&t.asr<t.maghrib)) t.asr=(t.dhuhr+t.maghrib)/2;
        return t;
    }

    public static String fmt(double h){
        if(!finite(h)) return "--:--";
        // Round to the nearest minute first, then wrap: 23:59:40 -> 12:00 am,
        // -0.5h -> 11:30 pm, 24.25h -> 12:15 am. (Previously Infinity slipped
        // through fix() as NaN and displayed as 12:00 am.)
        double x=h%24; if(x<0) x+=24;
        long mins=Math.round(x*60)%1440; if(mins<0) mins+=1440;
        int hh=(int)(mins/60),mm=(int)(mins%60);
        String ap=hh<12?"am":"pm"; int h12=hh%12; if(h12==0)h12=12;
        return bn(h12)+":"+bn2(mm)+" "+ap;
    }
    public static String bn(int n){ return bn(String.valueOf(n)); }
    public static String bn2(int n){
        if(n<0) return "-"+bn2(-n);
        return n<10?"০"+bn(n):bn(n);
    }
    public static String bn(String s){ if(s==null) return "";
        StringBuilder b=new StringBuilder();
        for(char c:s.toCharArray()) b.append(c>='0'&&c<='9'?(char)('০'+c-'0'):c); return b.toString(); }

    static final String[] HIJRI_EN={"Muharram","Safar","Rabi al-Awwal","Rabi al-Thani","Jumada al-Awwal","Jumada al-Thani","Rajab","Shaban","Ramadan","Shawwal","Dhul-Qadah","Dhul-Hijjah"};
    static final String[] HIJRI={"মুহাররম","সফর","রবিউল আউয়াল","রবিউস সানি","জমাদিউল আউয়াল","জমাদিউস সানি","রজব","শাবান","রমজান","শাওয়াল","জিলকদ","জিলহজ"};

    public static int[] hijri(Calendar cal){ return hijri(cal,0); }

    /**
     * Hijri date {day, month0, year} with a whole-day correction.
     *
     * Bangladesh follows the Islamic Foundation moon-sighting announcement,
     * which is not always the same day as the ICU/Umm al-Qura calculation
     * (often one day later, but not every month), so the correction must NOT
     * be hardcoded to -1. MainActivity should expose a setting stored under
     * PREF_HIJRI_OFFSET ("hijri_offset", default 0, range -2..+2) and pass
     * Prayer.hijri(cal, P.getInt(Prayer.PREF_HIJRI_OFFSET,0)) everywhere it
     * currently calls Prayer.hijri(cal) — including ramadanStart(), so the
     * Ramadan calendar and Sehri/Iftar labels shift together.
     */
    public static int[] hijri(Calendar cal,int offsetDays){
        int off=(int)clamp(offsetDays,-2,2);
        Calendar c=cal==null?Calendar.getInstance():(Calendar)cal.clone();
        if(off!=0) c.add(Calendar.DAY_OF_MONTH,off);
        try{
            android.icu.util.IslamicCalendar ic=new android.icu.util.IslamicCalendar();
            // Use the caller's timezone, not the device default, so a
            // calendar built for another zone does not shift by a day.
            ic.setTimeZone(android.icu.util.TimeZone.getTimeZone(c.getTimeZone().getID()));
            ic.setTimeInMillis(c.getTimeInMillis());
            int d=ic.get(android.icu.util.Calendar.DAY_OF_MONTH);
            int m=ic.get(android.icu.util.Calendar.MONTH);
            int y=ic.get(android.icu.util.Calendar.YEAR);
            if(d>=1&&d<=30&&m>=0&&m<12) return new int[]{d,m,y};
        }catch(Throwable ignored){ /* fall through to tabular calculation */ }
        return hijriTabular(c);
    }

    // Civil (tabular) Islamic calendar — deterministic fallback if ICU is
    // unavailable, instead of the old hardcoded {1,Ramadan,1448}.
    static int[] hijriTabular(Calendar c){
        int y=c.get(Calendar.YEAR),m=c.get(Calendar.MONTH)+1,d=c.get(Calendar.DAY_OF_MONTH);
        int a=(14-m)/12, y2=y+4800-a, m2=m+12*a-3;
        long jdn=d+(153L*m2+2)/5+365L*y2+y2/4-y2/100+y2/400-32045;
        long l=jdn-1948440+10632;
        long n=(l-1)/10631;
        l=l-10631*n+354;
        long j=((10985-l)/5316)*((50*l)/17719)+(l/5670)*((43*l)/15238);
        l=l-((30-j)/15)*((17719*j)/50)-(j/16)*((15238*j)/43)+29;
        long month=(24*l)/709;              // 1..12
        long day=l-(709*month)/24;          // 1..30
        long year=30*n+j-30;
        return new int[]{(int)day,(int)month-1,(int)year};
    }

    static final String[] BN_MONTH={"বৈশাখ","জ্যৈষ্ঠ","আষাঢ়","শ্রাবণ","ভাদ্র","আশ্বিন","কার্তিক","অগ্রহায়ণ","পৌষ","মাঘ","ফাল্গুন","চৈত্র"};
    // Bangladesh revised Bangla calendar (2019 reform): the first six months
    // (Boishakh..Ashwin) are 31 days each; Kartik, Agrahayan, Poush, Magh and
    // Chaitra are 30; Falgun is 29, or 30 in a Gregorian leap year.
    // 1 Boishakh is always 14 April. Check: 14 Apr 2026 = 1 Boishakh 1433,
    // so 1 Jan 2027 = 17 Poush 1433. (The old table had Ashwin=30 and
    // Falgun=30/31, which put every date from 16 Oct to 14 Mar one day off.)
    static final int[] BN_LEN={31,31,31,31,31,31,30,30,30,30,29,30};

    /** Bangla date parts {day, month0, year} for the Gregorian date in cal. */
    public static int[] banglaParts(Calendar cal){
        if(cal==null) cal=Calendar.getInstance();
        int y=cal.get(Calendar.YEAR),m=cal.get(Calendar.MONTH)+1,d=cal.get(Calendar.DAY_OF_MONTH);
        boolean beforeNewYear=(m<4)||(m==4&&d<14);
        int by=beforeNewYear?y-594:y-593;
        int startYear=beforeNewYear?y-1:y;
        // Pure Gregorian day-number arithmetic: no timezone/DST/midnight
        // edge cases from dividing millisecond differences.
        long diff=daysFromCivil(y,m,d)-daysFromCivil(startYear,4,14);
        int rem=(int)diff,month=0;
        while(month<11){
            int len=BN_LEN[month];
            // Falgun of Bangla year `by` falls in Feb-Mar of Gregorian
            // year by+594 (e.g. Falgun 1434 -> Feb-Mar 2028, a leap year).
            if(month==10&&isLeap(by+594)) len=30;
            if(rem<len) break;
            rem-=len; month++;
        }
        return new int[]{rem+1,month,by};
    }
    public static String banglaDate(Calendar cal){
        int[] p=banglaParts(cal);
        return bn(p[0])+" "+BN_MONTH[p[1]]+" "+bn(p[2]);
    }
    // Howard Hinnant's days_from_civil: days since 1970-01-01, proleptic Gregorian.
    static long daysFromCivil(int y,int m,int d){
        int yy=m<=2?y-1:y;
        int era=(yy>=0?yy:yy-399)/400;
        int yoe=yy-era*400;
        int mp=m>2?m-3:m+9;
        int doy=(153*mp+2)/5+d-1;
        int doe=yoe*365+yoe/4-yoe/100+doy;
        return era*146097L+doe-719468L;
    }
    static boolean isLeap(int gregorianYear){
        return (gregorianYear%4==0&&gregorianYear%100!=0)||gregorianYear%400==0; }

    public static double qibla(double lat,double lng){
        if(!finite(lat)||!finite(lng)) return Double.NaN;
        double mlat=21.4225,mlng=39.8262;
        double y=Math.sin(dtr(mlng-lng));
        double x=Math.cos(dtr(lat))*Math.tan(dtr(mlat))-Math.sin(dtr(lat))*Math.cos(dtr(mlng-lng));
        return fix(rtd(Math.atan2(y,x)),360);
    }
    public static double distKm(double lat,double lng){
        if(!finite(lat)||!finite(lng)) return Double.NaN;
        double mlat=21.4225,mlng=39.8262,R=6371;
        double a=Math.sin(dtr(mlat-lat)/2)*Math.sin(dtr(mlat-lat)/2)+
          Math.cos(dtr(lat))*Math.cos(dtr(mlat))*Math.sin(dtr(mlng-lng)/2)*Math.sin(dtr(mlng-lng)/2);
        return R*2*Math.atan2(Math.sqrt(clamp(a,0,1)),Math.sqrt(clamp(1-a,0,1)));
    }
}
