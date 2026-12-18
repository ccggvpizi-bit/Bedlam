package dev.bedlam.raids;

/** Deterministic transitions. The server alone commits inventory and NBT changes. */
final class OutpostRules {
    static final int CYCLE=180, WATER=1000;
    record Growth(int seconds,boolean harvest,String status) {}
    static Growth advance(int progress,boolean seeds,int water,boolean space){
        if(!seeds)return new Growth(progress,false,"Нет семян");
        if(water<WATER)return new Growth(progress,false,"Нет воды");
        if(!space)return new Growth(progress,false,"Склад полон");
        if(progress>=CYCLE-1)return new Growth(0,true,"Урожай");
        return new Growth(progress+1,false,"Рост");
    }

    static boolean request(boolean owner,boolean called,boolean connected,boolean raid,boolean alert){
        return !owner&&!called&&connected&&raid&&alert;
    }

    static int stage(boolean owner,boolean offline,boolean hacked){
        return owner?4:!offline?1:!hacked?2:3;
    }
    static int escalate(int current,boolean mistake,boolean due){
        return Math.min(3,current+(mistake||due?1:0));
    }
    static boolean capturable(boolean owner,boolean offline,boolean hacked,boolean authorized){
        return stage(owner,offline,hacked)==3 && authorized;
    }
    static boolean protectedPart(boolean carrier,boolean part,boolean creative){
        return carrier&&part&&!creative;
    }
    static boolean validTouch(int token,int received,int button,int count){
        return token==received && button>=0 && button<count;
    }

    static float repaired(float hp,boolean parked,boolean iron){
        return parked && iron && hp>0 && hp<32?Math.min(32,hp+8):hp;
    }
}
